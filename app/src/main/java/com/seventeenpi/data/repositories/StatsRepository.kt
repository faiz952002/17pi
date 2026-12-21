package com.seventeenpi.data.repositories

import com.seventeenpi.data.db.AppDatabase
import com.seventeenpi.data.db.EventSource
import com.seventeenpi.data.db.ProtectionEventEntity
import com.seventeenpi.engine.ProtectionLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

data class ProtectionTotals(
    val blocked: Int = 0,
    val blurred: Int = 0,
    val websitesBlocked: Int = 0,
    val mediaBlocked: Int = 0,
    val mediaBlurred: Int = 0,
    val screenBlocked: Int = 0,
    val screenBlurred: Int = 0,
)

/** Real, locally recorded counters. Nothing here is estimated or simulated. */
class StatsRepository(private val db: AppDatabase) {

    val totals: Flow<ProtectionTotals> = db.events().countsBySource().map { rows ->
        fun n(src: EventSource, lvl: ProtectionLevel) =
            rows.firstOrNull { it.source == src.name && it.level == lvl.name }?.total ?: 0
        ProtectionTotals(
            blocked = rows.filter { it.level == ProtectionLevel.BLOCK.name }.sumOf { it.total },
            blurred = rows.filter { it.level == ProtectionLevel.BLUR.name }.sumOf { it.total },
            websitesBlocked = n(EventSource.WEBSITE, ProtectionLevel.BLOCK),
            mediaBlocked = n(EventSource.MEDIA, ProtectionLevel.BLOCK),
            mediaBlurred = n(EventSource.MEDIA, ProtectionLevel.BLUR),
            screenBlocked = n(EventSource.SCREEN, ProtectionLevel.BLOCK),
            screenBlurred = n(EventSource.SCREEN, ProtectionLevel.BLUR),
        )
    }

    /** Count of [level] events in [from, to) (milliseconds). */
    fun countBetween(level: ProtectionLevel, from: Long, to: Long): Flow<Int> = db.events().countLevelBetween(level.name, from, to)

    /** Call again after midnight to get a fresh "today" window. */
    fun todayCount(): Flow<Int> = db.events().countSince(startOfToday())

    suspend fun record(source: EventSource, level: ProtectionLevel) {
        if (level == ProtectionLevel.ALLOW) return
        db.events().insert(ProtectionEventEntity(timestamp = System.currentTimeMillis(), source = source.name, level = level.name))
    }

    suspend fun clear() = db.events().clear()

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
