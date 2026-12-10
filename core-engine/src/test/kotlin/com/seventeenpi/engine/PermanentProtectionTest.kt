package com.seventeenpi.engine

import com.seventeenpi.engine.ProtectionLevel.ALLOW
import com.seventeenpi.engine.ProtectionLevel.BLOCK
import com.seventeenpi.engine.ProtectionLevel.BLUR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermanentProtectionTest {

    @Test fun blurIsNeverRelaxedByRescan() {
        assertEquals(BLUR, PermanentProtection.merge(BLUR, ALLOW))
    }

    @Test fun blockIsNeverRelaxedByRescan() {
        assertEquals(BLOCK, PermanentProtection.merge(BLOCK, ALLOW))
        assertEquals(BLOCK, PermanentProtection.merge(BLOCK, BLUR))
    }

    @Test fun rescanCanEscalate() {
        assertEquals(BLOCK, PermanentProtection.merge(BLUR, BLOCK))
        assertEquals(BLUR, PermanentProtection.merge(ALLOW, BLUR))
    }

    @Test fun newItemTakesFreshLevel() {
        assertEquals(ALLOW, PermanentProtection.merge(null, ALLOW))
    }

    @Test fun storedValuesRestoreAfterRestart() {
        // Simulates reading the persisted string back after an app restart.
        ProtectionLevel.entries.forEach { assertEquals(it, PermanentProtection.parseStored(it.name)) }
    }

    @Test fun unreadableStoredValueFailsClosed() {
        assertEquals(BLOCK, PermanentProtection.parseStored("garbage"))
        assertEquals(BLOCK, PermanentProtection.parseStored(""))
        assertNull(PermanentProtection.parseStored(null))
    }

    @Test fun eventsAreCountedOncePerItemAndLevel() {
        assertTrue(PermanentProtection.shouldRecordEvent(null, BLUR))
        assertFalse(PermanentProtection.shouldRecordEvent(BLUR, BLUR))      // re-scan: no double count
        assertTrue(PermanentProtection.shouldRecordEvent(BLUR, BLOCK))      // escalation counts
        assertFalse(PermanentProtection.shouldRecordEvent(null, ALLOW))     // normal content never counted
    }

    @Test fun displayRules() {
        assertTrue(PermanentProtection.mayShowOriginal(ALLOW))
        assertFalse(PermanentProtection.mayShowOriginal(BLUR))
        assertFalse(PermanentProtection.mayShowOriginal(BLOCK))
        assertTrue(PermanentProtection.mayShowPreview(BLUR))
        assertFalse(PermanentProtection.mayShowPreview(BLOCK))
    }
}
