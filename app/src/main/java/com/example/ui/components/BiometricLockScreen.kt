package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.UserSettings
import com.example.domain.security.BiometricAuthHelper
import com.example.domain.security.BiometricErrorKind
import com.example.domain.security.BiometricStatus
import com.example.domain.security.PinSecurityHelper
import com.example.ui.PinVerifyResult
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalWebForgeColors
import com.example.ui.theme.WebForgeAccent
import com.example.ui.theme.WebForgePrimary
import com.example.ui.theme.WebForgePrimaryBright
import com.example.ui.theme.WebForgeSoftViolet
import kotlinx.coroutines.delay

@Composable
fun BiometricLockScreen(
    settings: UserSettings,
    onUnlockSuccess: () -> Unit,
    onVerifyBackupPin: (String) -> PinVerifyResult,
    onGetPinLockoutRemainingSec: () -> Int,
    onPromptActiveChanged: (Boolean) -> Unit,
    onMinimizeApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isRtl = settings.language.isRtl
    val ext = LocalWebForgeColors.current
    val activity = remember(context) { BiometricAuthHelper.findFragmentActivity(context) }

    var capability by remember { mutableStateOf(BiometricAuthHelper.checkBiometricCapability(context)) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isErrorFeedback by remember { mutableStateOf(false) }
    var showPinEntry by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var lockoutRemainingSec by remember { mutableIntStateOf(onGetPinLockoutRemainingSec()) }
    var autoPromptLaunched by remember { mutableStateOf(false) }

    // Block Back button from bypassing lock screen
    BackHandler(enabled = true) {
        onMinimizeApp()
    }

    LaunchedEffect(showPinEntry, lockoutRemainingSec) {
        if (lockoutRemainingSec > 0) {
            delay(1000L)
            lockoutRemainingSec = onGetPinLockoutRemainingSec()
        }
    }

    fun triggerBiometric(useDeviceCredential: Boolean = false) {
        capability = BiometricAuthHelper.checkBiometricCapability(context)
        val act = activity
        if (act == null) {
            isErrorFeedback = true
            feedbackMessage = if (isRtl) {
                "تعذر تهيئة نافذة المصادقة على هذا النشاط."
            } else {
                "Unable to initialize biometric prompt."
            }
            return
        }

        if (!useDeviceCredential && !capability.canAuthenticateWithBiometrics) {
            if (capability.hasDeviceCredential && settings.allowDeviceCredentialFallback) {
                triggerBiometric(useDeviceCredential = true)
                return
            }
            if (settings.hasBackupPin) {
                showPinEntry = true
                isErrorFeedback = true
                feedbackMessage = if (isRtl) {
                    "البصمة غير مفعّلة على الجهاز، يرجى إدخال رمز PIN الاحتياطي."
                } else {
                    "Biometrics unavailable on device. Please enter your backup PIN."
                }
                return
            }
            isErrorFeedback = true
            feedbackMessage = when (capability.status) {
                BiometricStatus.NONE_ENROLLED -> if (isRtl) {
                    "لم يتم تسجيل بصمة إصبع أو وجه في إعدادات الجهاز."
                } else {
                    "No fingerprint or face enrolled in device settings."
                }
                BiometricStatus.NO_HARDWARE, BiometricStatus.UNSUPPORTED -> if (isRtl) {
                    "هذا الجهاز لا يدعم المستشعر الحيوي."
                } else {
                    "Biometric hardware is not available on this device."
                }
                else -> if (isRtl) {
                    "المصادقة الحيوية غير متاحة حالياً."
                } else {
                    "Biometric authentication is currently unavailable."
                }
            }
            return
        }

        if (useDeviceCredential && !capability.canAuthenticateWithSystem) {
            if (settings.hasBackupPin) {
                showPinEntry = true
            }
            isErrorFeedback = true
            feedbackMessage = if (isRtl) {
                "لا توجد وسيلة قفل نشطة على النظام."
            } else {
                "No system screen lock configured."
            }
            return
        }

        onPromptActiveChanged(true)
        val negativeText = when {
            settings.hasBackupPin -> if (isRtl) "استخدام رمز PIN" else "Use Backup PIN"
            else -> if (isRtl) "إلغاء" else "Cancel"
        }

        val launched = BiometricAuthHelper.launchBiometricPrompt(
            activity = act,
            title = if (isRtl) "مرحباً بك مجدداً" else "Welcome back",
            subtitle = if (isRtl) "تحقق من هويتك للوصول إلى مشاريعك" else "Verify your identity to access your projects",
            negativeButtonText = negativeText,
            allowDeviceCredentialOnly = useDeviceCredential,
            onSuccess = {
                onPromptActiveChanged(false)
                isErrorFeedback = false
                feedbackMessage = null
                onUnlockSuccess()
            },
            onFailedAttempt = {
                isErrorFeedback = true
                feedbackMessage = if (isRtl) {
                    "لم تتطابق البصمة، حاول مرة أخرى."
                } else {
                    "Biometric not recognized. Try again."
                }
            },
            onError = { kind, errString ->
                onPromptActiveChanged(false)
                when (kind) {
                    BiometricErrorKind.NEGATIVE_BUTTON -> {
                        if (settings.hasBackupPin) {
                            showPinEntry = true
                            feedbackMessage = null
                        } else {
                            isErrorFeedback = false
                            feedbackMessage = if (isRtl) {
                                "اضغط «استخدام البصمة» للمتابعة."
                            } else {
                                "Tap 'Use Fingerprint' to continue."
                            }
                        }
                    }
                    BiometricErrorKind.USER_CANCELED -> {
                        isErrorFeedback = false
                        feedbackMessage = if (isRtl) {
                            "تم إلغاء التحقق. اضغط «استخدام البصمة» لفتح التطبيق."
                        } else {
                            "Verification canceled. Tap 'Use Fingerprint' to unlock."
                        }
                    }
                    BiometricErrorKind.LOCKOUT_TEMPORARY -> {
                        isErrorFeedback = true
                        feedbackMessage = if (isRtl) {
                            "تم إيقاف مستشعر البصمة مؤقتاً بسبب كثرة المحاولات. انتظر 30 ثانية أو استخدم البديل."
                        } else {
                            "Too many attempts. Sensor locked for 30s or use backup method."
                        }
                        if (settings.hasBackupPin) showPinEntry = true
                    }
                    BiometricErrorKind.LOCKOUT_PERMANENT -> {
                        isErrorFeedback = true
                        feedbackMessage = if (isRtl) {
                            "المستشعر مقفل، يرجى فتح القفل عبر رمز الجهاز أو رمز PIN."
                        } else {
                            "Biometric locked. Use device screen lock or backup PIN."
                        }
                        if (settings.hasBackupPin) showPinEntry = true
                    }
                    BiometricErrorKind.NO_BIOMETRICS -> {
                        isErrorFeedback = true
                        feedbackMessage = if (isRtl) {
                            "لا توجد بصمات مسجلة في النظام."
                        } else {
                            "No biometrics enrolled on this device."
                        }
                    }
                    else -> {
                        isErrorFeedback = true
                        feedbackMessage = errString.ifBlank {
                            if (isRtl) "فشل التحقق، حاول مرة أخرى." else "Authentication failed."
                        }
                    }
                }
            },
        )
        if (!launched) {
            onPromptActiveChanged(false)
        }
    }

    LaunchedEffect(Unit) {
        if (!autoPromptLaunched) {
            autoPromptLaunched = true
            capability = BiometricAuthHelper.checkBiometricCapability(context)
            delay(180L)
            if (capability.canAuthenticateWithBiometrics) {
                triggerBiometric(useDeviceCredential = false)
            } else if (capability.hasDeviceCredential && settings.allowDeviceCredentialFallback && !settings.hasBackupPin) {
                triggerBiometric(useDeviceCredential = true)
            } else if (settings.hasBackupPin) {
                showPinEntry = true
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "biometricPulse")
    val outerScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "outerRingScale",
    )
    val innerGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "innerGlowAlpha",
    )

    val lockBackgroundBrush = Brush.verticalGradient(
        listOf(
            Color(0xFF0A081C),
            Color(0xFF17103C),
            Color(0xFF0C0A20),
        ),
    )

    // Consume all pointer events so nothing behind can ever receive touches
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(lockBackgroundBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("biometric_lock_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Brand Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF1C1742),
                    border = BorderStroke(1.5.dp, WebForgePrimaryBright.copy(alpha = 0.55f)),
                    shadowElevation = 12.dp,
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.webforge_icon_default),
                        contentDescription = "WebForge",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp)),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = WebForgeSoftViolet,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "WebForge",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Center Security Prompt or PIN Entry
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!showPinEntry) {
                    // Animated Glowing Fingerprint Emblem
                    Box(
                        modifier = Modifier
                            .size(152.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { triggerBiometric(useDeviceCredential = false) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(144.dp)
                                .scale(outerScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            WebForgePrimary.copy(alpha = innerGlowAlpha * 0.55f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(CircleShape)
                                .background(WebForgePrimary.copy(alpha = 0.16f))
                                .border(
                                    1.5.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            WebForgePrimaryBright.copy(alpha = 0.9f),
                                            WebForgeAccent.copy(alpha = 0.7f),
                                        ),
                                    ),
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = if (isRtl) "بصمة الإصبع" else "Fingerprint",
                                tint = WebForgeSoftViolet,
                                modifier = Modifier.size(62.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = if (isRtl) "مرحباً بك مجدداً" else "Welcome back",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("lock_screen_title"),
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = if (isRtl) {
                            "تحقق من هويتك للوصول إلى مشاريعك"
                        } else {
                            "Verify your identity to access your projects"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB8BEE8),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                } else {
                    // Backup PIN Entry View
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF18133D),
                        border = BorderStroke(1.dp, WebForgePrimaryBright.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.Lock, null, tint = WebForgeSoftViolet, modifier = Modifier.size(20.dp))
                                Text(
                                    text = if (isRtl) "أدخل رمز PIN الاحتياطي" else "Enter Backup PIN",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            // PIN Dot Indicators
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp),
                            ) {
                                val slots = maxOf(4, pinInput.length).coerceAtMost(8)
                                repeat(slots) { idx ->
                                    val filled = idx < pinInput.length
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(if (filled) WebForgeAccent else Color(0xFF2B2461))
                                            .border(
                                                1.dp,
                                                if (filled) WebForgeAccent else WebForgeSoftViolet.copy(alpha = 0.4f),
                                                CircleShape,
                                            ),
                                    )
                                }
                            }

                            if (lockoutRemainingSec > 0) {
                                Text(
                                    text = if (isRtl) {
                                        "محاولات كثيرة خاطئة. انتظر $lockoutRemainingSec ثانية."
                                    } else {
                                        "Too many wrong attempts. Wait ${lockoutRemainingSec}s."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFF6B8B),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            // Numeric Keypad
                            val rows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9"),
                                listOf("DEL", "0", "OK"),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                rows.forEach { row ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        row.forEach { key ->
                                            val enabled = lockoutRemainingSec <= 0
                                            Surface(
                                                onClick = {
                                                    if (!enabled) return@Surface
                                                    when (key) {
                                                        "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                                        "OK" -> {
                                                            when (val res = onVerifyBackupPin(pinInput)) {
                                                                PinVerifyResult.Success -> {
                                                                    pinInput = ""
                                                                    feedbackMessage = null
                                                                    onUnlockSuccess()
                                                                }
                                                                is PinVerifyResult.LockedOut -> {
                                                                    lockoutRemainingSec = res.remainingSeconds
                                                                    pinInput = ""
                                                                    isErrorFeedback = true
                                                                    feedbackMessage = if (isRtl) {
                                                                        "تم القفل مؤقتاً لمدة ${res.remainingSeconds} ثانية."
                                                                    } else {
                                                                        "Locked out for ${res.remainingSeconds}s."
                                                                    }
                                                                }
                                                                is PinVerifyResult.Invalid -> {
                                                                    pinInput = ""
                                                                    isErrorFeedback = true
                                                                    feedbackMessage = if (isRtl) {
                                                                        "رمز PIN غير صحيح (المحاولات المتبقية: ${res.attemptsLeft})"
                                                                    } else {
                                                                        "Incorrect PIN (${res.attemptsLeft} attempts left)"
                                                                    }
                                                                }
                                                                PinVerifyResult.NotConfigured -> {
                                                                    showPinEntry = false
                                                                }
                                                            }
                                                        }
                                                        else -> {
                                                            if (pinInput.length < PinSecurityHelper.MAX_PIN_LENGTH) {
                                                                pinInput += key
                                                            }
                                                        }
                                                    }
                                                },
                                                enabled = enabled,
                                                shape = RoundedCornerShape(16.dp),
                                                color = when (key) {
                                                    "OK" -> WebForgePrimary
                                                    "DEL" -> Color(0xFF251E54)
                                                    else -> Color(0xFF211B4D)
                                                },
                                                border = BorderStroke(1.dp, Color(0xFF39317A)),
                                                modifier = Modifier
                                                    .size(width = 78.dp, height = 52.dp)
                                                    .testTag("pin_key_$key"),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    when (key) {
                                                        "DEL" -> Icon(
                                                            Icons.AutoMirrored.Rounded.Backspace,
                                                            contentDescription = if (isRtl) "حذف" else "Delete",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                        "OK" -> Icon(
                                                            Icons.Rounded.CheckCircle,
                                                            contentDescription = if (isRtl) "تأكيد" else "Confirm",
                                                            tint = Color.White,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                        else -> Text(
                                                            text = key,
                                                            fontSize = 20.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color.White,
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

                // Inline Status / Error Feedback
                AnimatedVisibility(visible = !feedbackMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isErrorFeedback) Color(0xFF3C1628) else Color(0xFF1F1B4A),
                        border = BorderStroke(
                            1.dp,
                            if (isErrorFeedback) Color(0xFFFF5C7C).copy(alpha = 0.6f) else WebForgeSoftViolet.copy(alpha = 0.45f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (isErrorFeedback) Icons.Rounded.ErrorOutline else Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (isErrorFeedback) Color(0xFFFF6B8B) else WebForgeAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = feedbackMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Bottom Unlock Action Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                GradientButton(
                    text = if (isRtl) "استخدام البصمة" else "Use Fingerprint",
                    icon = Icons.Rounded.Fingerprint,
                    onClick = {
                        showPinEntry = false
                        triggerBiometric(useDeviceCredential = false)
                    },
                    brush = Brush.horizontalGradient(listOf(WebForgePrimary, WebForgePrimaryBright, WebForgeAccent)),
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "lock_use_biometric_button",
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (settings.hasBackupPin) {
                        OutlinedGlowButton(
                            text = if (showPinEntry) {
                                if (isRtl) "العودة للبصمة" else "Back to Biometric"
                            } else {
                                if (isRtl) "رمز PIN احتياطي" else "Backup PIN"
                            },
                            icon = Icons.Rounded.Password,
                            onClick = {
                                showPinEntry = !showPinEntry
                                pinInput = ""
                                feedbackMessage = null
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "lock_toggle_pin_button",
                        )
                    }
                    if (capability.hasDeviceCredential && settings.allowDeviceCredentialFallback) {
                        OutlinedGlowButton(
                            text = if (isRtl) "قفل الجهاز" else "Device Lock",
                            icon = Icons.Rounded.Lock,
                            onClick = {
                                showPinEntry = false
                                triggerBiometric(useDeviceCredential = true)
                            },
                            modifier = Modifier.weight(1f),
                            testTag = "lock_device_credential_button",
                        )
                    }
                }

                if (capability.status == BiometricStatus.NONE_ENROLLED) {
                    TextButton(
                        onClick = { BiometricAuthHelper.openBiometricEnrollSettings(context) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, null, tint = ext.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isRtl) "إعداد البصمة في الجهاز" else "Enroll Biometrics in Settings",
                            color = ext.accent,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SetBackupPinDialog(
    isRtl: Boolean,
    hasExistingPin: Boolean,
    onSavePin: (String) -> Unit,
    onRemovePin: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (hasExistingPin) {
                    if (isRtl) "تغيير رمز PIN الاحتياطي" else "Change Backup PIN"
                } else {
                    if (isRtl) "تعيين رمز PIN احتياطي" else "Set Backup PIN"
                },
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isRtl) {
                        "أدخل رمزاً رقمياً من 4 إلى 8 أرقام كخيار احتياطي مشفّر عند تعذر استخدام البصمة."
                    } else {
                        "Enter a 4–8 digit PIN stored with salted cryptographic hashing as a backup unlock method."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= PinSecurityHelper.MAX_PIN_LENGTH && next.all { it.isDigit() }) {
                            pin = next
                            errorMsg = null
                        }
                    },
                    label = { Text(if (isRtl) "رمز PIN (4-8 أرقام)" else "PIN (4–8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("set_backup_pin_input"),
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { next ->
                        if (next.length <= PinSecurityHelper.MAX_PIN_LENGTH && next.all { it.isDigit() }) {
                            confirmPin = next
                            errorMsg = null
                        }
                    },
                    label = { Text(if (isRtl) "تأكيد رمز PIN" else "Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("confirm_backup_pin_input"),
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (hasExistingPin && onRemovePin != null) {
                    TextButton(
                        onClick = {
                            onRemovePin()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("remove_backup_pin_button"),
                    ) {
                        Text(
                            text = if (isRtl) "حذف رمز PIN الاحتياطي" else "Remove Backup PIN",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        !PinSecurityHelper.isValidPinFormat(pin) -> {
                            errorMsg = if (isRtl) "يجب أن يكون الرمز من 4 إلى 8 أرقام" else "PIN must be 4 to 8 digits"
                        }
                        pin != confirmPin -> {
                            errorMsg = if (isRtl) "الرمزان غير متطابقين" else "PINs do not match"
                        }
                        else -> {
                            onSavePin(pin)
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("save_backup_pin_button"),
            ) {
                Text(if (isRtl) "حفظ الرمز" else "Save PIN", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isRtl) "إلغاء" else "Cancel")
            }
        },
    )
}

@Composable
fun VerifyPinBeforeChangeDialog(
    isRtl: Boolean,
    onVerifyPin: (String) -> Boolean,
    onVerified: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (isRtl) "تأكيد رمز PIN الحالي" else "Confirm Current PIN",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isRtl) {
                        "أدخل رمز PIN الاحتياطي للمتابعة وتعديل إعدادات الحماية."
                    } else {
                        "Enter your current backup PIN to modify security settings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { next ->
                        if (next.length <= PinSecurityHelper.MAX_PIN_LENGTH && next.all { it.isDigit() }) {
                            pin = next
                            errorMsg = null
                        }
                    },
                    label = { Text(if (isRtl) "رمز PIN" else "PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("verify_current_pin_input"),
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (onVerifyPin(pin)) {
                        onVerified()
                        onDismiss()
                    } else {
                        errorMsg = if (isRtl) "رمز PIN غير صحيح" else "Incorrect PIN"
                    }
                },
                modifier = Modifier.testTag("verify_current_pin_confirm"),
            ) {
                Text(if (isRtl) "تحقق" else "Verify", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isRtl) "إلغاء" else "Cancel")
            }
        },
    )
}
