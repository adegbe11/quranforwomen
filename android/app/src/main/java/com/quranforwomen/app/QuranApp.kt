package com.quranforwomen.app

import android.app.Application
import com.quranforwomen.app.data.Notifications
import com.quranforwomen.app.platform.AppVersion

class QuranApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppVersion.name = BuildConfig.VERSION_NAME
        Notifications.createChannels(this)
        // Before the first unlock after a restart only the small prayer copy can be read;
        // the rest of the app waits until she unlocks.
        if (getSystemService(android.os.UserManager::class.java)?.isUserUnlocked == false) return
        val graph = AppGraph.get(this)
        // Read the bundled Quran and duas while the splash plays, off the main thread.
        Thread({
            graph.quran
            graph.content
            graph.contentReady.complete(Unit)
        }, "content-preload").apply { priority = Thread.MAX_PRIORITY }.start()
    }
}
