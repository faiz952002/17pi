package com.seventeenpi.engine.growth

/**
 * The phone's step counter counts from the last restart. 17π keeps the last reading and adds the difference;
 * after a restart (reading went down) the new reading itself is the steps since the restart.
 */
object StepMath {
    const val MAX_STEP_JUMP = 60_000L

    /** Steps to add for this reading; 0 for the very first reading (it only sets the start). */
    fun delta(lastReading: Long?, reading: Long): Long {
        if (reading < 0) return 0
        val d = when {
            lastReading == null -> 0
            reading >= lastReading -> reading - lastReading
            else -> reading // phone restarted
        }
        return d.coerceIn(0, MAX_STEP_JUMP)
    }
}
