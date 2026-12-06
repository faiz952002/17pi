package com.seventeenpi

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.core.security.LocalCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalCryptoTest {
    @Test fun roundTripAndCiphertextDiffers() {
        val c = LocalCrypto()
        val plain = "content://media/picker/0/com.android.providers.media.photopicker/media/42"
        val enc = c.encrypt(plain)
        assertNotEquals(plain, enc)
        assertNotEquals(enc, c.encrypt(plain)) // fresh IV every time
        assertEquals(plain, c.decrypt(enc))
    }

    @Test fun tamperedDataIsRejected() {
        val c = LocalCrypto()
        val enc = c.encrypt("secret")
        val tampered = enc.dropLast(4) + "AAAA"
        assertNull(c.decrypt(tampered))
    }

    @Test fun hashIsStableAndOneWay() {
        assertEquals(LocalCrypto.hash("a"), LocalCrypto.hash("a"))
        assertNotEquals(LocalCrypto.hash("a"), LocalCrypto.hash("b"))
        assertEquals(64, LocalCrypto.hash("a").length)
    }
}
