package com.zxn.wallet.ai.guard

/** Max [limit] accepted requests per rolling [windowMs], so the assistant (and the on-device model quota) can't be hammered. */
class RateLimiter(private val limit: Int = 15, private val windowMs: Long = 60_000, private val clock: () -> Long = System::currentTimeMillis) {
    private val stamps = ArrayDeque<Long>()

    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        while (stamps.isNotEmpty() && now - stamps.first() > windowMs) stamps.removeFirst()
        if (stamps.size >= limit) return false
        stamps.addLast(now)
        return true
    }
}
