package com.example.domain.security

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.app.KeyguardManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class BiometricStatus {
    READY,
    NONE_ENROLLED,
    NO_HARDWARE,
    HARDWARE_UNAVAILABLE,
    SECURITY_UPDATE_REQUIRED,
    UNSUPPORTED,
}

data class BiometricCapability(
    val status: BiometricStatus,
    val hasBiometricHardware: Boolean,
    val isBiometricEnrolled: Boolean,
    val hasDeviceCredential: Boolean,
) {
    val canAuthenticateWithBiometrics: Boolean
        get() = status == BiometricStatus.READY

    val canAuthenticateWithSystem: Boolean
        get() = canAuthenticateWithBiometrics || hasDeviceCredential
}

enum class BiometricErrorKind {
    USER_CANCELED,
    NEGATIVE_BUTTON,
    LOCKOUT_TEMPORARY,
    LOCKOUT_PERMANENT,
    NO_BIOMETRICS,
    HARDWARE_ERROR,
    OTHER,
}

object BiometricAuthHelper {

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return current as? FragmentActivity
    }

    fun checkBiometricCapability(context: Context): BiometricCapability {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        val rawResult = runCatching { manager.canAuthenticate(authenticators) }
            .getOrDefault(BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED)

        val keyguardSecure = runCatching {
            val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.isDeviceSecure == true
        }.getOrDefault(false)

        val deviceCredentialAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val credResult = runCatching {
                manager.canAuthenticate(BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            }.getOrDefault(BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED)
            credResult == BiometricManager.BIOMETRIC_SUCCESS || keyguardSecure
        } else {
            keyguardSecure
        }

        val status = when (rawResult) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricStatus.READY
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricStatus.NONE_ENROLLED
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> BiometricStatus.NO_HARDWARE
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricStatus.HARDWARE_UNAVAILABLE
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED -> BiometricStatus.SECURITY_UPDATE_REQUIRED
            else -> BiometricStatus.UNSUPPORTED
        }

        val hasHardware = status != BiometricStatus.NO_HARDWARE && status != BiometricStatus.UNSUPPORTED
        val isEnrolled = status == BiometricStatus.READY
        return BiometricCapability(
            status = status,
            hasBiometricHardware = hasHardware,
            isBiometricEnrolled = isEnrolled,
            hasDeviceCredential = deviceCredentialAvailable,
        )
    }

    fun launchBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        allowDeviceCredentialOnly: Boolean = false,
        onSuccess: () -> Unit,
        onFailedAttempt: () -> Unit = {},
        onError: (BiometricErrorKind, String) -> Unit,
    ): Boolean {
        return try {
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailedAttempt()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val kind = when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED -> BiometricErrorKind.USER_CANCELED
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> BiometricErrorKind.NEGATIVE_BUTTON
                        BiometricPrompt.ERROR_LOCKOUT -> BiometricErrorKind.LOCKOUT_TEMPORARY
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> BiometricErrorKind.LOCKOUT_PERMANENT
                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> BiometricErrorKind.NO_BIOMETRICS
                        BiometricPrompt.ERROR_HW_NOT_PRESENT,
                        BiometricPrompt.ERROR_HW_UNAVAILABLE -> BiometricErrorKind.HARDWARE_ERROR
                        else -> BiometricErrorKind.OTHER
                    }
                    onError(kind, errString.toString())
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val builder = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setConfirmationRequired(false)

            if (allowDeviceCredentialOnly) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
            } else {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK,
                )
                builder.setNegativeButtonText(negativeButtonText.ifBlank { "Cancel" })
            }

            prompt.authenticate(builder.build())
            true
        } catch (t: Throwable) {
            onError(BiometricErrorKind.OTHER, t.localizedMessage ?: "Biometric authentication unavailable")
            false
        }
    }

    fun openBiometricEnrollSettings(context: Context): Boolean {
        val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK,
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        primaryIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }
}

object PinSecurityHelper {
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 8
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_COOLDOWN_MS = 30_000L

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it.isDigit() }
    }

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        require(pin.isNotEmpty() && saltHex.isNotEmpty()) { "PIN and salt must not be empty" }
        return try {
            val spec = PBEKeySpec(pin.toCharArray(), saltHex.toByteArray(Charsets.UTF_8), ITERATIONS, KEY_LENGTH_BITS)
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
            val derived = factory.generateSecret(spec).encoded
            spec.clearPassword()
            derived.joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            // Fallback to salted iterated SHA-256 only if PBKDF2 provider is unavailable
            val digest = MessageDigest.getInstance("SHA-256")
            var current = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
            repeat(512) {
                digest.reset()
                current = digest.digest(current)
            }
            current.joinToString("") { "%02x".format(it) }
        }
    }

    fun verifyPin(pin: String, storedHashHex: String?, storedSaltHex: String?): Boolean {
        if (pin.isEmpty() || storedHashHex.isNullOrBlank() || storedSaltHex.isNullOrBlank()) return false
        val computed = hashPin(pin, storedSaltHex)
        return MessageDigest.isEqual(
            computed.toByteArray(Charsets.UTF_8),
            storedHashHex.toByteArray(Charsets.UTF_8),
        )
    }
}
