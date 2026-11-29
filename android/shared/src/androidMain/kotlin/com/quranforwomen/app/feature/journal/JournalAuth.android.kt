package com.quranforwomen.app.feature.journal

import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.quranforwomen.app.platform.PlatformContext
import com.quranforwomen.app.platform.elapsedRealtime

private fun PlatformContext.findFragmentActivity(): FragmentActivity? {
    var c: PlatformContext? = this
    while (c != null) {
        if (c is FragmentActivity) return c
        c = (c as? ContextWrapper)?.baseContext
    }
    return null
}

/** When the last prompt was asked for. Only guards against a double tap; it can never get stuck
 *  the way a "showing" flag can when Android dismisses the prompt without telling the app. */
private var journalPromptAskedAt = 0L

/**
 * Fingerprint, face or screen lock. Calls back on the main thread.
 * With no screen lock set up on the phone there is nothing to check, so it opens, as on iPhone.
 */
internal actual fun journalAuthenticate(context: PlatformContext, title: String, onResult: (Boolean) -> Unit) {
    val activity = context.findFragmentActivity() ?: return onResult(false)
    val now = elapsedRealtime()
    if (now - journalPromptAskedAt < 800) return
    journalPromptAskedAt = now
    val authenticators = BIOMETRIC_WEAK or DEVICE_CREDENTIAL
    if (BiometricManager.from(activity).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
        onResult(true)
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onResult(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false)
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setAllowedAuthenticators(authenticators)
        .build()
    runCatching { prompt.authenticate(info) }.onFailure { onResult(false) }
}
