package com.phoneuse.coding

import org.junit.Assert.assertEquals
import org.junit.Test

class MobileVoiceControlsTest {
    @Test fun stopRequiresDedicatedModeAndAnExactCommand() {
        for (phrase in listOf("STOP", " stop AgentSetu! ", "रुको।", "रुक जाओ", "स्टॉप")) {
            assertEquals(MobileVoiceResult.Stop, interpretMobileVoice(VoiceInputMode.STOP, phrase, 500))
        }
        for (phrase in listOf("don't stop", "stop checking this", "start", "मत रुको", "stopping", "", null)) {
            assertEquals(MobileVoiceResult.Unrecognized, interpretMobileVoice(VoiceInputMode.STOP, phrase, 500))
        }
        assertEquals(MobileVoiceResult.Unrecognized, interpretMobileVoice(null, "stop", 500))
    }

    @Test fun dictationOnlyReturnsBoundedGoalText() {
        assertEquals(MobileVoiceResult.Goal("stop"), interpretMobileVoice(VoiceInputMode.DICTATION, "stop", 500))
        assertEquals(MobileVoiceResult.Goal("write"), interpretMobileVoice(VoiceInputMode.DICTATION, " write tests ", 5))
        assertEquals(MobileVoiceResult.Unrecognized, interpretMobileVoice(VoiceInputMode.DICTATION, " ", 500))
    }
}
