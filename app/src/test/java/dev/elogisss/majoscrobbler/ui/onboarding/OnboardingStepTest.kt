package dev.elogisss.majoscrobbler.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingStepTest {
    @Test
    fun guidedFlowAdvancesThroughPermissionsAndServer() {
        assertEquals(OnboardingStep.PERMISSIONS, nextOnboardingStep(OnboardingStep.WELCOME))
        assertEquals(OnboardingStep.SERVER, nextOnboardingStep(OnboardingStep.PERMISSIONS))
        assertNull(nextOnboardingStep(OnboardingStep.SERVER))
    }

    @Test
    fun guidedFlowGoesBackWithoutLeavingWelcome() {
        assertNull(previousOnboardingStep(OnboardingStep.WELCOME))
        assertEquals(OnboardingStep.WELCOME, previousOnboardingStep(OnboardingStep.PERMISSIONS))
        assertEquals(OnboardingStep.PERMISSIONS, previousOnboardingStep(OnboardingStep.SERVER))
    }
}
