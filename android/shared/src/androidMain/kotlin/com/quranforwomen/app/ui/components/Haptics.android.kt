package com.quranforwomen.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

@Composable
actual fun rememberHapticEngine(): HapticEngine {
    val view = LocalView.current
    return remember(view) {
        HapticEngine { kind ->
            val constant = when (kind) {
                HapticKind.Tick -> HapticFeedbackConstants.CLOCK_TICK
                HapticKind.Tap -> HapticFeedbackConstants.VIRTUAL_KEY
                HapticKind.Success -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
                HapticKind.Reject -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
                HapticKind.Soft -> if (Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.KEYBOARD_RELEASE else HapticFeedbackConstants.CLOCK_TICK
            }
            view.performHapticFeedback(constant)
        }
    }
}
