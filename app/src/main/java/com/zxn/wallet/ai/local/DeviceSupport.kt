package com.zxn.wallet.ai.local

import android.app.ActivityManager
import android.content.Context
import android.os.Build

enum class DeviceSupport { SUPPORTED, LOW_MEMORY, UNSUPPORTED_CPU }

object DeviceCheck {
    /** Phones report a bit less than their marketing RAM (6 GB ≈ 5.5–5.8 GB). */
    private const val MIN_TOTAL_RAM = 5_500L * 1024 * 1024

    /** The model runtime is packaged for 64-bit ARM phones; debug builds also carry x86_64 for emulators. */
    private val SUPPORTED_ABIS = if (com.zxn.wallet.BuildConfig.DEBUG) setOf("arm64-v8a", "x86_64") else setOf("arm64-v8a")

    fun check(context: Context): DeviceSupport {
        if (Build.SUPPORTED_64_BIT_ABIS.none { it in SUPPORTED_ABIS }) return DeviceSupport.UNSUPPORTED_CPU
        val am = context.getSystemService(ActivityManager::class.java) ?: return DeviceSupport.SUPPORTED
        val info = ActivityManager.MemoryInfo().also(am::getMemoryInfo)
        return if (info.totalMem in 1 until MIN_TOTAL_RAM) DeviceSupport.LOW_MEMORY else DeviceSupport.SUPPORTED
    }
}
