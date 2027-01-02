package com.seventeenpi.engine

/** Words for a finished call in the chat. The server stores "voice|video:result:seconds". */
object CallText {
    data class Line(val video: Boolean, val missed: Boolean, val label: String, val time: String)

    fun parse(body: String, mine: Boolean): Line? {
        val p = body.split(':')
        if (p.size != 3 || p[0] !in setOf("voice", "video")) return null
        val video = p[0] == "video"
        val kind = if (video) "Video call" else "Voice call"
        val seconds = p[2].toIntOrNull() ?: 0
        return when (p[1]) {
            "ended" -> Line(video, false, kind, clock(seconds))
            "declined" -> Line(video, false, if (video) "Video call declined" else "Voice call declined", "")
            "busy" -> Line(video, false, if (video) "Video call: busy" else "Voice call: busy", "")
            else -> if (mine) Line(video, false, if (video) "Video call: no answer" else "Voice call: no answer", "")
                    else Line(video, true, if (video) "Missed video call" else "Missed voice call", "")
        }
    }

    /** 65 → "1:05", 3725 → "1:02:05". */
    fun clock(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return if (s < 3600) "%d:%02d".format(s / 60, s % 60) else "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    }
}

/**
 * How often the app asks the server about calls and messages. Quick while it is open; slow in the background while
 * the screen is on; not at all with the screen off. Far apart after errors (for example before the server is set up).
 */
object ContactPolling {
    fun delayMs(open: Boolean, screenOn: Boolean, pushWorks: Boolean, failures: Int): Long = when {
        failures >= 3 -> 300_000
        failures > 0 -> 30_000
        open -> 4_000
        !screenOn || pushWorks -> 60_000
        else -> 20_000
    }
    fun shouldAsk(open: Boolean, screenOn: Boolean, pushWorks: Boolean): Boolean = open || (screenOn && !pushWorks)
}
