package com.quranforwomen.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.quranforwomen.app.LocalGraph
import com.quranforwomen.app.platform.File
import com.quranforwomen.app.platform.PlatformContext
import com.quranforwomen.app.platform.onMain
import com.quranforwomen.app.platform.topController
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedAlways
import platform.CoreLocation.kCLAuthorizationStatusAuthorizedWhenInUse
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UIPasteboard
import platform.UIKit.UISelectionFeedbackGenerator
import platform.UIKit.popoverPresentationController
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject

/** Asks for location while the app is in use, then finds her place. */
@Composable
actual fun rememberLocationRequest(): () -> Unit {
    val graph = LocalGraph.current
    val holder = remember {
        object : NSObject(), CLLocationManagerDelegateProtocol {
            val manager = CLLocationManager().also { it.delegate = this }
            var waiting = false

            override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
                if (!waiting) return
                when (manager.authorizationStatus) {
                    kCLAuthorizationStatusAuthorizedWhenInUse, kCLAuthorizationStatusAuthorizedAlways -> {
                        waiting = false
                        graph.prayer.requestLocation()
                    }
                    kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> {
                        waiting = false
                        graph.prayer.markDenied()
                    }
                    else -> Unit
                }
            }
        }
    }
    return {
        when (holder.manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> {
                holder.waiting = true
                holder.manager.requestWhenInUseAuthorization()
            }
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> graph.prayer.markDenied()
            else -> graph.prayer.requestLocation()
        }
    }
}

@Composable
actual fun rememberNotificationRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onResult)
    return {
        // Asks once; after that iOS answers at once with her standing choice.
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
        ) { ok, _ ->
            onMain {
                com.quranforwomen.app.data.IosNotificationState.allowed = ok
                callback.value(ok)
            }
        }
    }
}

actual fun PlatformContext.openAppSettings() {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
    UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any>(), null)
}

/** iPhone delivers notifications on time without a separate setting. */
actual fun PlatformContext.openExactAlarmSettings() = Unit

private fun present(items: List<Any>) {
    val top = topController() ?: return
    val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
    // An iPad shows the sheet as a popover, which needs somewhere to point.
    sheet.popoverPresentationController?.sourceView = top.view
    top.presentViewController(sheet, animated = true, completion = null)
}

actual fun PlatformContext.shareText(text: String, title: String?) = present(listOf(text))

actual fun PlatformContext.shareFile(file: File, mimeType: String, title: String?) =
    present(listOf(NSURL.fileURLWithPath(file.path)))

actual fun PlatformContext.copyText(text: String, label: String) {
    UIPasteboard.generalPasteboard.string = text
}

@Composable
actual fun rememberHapticEngine(): HapticEngine = remember {
    HapticEngine { kind ->
        when (kind) {
            HapticKind.Tick -> UISelectionFeedbackGenerator().selectionChanged()
            HapticKind.Tap -> UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleLight).impactOccurred()
            HapticKind.Soft -> UIImpactFeedbackGenerator(UIImpactFeedbackStyle.UIImpactFeedbackStyleSoft).impactOccurred()
            HapticKind.Success -> UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeSuccess)
            HapticKind.Reject -> UINotificationFeedbackGenerator().notificationOccurred(UINotificationFeedbackType.UINotificationFeedbackTypeError)
        }
    }
}
