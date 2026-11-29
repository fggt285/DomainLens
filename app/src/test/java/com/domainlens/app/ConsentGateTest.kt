package com.domainlens.app

import com.domainlens.app.data.legal.ConsentGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConsentGateTest {

    @Test
    fun firstRunNeedsConsent() {
        assertTrue(ConsentGate.needsConsent(0))
    }

    @Test
    fun acceptedCurrentVersionDoesNotNeedConsent() {
        assertFalse(ConsentGate.needsConsent(ConsentGate.CURRENT_VERSION))
    }

    @Test
    fun olderAcceptedVersionNeedsConsentAgain() {
        assertTrue(ConsentGate.needsConsent(ConsentGate.CURRENT_VERSION - 1))
    }

    @Test
    fun cannotAcceptBeforeReachingBottom() {
        assertFalse(ConsentGate.canAccept(scrolledToEnd = false, maxScroll = 1200))
    }

    @Test
    fun canAcceptAtBottomOrWhenNothingToScroll() {
        assertTrue(ConsentGate.canAccept(scrolledToEnd = true, maxScroll = 1200))
        assertTrue(ConsentGate.canAccept(scrolledToEnd = false, maxScroll = 0))
    }
}
