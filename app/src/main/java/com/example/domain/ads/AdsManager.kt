package com.example.domain.ads

import android.app.Activity
import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

object AdsManager {
    private const val MAX_LOG_ENTRIES = 60
    private val initStarted = AtomicBoolean(false)

    private val _isSdkInitialized = MutableStateFlow(false)
    val isSdkInitialized: StateFlow<Boolean> = _isSdkInitialized.asStateFlow()

    private val _adapterSummary = MutableStateFlow("Not initialized")
    val adapterSummary: StateFlow<String> = _adapterSummary.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<AdDiagnosticEntry>>(emptyList())
    val diagnostics: StateFlow<List<AdDiagnosticEntry>> = _diagnostics.asStateFlow()

    private val _isBannerLoaded = MutableStateFlow(false)
    val isBannerLoaded: StateFlow<Boolean> = _isBannerLoaded.asStateFlow()

    private val _isInterstitialReady = MutableStateFlow(false)
    val isInterstitialReady: StateFlow<Boolean> = _isInterstitialReady.asStateFlow()

    private val _isRewardedReady = MutableStateFlow(false)
    val isRewardedReady: StateFlow<Boolean> = _isRewardedReady.asStateFlow()

    private val _isAppOpenReady = MutableStateFlow(false)
    val isAppOpenReady: StateFlow<Boolean> = _isAppOpenReady.asStateFlow()

    private val _nativeAd = MutableStateFlow<NativeAd?>(null)
    val nativeAd: StateFlow<NativeAd?> = _nativeAd.asStateFlow()

    private var cachedInterstitial: InterstitialAd? = null
    private var cachedInterstitialUnitId: String? = null
    private var loadingInterstitial = false

    private var cachedRewarded: RewardedAd? = null
    private var cachedRewardedUnitId: String? = null
    private var loadingRewarded = false

    private var cachedAppOpen: AppOpenAd? = null
    private var cachedAppOpenUnitId: String? = null
    private var loadingAppOpen = false
    private var appOpenLoadedAtMs: Long = 0L

    private var lastInterstitialShownMs: Long = 0L
    private var lastAppOpenShownMs: Long = 0L
    private var eligibleActionCounter: Int = 0

    fun logEvent(
        network: String,
        placement: String,
        level: AdDiagnosticLevel,
        message: String,
        code: Int? = null,
    ) {
        val entry = AdDiagnosticEntry(
            timestampMs = System.currentTimeMillis(),
            network = network,
            placement = placement,
            level = level,
            code = code,
            message = message,
        )
        _diagnostics.update { cur -> (listOf(entry) + cur).take(MAX_LOG_ENTRIES) }
    }

    fun clearDiagnostics() {
        _diagnostics.value = emptyList()
    }

    /**
     * Never display blocking or banner ads inside the Code Editor, PDF Reader, or Biometric Lock Screen.
     */
    fun canShowAnyAdOnSurface(route: String, hasOpenPdf: Boolean, isLocked: Boolean): Boolean {
        if (isLocked || hasOpenPdf) return false
        return route != "editor"
    }

    fun shouldTriggerInterstitial(
        config: GlobalMonetizationConfig,
        route: String,
        hasOpenPdf: Boolean,
        isLocked: Boolean,
        nowMs: Long,
        lastShownMs: Long,
        actionCount: Int,
        forceTest: Boolean = false,
    ): Boolean {
        if (!canShowAnyAdOnSurface(route, hasOpenPdf, isLocked)) return false
        if (forceTest) {
            return AdMobValidator.resolveEffectiveInterstitialId(
                config.copy(adsEnabled = true, admobEnabled = true, interstitialEnabled = true),
            ) != null
        }
        if (AdMobValidator.resolveEffectiveInterstitialId(config) == null) return false
        val cooldownMs = config.interstitialCooldownSec.coerceIn(30, 900) * 1000L
        if (lastShownMs > 0L && (nowMs - lastShownMs) < cooldownMs) return false
        val threshold = config.interstitialActionThreshold.coerceIn(1, 20)
        return actionCount >= threshold
    }

    fun initializeIfNeeded(context: Context, config: GlobalMonetizationConfig) {
        val appCtx = context.applicationContext ?: context
        if (!config.adsEnabled && !config.useTestAds) return
        if (_isSdkInitialized.value) {
            preloadEnabledFormats(appCtx, config)
            return
        }
        if (!initStarted.compareAndSet(false, true)) return

        logEvent("AdMob", "SDK", AdDiagnosticLevel.INFO, "Initializing Google Mobile Ads SDK...")
        runCatching {
            MobileAds.initialize(appCtx) { status ->
                val summary = status.adapterStatusMap.entries.joinToString("; ") { (name, st) ->
                    val shortName = name.substringAfterLast('.')
                    "$shortName=${st.initializationState.name}"
                }
                _adapterSummary.value = summary.ifBlank { "Initialized" }
                _isSdkInitialized.value = true
                logEvent("AdMob", "SDK", AdDiagnosticLevel.SUCCESS, "SDK ready: $_adapterSummary")
                preloadEnabledFormats(appCtx, config)
            }
        }.onFailure { err ->
            initStarted.set(false)
            logEvent(
                "AdMob",
                "SDK",
                AdDiagnosticLevel.ERROR,
                "SDK init failed: ${err.localizedMessage ?: err.javaClass.simpleName}",
            )
        }
    }

    fun preloadEnabledFormats(context: Context, config: GlobalMonetizationConfig) {
        val appCtx = context.applicationContext ?: context
        if (!config.adsEnabled || !config.admobEnabled) return

        AdMobValidator.resolveEffectiveInterstitialId(config)?.let { preloadInterstitial(appCtx, it) }
        AdMobValidator.resolveEffectiveRewardedId(config)?.let { preloadRewarded(appCtx, it) }
        AdMobValidator.resolveEffectiveAppOpenId(config)?.let { preloadAppOpen(appCtx, it) }
        AdMobValidator.resolveEffectiveNativeId(config)?.let { preloadNative(appCtx, it) }
    }

    fun preloadInterstitial(context: Context, adUnitId: String) {
        if (loadingInterstitial || (cachedInterstitial != null && cachedInterstitialUnitId == adUnitId)) return
        loadingInterstitial = true
        cachedInterstitialUnitId = adUnitId
        val req = AdRequest.Builder().build()
        runCatching {
            InterstitialAd.load(
                context.applicationContext,
                adUnitId,
                req,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        loadingInterstitial = false
                        cachedInterstitial = ad
                        _isInterstitialReady.value = true
                        logEvent("AdMob", "Interstitial", AdDiagnosticLevel.SUCCESS, "Loaded ($adUnitId)")
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loadingInterstitial = false
                        cachedInterstitial = null
                        _isInterstitialReady.value = false
                        logEvent(
                            "AdMob",
                            "Interstitial",
                            AdDiagnosticLevel.ERROR,
                            "Load failed: ${err.message} (${err.domain})",
                            code = err.code,
                        )
                    }
                },
            )
        }.onFailure { err ->
            loadingInterstitial = false
            logEvent("AdMob", "Interstitial", AdDiagnosticLevel.ERROR, err.localizedMessage ?: "Load exception")
        }
    }

    fun recordMajorActionAndMaybeShowInterstitial(
        activity: Activity?,
        config: GlobalMonetizationConfig,
        route: String,
        hasOpenPdf: Boolean,
        isLocked: Boolean,
        onShown: () -> Unit = {},
    ) {
        eligibleActionCounter++
        val act = activity ?: return
        val unitId = AdMobValidator.resolveEffectiveInterstitialId(config) ?: return
        val now = System.currentTimeMillis()
        if (!shouldTriggerInterstitial(config, route, hasOpenPdf, isLocked, now, lastInterstitialShownMs, eligibleActionCounter)) {
            if (cachedInterstitial == null) preloadInterstitial(act.applicationContext, unitId)
            return
        }
        val ad = cachedInterstitial
        if (ad == null) {
            preloadInterstitial(act.applicationContext, unitId)
            logEvent("AdMob", "Interstitial", AdDiagnosticLevel.WARN, "Eligible now, preloading unit for next action")
            return
        }
        presentInterstitial(act, ad, unitId, config, onShown)
    }

    fun testShowInterstitialNow(
        activity: Activity?,
        config: GlobalMonetizationConfig,
        onStatus: (String) -> Unit,
    ) {
        val act = activity ?: run {
            onStatus("No active Activity")
            return
        }
        val unitId = AdMobValidator.resolveEffectiveInterstitialId(
            config.copy(adsEnabled = true, admobEnabled = true, interstitialEnabled = true),
        )
        if (unitId == null) {
            logEvent("AdMob", "Interstitial", AdDiagnosticLevel.ERROR, "Invalid Interstitial Unit ID")
            onStatus("Invalid Interstitial Unit ID")
            return
        }
        initializeIfNeeded(act.applicationContext, config.copy(adsEnabled = true, admobEnabled = true))
        val ready = cachedInterstitial
        if (ready != null && cachedInterstitialUnitId == unitId) {
            presentInterstitial(act, ready, unitId, config) {}
            onStatus("Showing Interstitial...")
        } else {
            cachedInterstitial = null
            _isInterstitialReady.value = false
            loadingInterstitial = true
            cachedInterstitialUnitId = unitId
            onStatus("Loading Interstitial...")
            InterstitialAd.load(
                act.applicationContext,
                unitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        loadingInterstitial = false
                        cachedInterstitial = ad
                        _isInterstitialReady.value = true
                        logEvent("AdMob", "Interstitial", AdDiagnosticLevel.SUCCESS, "Test load OK ($unitId)")
                        presentInterstitial(act, ad, unitId, config) {}
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loadingInterstitial = false
                        _isInterstitialReady.value = false
                        logEvent("AdMob", "Interstitial", AdDiagnosticLevel.ERROR, err.message, code = err.code)
                        onStatus("Error ${err.code}: ${err.message}")
                    }
                },
            )
        }
    }

    private fun presentInterstitial(
        activity: Activity,
        ad: InterstitialAd,
        unitId: String,
        config: GlobalMonetizationConfig,
        onShown: () -> Unit,
    ) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                lastInterstitialShownMs = System.currentTimeMillis()
                eligibleActionCounter = 0
                logEvent("AdMob", "Interstitial", AdDiagnosticLevel.SUCCESS, "Displayed full-screen")
                onShown()
            }

            override fun onAdDismissedFullScreenContent() {
                cachedInterstitial = null
                _isInterstitialReady.value = false
                if (AdMobValidator.resolveEffectiveInterstitialId(config) != null) {
                    preloadInterstitial(activity.applicationContext, unitId)
                }
            }

            override fun onAdFailedToShowFullScreenContent(err: AdError) {
                cachedInterstitial = null
                _isInterstitialReady.value = false
                logEvent("AdMob", "Interstitial", AdDiagnosticLevel.ERROR, "Show failed: ${err.message}", code = err.code)
            }
        }
        ad.show(activity)
    }

    fun preloadRewarded(context: Context, adUnitId: String) {
        if (loadingRewarded || (cachedRewarded != null && cachedRewardedUnitId == adUnitId)) return
        loadingRewarded = true
        cachedRewardedUnitId = adUnitId
        runCatching {
            RewardedAd.load(
                context.applicationContext,
                adUnitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        loadingRewarded = false
                        cachedRewarded = ad
                        _isRewardedReady.value = true
                        logEvent("AdMob", "Rewarded", AdDiagnosticLevel.SUCCESS, "Loaded ($adUnitId)")
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loadingRewarded = false
                        cachedRewarded = null
                        _isRewardedReady.value = false
                        logEvent("AdMob", "Rewarded", AdDiagnosticLevel.ERROR, err.message, code = err.code)
                    }
                },
            )
        }.onFailure { err ->
            loadingRewarded = false
            logEvent("AdMob", "Rewarded", AdDiagnosticLevel.ERROR, err.localizedMessage ?: "Load exception")
        }
    }

    fun showRewardedNow(
        activity: Activity?,
        config: GlobalMonetizationConfig,
        onStatus: (String) -> Unit,
        onRewardEarned: (Int, String) -> Unit,
    ) {
        val act = activity ?: return
        val unitId = AdMobValidator.resolveEffectiveRewardedId(
            config.copy(adsEnabled = true, admobEnabled = true, rewardedEnabled = true),
        )
        if (unitId == null) {
            logEvent("AdMob", "Rewarded", AdDiagnosticLevel.ERROR, "Invalid Rewarded Unit ID")
            onStatus("Invalid Rewarded Unit ID")
            return
        }
        initializeIfNeeded(act.applicationContext, config.copy(adsEnabled = true, admobEnabled = true))
        val ready = cachedRewarded
        if (ready != null && cachedRewardedUnitId == unitId) {
            presentRewarded(act, ready, unitId, onRewardEarned)
        } else {
            loadingRewarded = true
            cachedRewardedUnitId = unitId
            onStatus("Loading Rewarded Ad...")
            RewardedAd.load(
                act.applicationContext,
                unitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        loadingRewarded = false
                        cachedRewarded = ad
                        _isRewardedReady.value = true
                        logEvent("AdMob", "Rewarded", AdDiagnosticLevel.SUCCESS, "Loaded ($unitId)")
                        presentRewarded(act, ad, unitId, onRewardEarned)
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loadingRewarded = false
                        _isRewardedReady.value = false
                        logEvent("AdMob", "Rewarded", AdDiagnosticLevel.ERROR, err.message, code = err.code)
                        onStatus("Error ${err.code}: ${err.message}")
                    }
                },
            )
        }
    }

    private fun presentRewarded(
        activity: Activity,
        ad: RewardedAd,
        unitId: String,
        onRewardEarned: (Int, String) -> Unit,
    ) {
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                cachedRewarded = null
                _isRewardedReady.value = false
                preloadRewarded(activity.applicationContext, unitId)
            }

            override fun onAdFailedToShowFullScreenContent(err: AdError) {
                cachedRewarded = null
                _isRewardedReady.value = false
                logEvent("AdMob", "Rewarded", AdDiagnosticLevel.ERROR, err.message, code = err.code)
            }
        }
        ad.show(activity) { reward ->
            logEvent("AdMob", "Rewarded", AdDiagnosticLevel.SUCCESS, "Reward earned: ${reward.amount} ${reward.type}")
            onRewardEarned(reward.amount, reward.type)
        }
    }

    fun preloadAppOpen(context: Context, adUnitId: String) {
        if (loadingAppOpen || (cachedAppOpen != null && cachedAppOpenUnitId == adUnitId)) return
        loadingAppOpen = true
        cachedAppOpenUnitId = adUnitId
        runCatching {
            AppOpenAd.load(
                context.applicationContext,
                adUnitId,
                AdRequest.Builder().build(),
                object : AppOpenAd.AppOpenAdLoadCallback() {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        loadingAppOpen = false
                        cachedAppOpen = ad
                        appOpenLoadedAtMs = System.currentTimeMillis()
                        _isAppOpenReady.value = true
                        logEvent("AdMob", "AppOpen", AdDiagnosticLevel.SUCCESS, "Loaded ($adUnitId)")
                    }

                    override fun onAdFailedToLoad(err: LoadAdError) {
                        loadingAppOpen = false
                        cachedAppOpen = null
                        _isAppOpenReady.value = false
                        logEvent("AdMob", "AppOpen", AdDiagnosticLevel.ERROR, err.message, code = err.code)
                    }
                },
            )
        }.onFailure { err ->
            loadingAppOpen = false
            logEvent("AdMob", "AppOpen", AdDiagnosticLevel.ERROR, err.localizedMessage ?: "Load exception")
        }
    }

    fun maybeShowAppOpenOnForeground(
        activity: Activity?,
        config: GlobalMonetizationConfig,
        isLocked: Boolean,
        hasOpenPdf: Boolean,
    ) {
        if (isLocked || hasOpenPdf || activity == null) return
        val unitId = AdMobValidator.resolveEffectiveAppOpenId(config) ?: return
        val now = System.currentTimeMillis()
        if (lastAppOpenShownMs > 0L && (now - lastAppOpenShownMs) < 300_000L) return
        val ad = cachedAppOpen
        if (ad == null || (now - appOpenLoadedAtMs) > 4 * 3600_000L) {
            cachedAppOpen = null
            _isAppOpenReady.value = false
            preloadAppOpen(activity.applicationContext, unitId)
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                lastAppOpenShownMs = System.currentTimeMillis()
                logEvent("AdMob", "AppOpen", AdDiagnosticLevel.SUCCESS, "AppOpen displayed")
            }

            override fun onAdDismissedFullScreenContent() {
                cachedAppOpen = null
                _isAppOpenReady.value = false
                preloadAppOpen(activity.applicationContext, unitId)
            }

            override fun onAdFailedToShowFullScreenContent(err: AdError) {
                cachedAppOpen = null
                _isAppOpenReady.value = false
                logEvent("AdMob", "AppOpen", AdDiagnosticLevel.ERROR, err.message, code = err.code)
            }
        }
        ad.show(activity)
    }

    fun preloadNative(context: Context, adUnitId: String) {
        runCatching {
            val loader = AdLoader.Builder(context.applicationContext, adUnitId)
                .forNativeAd { ad ->
                    _nativeAd.value?.destroy()
                    _nativeAd.value = ad
                    logEvent("AdMob", "Native", AdDiagnosticLevel.SUCCESS, "Loaded ($adUnitId)")
                }
                .withAdListener(
                    object : AdListener() {
                        override fun onAdFailedToLoad(err: LoadAdError) {
                            logEvent("AdMob", "Native", AdDiagnosticLevel.ERROR, err.message, code = err.code)
                        }
                    },
                )
                .build()
            loader.loadAd(AdRequest.Builder().build())
        }.onFailure { err ->
            logEvent("AdMob", "Native", AdDiagnosticLevel.ERROR, err.localizedMessage ?: "Native load failed")
        }
    }
}

@Composable
fun AdBannerSlot(
    config: GlobalMonetizationConfig,
    currentRoute: String,
    hasOpenPdf: Boolean,
    isLocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val unitId = AdMobValidator.resolveEffectiveBannerId(config)
    val allowed = AdsManager.canShowAnyAdOnSurface(currentRoute, hasOpenPdf, isLocked)
    if (unitId == null || !allowed) return

    LaunchedEffect(unitId) {
        AdsManager.initializeIfNeeded(context, config)
    }

    var reloadCounter by remember(unitId) { mutableIntStateOf(0) }
    var adLoaded by remember(unitId) { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_banner_slot"),
        contentAlignment = Alignment.Center,
    ) {
        val widthDp = maxWidth.value.toInt().coerceIn(320, 728)
        key(unitId, reloadCounter) {
            var adViewRef by remember { mutableStateOf<AdView?>(null) }
            DisposableEffect(unitId) {
                onDispose {
                    runCatching { adViewRef?.destroy() }
                    adViewRef = null
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            AdView(ctx).apply {
                                adUnitId = unitId
                                val adSize = runCatching {
                                    AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, widthDp)
                                }.getOrDefault(AdSize.BANNER)
                                setAdSize(adSize)
                                adListener = object : AdListener() {
                                    override fun onAdLoaded() {
                                        adLoaded = true
                                        AdsManager.logEvent("AdMob", "Banner", AdDiagnosticLevel.SUCCESS, "Banner loaded ($unitId)")
                                    }

                                    override fun onAdFailedToLoad(err: LoadAdError) {
                                        adLoaded = false
                                        AdsManager.logEvent(
                                            "AdMob",
                                            "Banner",
                                            AdDiagnosticLevel.ERROR,
                                            "Banner failed: ${err.message} (${err.domain})",
                                            code = err.code,
                                        )
                                    }
                                }
                                adViewRef = this
                                runCatching { loadAd(AdRequest.Builder().build()) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!adLoaded) {
                        Text(
                            text = if (config.useTestAds) "AdMob Test Banner" else "Sponsored",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NativeAdCard(
    config: GlobalMonetizationConfig,
    isRtl: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val unitId = AdMobValidator.resolveEffectiveNativeId(config) ?: return
    val nativeAd by AdsManager.nativeAd.collectAsStateWithLifecycle()

    LaunchedEffect(unitId) {
        AdsManager.initializeIfNeeded(context, config)
        AdsManager.preloadNative(context, unitId)
    }

    val currentAd = nativeAd ?: return
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth().testTag("admob_native_card"),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = if (isRtl) "إعلان مدمج (Native Ad)" else "Sponsored (Native Ad)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
            AndroidView(
                factory = { ctx ->
                    val container = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                    }
                    val headline = TextView(ctx).apply {
                        textSize = 15f
                        setTextColor(android.graphics.Color.WHITE)
                    }
                    val body = TextView(ctx).apply {
                        textSize = 12f
                        setTextColor(android.graphics.Color.LTGRAY)
                    }
                    val cta = TextView(ctx).apply {
                        textSize = 13f
                        gravity = Gravity.CENTER
                        setPadding(20, 12, 20, 12)
                        setBackgroundColor(android.graphics.Color.parseColor("#5B3DF5"))
                        setTextColor(android.graphics.Color.WHITE)
                    }
                    container.addView(headline)
                    container.addView(body)
                    container.addView(cta)

                    NativeAdView(ctx).apply {
                        addView(container)
                        headlineView = headline
                        bodyView = body
                        callToActionView = cta
                    }
                },
                update = { adView ->
                    (adView.headlineView as? TextView)?.text = currentAd.headline ?: ""
                    (adView.bodyView as? TextView)?.text = currentAd.body ?: ""
                    val ctaView = adView.callToActionView as? TextView
                    if (currentAd.callToAction.isNullOrBlank()) {
                        ctaView?.visibility = android.view.View.GONE
                    } else {
                        ctaView?.visibility = android.view.View.VISIBLE
                        ctaView?.text = currentAd.callToAction
                    }
                    adView.setNativeAd(currentAd)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
