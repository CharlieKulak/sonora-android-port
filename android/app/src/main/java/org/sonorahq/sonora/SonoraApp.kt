package org.sonorahq.sonora

import android.app.Application
import android.util.Log
import org.sonorahq.sonora.model.NativeHost
import org.sonorahq.sonora.model.SonoraController

class SonoraApp : Application() {
    lateinit var controller: SonoraController
        private set

    override fun onCreate() {
        super.onCreate()
        try {
            NativeHost.attach(
                context = applicationContext,
                files = filesDir.absolutePath,
                caches = cacheDir.absolutePath,
            )
        } catch (t: Throwable) {
            Log.e("SonoraApp", "Failed to attach native core", t)
        }
        controller = SonoraController(applicationContext)
    }
}
