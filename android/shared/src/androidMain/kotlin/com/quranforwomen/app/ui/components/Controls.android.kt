package com.quranforwomen.app.ui.components

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.quranforwomen.app.platform.File
import com.quranforwomen.app.platform.LocalPlatformContext
import com.quranforwomen.app.platform.PlatformContext

// Permissions

/** True if a runtime permission is granted. */
fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * Asks for city level location, then finds her location. Returns a function to call from a button.
 * If she says no, PrayerStore.locationDenied turns true and screens can offer the phone's settings.
 */
@Composable
actual fun rememberLocationRequest(): () -> Unit {
    val graph = com.quranforwomen.app.LocalGraph.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) graph.prayer.requestLocation() else graph.prayer.markDenied()
    }
    val context = LocalPlatformContext.current
    return {
        if (context.hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) graph.prayer.requestLocation()
        else launcher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

/**
 * Asks to send notifications (Android 13 and later), then calls back with the answer.
 * Earlier Android versions allow notifications by default.
 */
@Composable
actual fun rememberNotificationRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalPlatformContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> onResult(granted) }
    return {
        if (Build.VERSION.SDK_INT >= 33 && !context.hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onResult(com.quranforwomen.app.data.Notifications.allowed(context))
        }
    }
}

/** Opens this app's page in the phone's Settings, for permissions she turned off. */
actual fun PlatformContext.openAppSettings() {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intent) }
}

/** Opens the phone's setting for on-time alarms (Android 12 and later). */
actual fun PlatformContext.openExactAlarmSettings() {
    if (Build.VERSION.SDK_INT < 31) return
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try { startActivity(intent) } catch (e: ActivityNotFoundException) { openAppSettings() }
}

// Sharing

/** Opens the share sheet with plain text. */
actual fun PlatformContext.shareText(text: String, title: String?) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
        title?.let { putExtra(Intent.EXTRA_TITLE, it) }
    }
    runCatching { startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Opens the share sheet with a file from cacheDir/shared (an image or the journal export). */
actual fun PlatformContext.shareFile(file: File, mimeType: String, title: String?) {
    val uri = FileProvider.getUriForFile(this, "$packageName.files", java.io.File(file.path))
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Copies text to the clipboard. Android 13 and later show their own confirmation. */
actual fun PlatformContext.copyText(text: String, label: String) {
    val cm = getSystemService(android.content.ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
}

