package com.quranforwomen.app.feature.journal

import com.quranforwomen.app.platform.PlatformContext
import com.quranforwomen.app.platform.elapsedRealtime
import com.quranforwomen.app.platform.onMain
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication

private var journalPromptAskedAt = 0L

/** Face ID or Touch ID, falling back to the passcode. With no passcode set there is nothing to check. */
internal actual fun journalAuthenticate(context: PlatformContext, title: String, onResult: (Boolean) -> Unit) {
    val now = elapsedRealtime()
    if (now - journalPromptAskedAt < 800) return
    journalPromptAskedAt = now
    val auth = LAContext()
    if (!auth.canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error = null)) {
        onResult(true)
        return
    }
    auth.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, localizedReason = title) { ok, _ ->
        onMain { onResult(ok) }
    }
}
