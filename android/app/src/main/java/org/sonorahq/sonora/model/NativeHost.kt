package org.sonorahq.sonora.model

import android.content.Context

/**
 * Exact JNI bridge class required by `sonora-core/crates/mobile/src/android.rs`:
 * `Java_org_sonorahq_sonora_model_NativeHost_attach`.
 *
 * Must be invoked once before `Sonora.start(...)` so `ndk-context`, TLS trust roots,
 * and `XDG_DATA_HOME` / `XDG_CACHE_HOME` are initialized for Oboe/AAudio and Rust crates.
 */
object NativeHost {
    init {
        System.loadLibrary("sonora_core")
    }

    @JvmStatic
    external fun attach(context: Context, files: String, caches: String)
}
