package com.example.daylens

import com.example.daylens.cloud.CloudRetryPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudRetryPolicyTest {
    @Test fun stopsAfterFiveTotalAttempts() {
        for (previous in 0 until 4) assertFalse(CloudRetryPolicy.exhausted(previous))
        assertTrue(CloudRetryPolicy.exhausted(4))
    }
}
