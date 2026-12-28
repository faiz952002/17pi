package com.seventeenpi.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrisisCheckTest {
    @Test fun englishHindiAndHinglishAreCaught() {
        assertTrue(CrisisCheck.needsHelp("I want to   die"))
        assertTrue(CrisisCheck.needsHelp("Main mar jana chahta hoon"))
        assertTrue(CrisisCheck.needsHelp("मैं आत्महत्या के बारे में सोचता हूँ"))
    }

    @Test fun ordinaryUrgeTalkIsNot() {
        assertFalse(CrisisCheck.needsHelp("I relapsed again today and feel bad"))
        assertFalse(CrisisCheck.needsHelp("Mujhe bahut urge aa raha hai"))
    }
}
