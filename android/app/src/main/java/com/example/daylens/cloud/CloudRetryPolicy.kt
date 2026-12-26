package com.example.daylens.cloud

internal object CloudRetryPolicy {
    const val MAX_ATTEMPTS = 5
    const val BACKOFF_MINUTES = 1L

    fun exhausted(previousAttempts: Int) = previousAttempts >= MAX_ATTEMPTS - 1
}
