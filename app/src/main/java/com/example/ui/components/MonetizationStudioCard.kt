package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Web
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.ads.AdDiagnosticLevel
import com.example.domain.ads.AdIdValidationResult
import com.example.domain.ads.AdMobValidator
import com.example.domain.ads.AdsManager
import com.example.domain.ads.GlobalMonetizationConfig
import com.example.domain.ads.GoogleTestAdIds
import com.example.domain.ads.NativeAdCard
import com.example.domain.ads.WebAdHtmlInjector
import com.example.domain.ads.WebAdProvider
import com.example.domain.security.BiometricAuthHelper
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MonetizationStudioCard(
    config: GlobalMonetizationConfig,
    isRtl: Boolean,
    onConfigChange: (GlobalMonetizationConfig) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onInjectWebAdIntoProject: ((WebAdProvider, String) -> Unit)? = null,
    syncButtonLabel: String? = null,
    onSyncAction: (() -> Unit)? = null,
) {
    val ext = LocalWebForgeColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val activity = remember(context) { BiometricAuthHelper.findFragmentActivity(context) }

    val sdkInitialized by AdsManager.isSdkInitialized.collectAsStateWithLifecycle()
    val adapterSummary by AdsManager.adapterSummary.collectAsStateWithLifecycle()
    val isInterstitialReady by AdsManager.isInterstitialReady.collectAsStateWithLifecycle()
    val isRewardedReady by AdsManager.isRewardedReady.collectAsStateWithLifecycle()
    val isAppOpenReady by AdsManager.isAppOpenReady.collectAsStateWithLifecycle()
    val diagnostics by AdsManager.diagnostics.collectAsStateWithLifecycle()

    var showDiagnostics by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth().testTag("monetization_studio_card"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.MonetizationOn, null, tint = ext.success, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isRtl) "الإعلانات وتحقيق الدخل (AdMob SDK)" else "Ads & Monetization (AdMob SDK)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ext.success,
                        )
                        Text(
                            text = if (isRtl) "دمج فعلي عبر Google Mobile Ads SDK + إعلانات الويب"
                            else "Real Google Mobile Ads SDK + WebView JS Ads",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = config.adsEnabled,
                    onCheckedChange = { enabled ->
                        val updated = config.copy(adsEnabled = enabled)
                        onConfigChange(updated)
                        if (enabled) AdsManager.initializeIfNeeded(context, updated)
                    },
                    modifier = Modifier.testTag("monetization_master_switch"),
                )
            }

            if (syncButtonLabel != null && onSyncAction != null) {
                OutlinedButton(
                    onClick = onSyncAction,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(syncButtonLabel, fontWeight = FontWeight.SemiBold)
                }
            }

            AnimatedVisibility(visible = config.adsEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Network 1: Google AdMob SDK
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AdsClick, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Google AdMob (Android SDK)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.accent,
                                    )
                                }
                                Switch(
                                    checked = config.admobEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(admobEnabled = it)) },
                                )
                            }

                            if (config.admobEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isRtl) "وضع الإعلانات التجريبية (Google Test Ads)" else "Use Official Google Test Ads",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = if (isRtl) "يحمي حسابك من النقرات غير الصالحة أثناء التجربة"
                                            else "Prevents invalid traffic during testing",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = config.useTestAds,
                                        onCheckedChange = { onConfigChange(config.copy(useTestAds = it)) },
                                        modifier = Modifier.testTag("admob_test_mode_switch"),
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        val filled = config.copy(
                                            admobAppId = GoogleTestAdIds.APP_ID,
                                            admobBannerId = GoogleTestAdIds.BANNER,
                                            admobInterstitialId = GoogleTestAdIds.INTERSTITIAL,
                                            admobRewardedId = GoogleTestAdIds.REWARDED,
                                            admobNativeId = GoogleTestAdIds.NATIVE,
                                            admobAppOpenId = GoogleTestAdIds.APP_OPEN,
                                            useTestAds = true,
                                        )
                                        onConfigChange(filled)
                                        AdsManager.initializeIfNeeded(context, filled)
                                        onStatusMessage(
                                            if (isRtl) "تم تعبئة معرفات Google AdMob التجريبية ✓"
                                            else "Filled official Google AdMob test IDs ✓",
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("admob_fill_test_ids_btn"),
                                ) {
                                    Icon(Icons.Rounded.Science, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isRtl) "ملء معرفات Google التجريبية" else "Fill Official Google Test IDs",
                                    )
                                }

                                val appIdRes = AdMobValidator.validateAppId(config.admobAppId)
                                LtrAdIdField(
                                    value = config.admobAppId,
                                    onValueChange = { onConfigChange(config.copy(admobAppId = it.trim())) },
                                    label = "AdMob App ID (~)",
                                    validation = appIdRes,
                                    isRtl = isRtl,
                                    testTag = "admob_app_id_input",
                                )

                                // Banner Unit + Toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isRtl) "إعلان البانر التكيفي (Adaptive Banner)" else "Adaptive Banner Ad",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Switch(
                                        checked = config.bannerEnabled,
                                        onCheckedChange = { onConfigChange(config.copy(bannerEnabled = it)) },
                                    )
                                }
                                if (config.bannerEnabled) {
                                    LtrAdIdField(
                                        value = config.admobBannerId,
                                        onValueChange = { onConfigChange(config.copy(admobBannerId = it.trim())) },
                                        label = "AdMob Banner ID (/)",
                                        validation = AdMobValidator.validateUnitId(config.admobBannerId),
                                        isRtl = isRtl,
                                        testTag = "admob_banner_id_input",
                                    )
                                }

                                // Interstitial Unit + Toggle + Cooldown + Test Trigger
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isRtl) "الإعلان البيني (Interstitial)" else "Interstitial Ad",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Switch(
                                        checked = config.interstitialEnabled,
                                        onCheckedChange = { onConfigChange(config.copy(interstitialEnabled = it)) },
                                    )
                                }
                                if (config.interstitialEnabled) {
                                    LtrAdIdField(
                                        value = config.admobInterstitialId,
                                        onValueChange = { onConfigChange(config.copy(admobInterstitialId = it.trim())) },
                                        label = "AdMob Interstitial ID (/)",
                                        validation = AdMobValidator.validateUnitId(config.admobInterstitialId),
                                        isRtl = isRtl,
                                        testTag = "admob_interstitial_id_input",
                                    )
                                    Text(
                                        text = if (isRtl) "الفاصل الزمني الأدنى (لا يظهر داخل المحرر أو PDF)"
                                        else "Minimum cooldown (never shown inside Editor or PDF)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        listOf(60, 120, 240).forEach { sec ->
                                            FilterChip(
                                                selected = config.interstitialCooldownSec == sec,
                                                onClick = { onConfigChange(config.copy(interstitialCooldownSec = sec)) },
                                                label = { Text("${sec}s") },
                                            )
                                        }
                                        Spacer(Modifier.weight(1f))
                                        TextButton(
                                            onClick = {
                                                AdsManager.testShowInterstitialNow(activity, config) { msg ->
                                                    onStatusMessage(msg)
                                                }
                                            },
                                            modifier = Modifier.testTag("admob_test_interstitial_btn"),
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isRtl) "تجربة" else "Test")
                                        }
                                    }
                                }

                                // Rewarded Unit
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isRtl) "إعلان بمكافأة (Rewarded Ad)" else "Rewarded Ad",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Switch(
                                        checked = config.rewardedEnabled,
                                        onCheckedChange = { onConfigChange(config.copy(rewardedEnabled = it)) },
                                    )
                                }
                                if (config.rewardedEnabled) {
                                    LtrAdIdField(
                                        value = config.admobRewardedId,
                                        onValueChange = { onConfigChange(config.copy(admobRewardedId = it.trim())) },
                                        label = "AdMob Rewarded Unit ID (ca-app-pub-.../...)",
                                        validation = AdMobValidator.validateUnitId(config.admobRewardedId),
                                        isRtl = isRtl,
                                        testTag = "admob_rewarded_id_input",
                                    )
                                    TextButton(
                                        onClick = {
                                            AdsManager.showRewardedNow(
                                                activity = activity,
                                                config = config,
                                                onStatus = onStatusMessage,
                                                onRewardEarned = { amount, type ->
                                                    onStatusMessage(
                                                        if (isRtl) "تم استلام المكافأة: $amount $type ✓"
                                                        else "Reward earned: $amount $type ✓",
                                                    )
                                                },
                                            )
                                        },
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (isRtl) "اختبار إعلان المكافأة" else "Test Rewarded Ad")
                                    }
                                }

                                // Native Unit
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isRtl) "إعلان مدمج (Native Advanced)" else "Native Ad",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Switch(
                                        checked = config.nativeEnabled,
                                        onCheckedChange = { onConfigChange(config.copy(nativeEnabled = it)) },
                                    )
                                }
                                if (config.nativeEnabled) {
                                    LtrAdIdField(
                                        value = config.admobNativeId,
                                        onValueChange = { onConfigChange(config.copy(admobNativeId = it.trim())) },
                                        label = "AdMob Native Unit ID (ca-app-pub-.../...)",
                                        validation = AdMobValidator.validateUnitId(config.admobNativeId),
                                        isRtl = isRtl,
                                        testTag = "admob_native_id_input",
                                    )
                                    NativeAdCard(config = config, isRtl = isRtl)
                                }

                                // App Open Unit
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = if (isRtl) "إعلان فتح التطبيق (App Open)" else "App Open Ad",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Switch(
                                        checked = config.appOpenEnabled,
                                        onCheckedChange = { onConfigChange(config.copy(appOpenEnabled = it)) },
                                    )
                                }
                                if (config.appOpenEnabled) {
                                    LtrAdIdField(
                                        value = config.admobAppOpenId,
                                        onValueChange = { onConfigChange(config.copy(admobAppOpenId = it.trim())) },
                                        label = "AdMob App Open Unit ID (ca-app-pub-.../...)",
                                        validation = AdMobValidator.validateUnitId(config.admobAppOpenId),
                                        isRtl = isRtl,
                                        testTag = "admob_app_open_id_input",
                                    )
                                }

                                Surface(
                                    color = ext.accent.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Rounded.Info, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (isRtl) {
                                                "ملاحظة تقنية: التطبيق يستخدم Google AdMob SDK الرسمي (play-services-ads). معرف App ID الخاص بـ AndroidManifest يُضبط عند البناء، وعند تصدير مشروع أندرويد (.zip) يتم حقن معرفاتك وربط البانر والبيني تلقائياً."
                                            } else {
                                                "Note: Uses official Google Mobile Ads SDK. Manifest App ID is configured at build time, and exported Android Studio projects (.zip) automatically wire your App ID, Banner, and Interstitial units."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Network 2: WebView / HTML-JS Ad Networks (AdSense / Adsterra / Monetag)
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Web, null, tint = ext.success, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isRtl) "إعلانات الويب HTML/JS (AdSense / Adsterra / Monetag)" else "WebView HTML/JS Ads (AdSense / Adsterra / Monetag)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.success,
                                    )
                                }
                                Switch(
                                    checked = config.webAdsEnabled,
                                    onCheckedChange = { onConfigChange(config.copy(webAdsEnabled = it)) },
                                )
                            }

                            if (config.webAdsEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    WebAdProvider.entries.forEach { provider ->
                                        FilterChip(
                                            selected = config.webAdProvider == provider,
                                            onClick = { onConfigChange(config.copy(webAdProvider = provider)) },
                                            label = { Text(if (isRtl) provider.labelAr else provider.labelEn) },
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        onConfigChange(
                                            config.copy(webAdCode = WebAdHtmlInjector.sampleSnippet(config.webAdProvider)),
                                        )
                                    },
                                ) {
                                    Text(if (isRtl) "تعبئة قالب الكود لهذه الشبكة" else "Insert Provider Template Snippet")
                                }
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    OutlinedTextField(
                                        value = config.webAdCode,
                                        onValueChange = { onConfigChange(config.copy(webAdCode = it)) },
                                        label = { Text("HTML / JS Ad Tag (<script> / <ins>)") },
                                        maxLines = 5,
                                        textStyle = TextStyle(
                                            fontFamily = MonoFontFamily,
                                            fontSize = 12.sp,
                                            textDirection = TextDirection.Ltr,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().testTag("web_ad_script_input"),
                                    )
                                }
                                if (onInjectWebAdIntoProject != null) {
                                    OutlinedButton(
                                        enabled = config.webAdCode.isNotBlank(),
                                        onClick = { onInjectWebAdIntoProject(config.webAdProvider, config.webAdCode) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            if (isRtl) "حقن كود الإعلان في index.html الآن"
                                            else "Inject Ad Tag into Current Project HTML",
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Diagnostics Panel
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        border = BorderStroke(1.dp, ext.cardBorder),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.BugReport, null, tint = ext.accent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (isRtl) "تشخيص وحالة الإعلانات (${diagnostics.size})"
                                        else "Ad Diagnostics (${diagnostics.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                IconButton(onClick = { showDiagnostics = !showDiagnostics }) {
                                    Icon(
                                        imageVector = if (showDiagnostics) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusPill(
                                    label = if (sdkInitialized) "SDK OK" else "SDK Idle",
                                    ok = sdkInitialized,
                                )
                                StatusPill("Interstitial", isInterstitialReady)
                                StatusPill("Rewarded", isRewardedReady)
                                StatusPill("AppOpen", isAppOpenReady)
                            }

                            Text(
                                text = adapterSummary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            AnimatedVisibility(visible = showDiagnostics) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            onClick = {
                                                val dump = diagnostics.joinToString("\n") { d ->
                                                    "[${d.level}] ${d.network}/${d.placement} code=${d.code ?: "-"}: ${d.message}"
                                                }
                                                clipboard.setText(AnnotatedString(dump))
                                                onStatusMessage(if (isRtl) "تم نسخ سجل الإعلانات ✓" else "Ad log copied ✓")
                                            },
                                        ) {
                                            Icon(Icons.Rounded.ContentCopy, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isRtl) "نسخ السجل" else "Copy Log")
                                        }
                                        TextButton(onClick = { AdsManager.clearDiagnostics() }) {
                                            Icon(Icons.Rounded.CleaningServices, null, Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isRtl) "مسح" else "Clear")
                                        }
                                    }
                                    if (diagnostics.isEmpty()) {
                                        Text(
                                            text = if (isRtl) "لا توجد أحداث مسجلة بعد. فعّل الإعلانات أو جرّب وحدة."
                                            else "No events logged yet.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 180.dp)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            diagnostics.take(25).forEach { item ->
                                                val tint = when (item.level) {
                                                    AdDiagnosticLevel.SUCCESS -> ext.success
                                                    AdDiagnosticLevel.ERROR -> MaterialTheme.colorScheme.error
                                                    AdDiagnosticLevel.WARN -> ext.warning
                                                    AdDiagnosticLevel.INFO -> ext.accent
                                                }
                                                Text(
                                                    text = "${timeFmt.format(Date(item.timestampMs))} • ${item.placement} ${item.code?.let { "[$it] " } ?: ""}${item.message}",
                                                    style = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp),
                                                    color = tint,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LtrAdIdField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    validation: AdIdValidationResult,
    isRtl: Boolean,
    testTag: String,
) {
    val ext = LocalWebForgeColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                isError = value.isNotBlank() && !validation.isValid,
                textStyle = TextStyle(
                    fontFamily = MonoFontFamily,
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDirection = TextDirection.Ltr,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag(testTag),
            )
        }
        if (value.isNotBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (validation.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = if (validation.isValid) ext.success else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isRtl) validation.messageAr else validation.messageEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (validation.isValid) ext.success else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun StatusPill(label: String, ok: Boolean) {
    val ext = LocalWebForgeColors.current
    val tint = if (ok) ext.success else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(0.5.dp, tint.copy(alpha = 0.4f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
