package com.intcount.missedme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdPolicyTest {
    @Test
    fun adsWaitForLevelThreeAndForTheGap() {
        val policy = AdPolicy()
        assertFalse(policy.mayShowInterstitial(2, 0))
        assertTrue(policy.mayShowInterstitial(3, 0))
        policy.onAdClosed(1_000)
        assertFalse(policy.mayShowInterstitial(9, 1_000 + AdPolicy.MIN_GAP_MS - 1))
        assertTrue(policy.mayShowInterstitial(9, 1_000 + AdPolicy.MIN_GAP_MS))
    }
}
