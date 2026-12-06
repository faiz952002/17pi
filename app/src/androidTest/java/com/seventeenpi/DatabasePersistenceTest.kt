package com.seventeenpi

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.seventeenpi.data.db.AppDatabase
import com.seventeenpi.data.db.EventSource
import com.seventeenpi.data.db.MediaItemEntity
import com.seventeenpi.data.repositories.StatsRepository
import com.seventeenpi.engine.ProtectionLevel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabasePersistenceTest {
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    }

    @After fun tearDown() = db.close()

    @Test fun statsCountRealEventsOnly() = runBlocking {
        val stats = StatsRepository(db)
        stats.record(EventSource.WEBSITE, ProtectionLevel.BLOCK)
        stats.record(EventSource.MEDIA, ProtectionLevel.BLUR)
        stats.record(EventSource.MEDIA, ProtectionLevel.ALLOW) // ignored: ALLOW is never counted
        val t = stats.totals.first()
        assertEquals(1, t.blocked)
        assertEquals(1, t.blurred)
        assertEquals(1, t.websitesBlocked)
        assertEquals(1, t.mediaBlurred)
    }

    @Test fun retentionDeletesOldEvents() = runBlocking {
        val stats = StatsRepository(db)
        stats.record(EventSource.SCREEN, ProtectionLevel.BLOCK)
        db.events().deleteOlderThan(System.currentTimeMillis() + 1)
        assertEquals(0, stats.totals.first().blocked)
    }

    @Test fun mediaRecordPersistsByHash() = runBlocking {
        db.media().upsert(MediaItemEntity(uriHash = "h1", encryptedUri = "x", isVideo = false, level = "BLUR", analyzedAt = 1, framesAnalysed = 1))
        val e = db.media().byHash("h1")
        assertNotNull(e)
        assertEquals("BLUR", e!!.level)
    }
}
