package com.seventeenpi.engine

/** 6. Focus rooms: every phone shows the same timer by using the server's clock, not its own. */
object FocusRoomClock {
    val LENGTHS = listOf(25, 45, 60, 90)

    /** Server time minus phone time, measured when the room was last read. */
    fun offset(serverNow: Long, phoneNow: Long): Long = serverNow - phoneNow

    /** Milliseconds left in the run; 0 when it has ended, null when it has not started. */
    fun leftMs(startedAt: Long?, minutes: Int, phoneNow: Long, offset: Long): Long? {
        startedAt ?: return null
        return (startedAt + minutes * 60_000L - (phoneNow + offset)).coerceIn(0, minutes * 60_000L)
    }

    fun mmss(ms: Long): String { val s = ms / 1000; return "%02d:%02d".format(s / 60, s % 60) }

    /** "2 h 5 min" / "45 min" for the leaderboard. */
    fun hours(minutes: Int): String = if (minutes < 60) "$minutes min" else "${minutes / 60} h" + if (minutes % 60 != 0) " ${minutes % 60} min" else ""

    fun cleanCode(text: String): String = text.uppercase().filter { it in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" }.take(6)
}
