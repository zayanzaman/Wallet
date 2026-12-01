package com.zxn.wallet.ai.local

import android.app.ActivityManager
import android.content.Context
import java.io.File

enum class DeviceSupport { SUPPORTED, LOW_MEMORY, UNSUPPORTED_CPU }

object DeviceCheck {
    /** Phones report a bit less than their marketing RAM (4 GB ≈ 3.6–3.8 GB). The 0.5B model needs about 1 GB while answering. */
    private const val MIN_TOTAL_RAM = 3_500L * 1024 * 1024

    /**
     * The model runtime is only packaged for 64-bit CPUs (arm64 in release, plus x86_64 in debug builds).
     * Instead of guessing from the CPU list, check that Android actually installed the runtime for this app.
     */
    private const val RUNTIME_LIB = "libllm_inference_engine_jni.so"

    fun check(context: Context): DeviceSupport {
        val libDir = context.applicationInfo.nativeLibraryDir
        if (libDir == null || !File(libDir, RUNTIME_LIB).isFile) return DeviceSupport.UNSUPPORTED_CPU
        val am = context.getSystemService(ActivityManager::class.java) ?: return DeviceSupport.SUPPORTED
        val info = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        return if (info.totalMem in 1 until MIN_TOTAL_RAM) DeviceSupport.LOW_MEMORY else DeviceSupport.SUPPORTED
    }
}
