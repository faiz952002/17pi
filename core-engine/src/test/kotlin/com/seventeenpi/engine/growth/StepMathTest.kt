package com.seventeenpi.engine.growth

import org.junit.Assert.assertEquals
import org.junit.Test

class StepMathTest {
    @Test fun firstReadingOnlySetsStart() = assertEquals(0L, StepMath.delta(null, 12_345))
    @Test fun addsTheDifference() = assertEquals(250L, StepMath.delta(1_000, 1_250))
    @Test fun restartUsesNewReading() = assertEquals(300L, StepMath.delta(50_000, 300))
    @Test fun impossibleJumpsAreCapped() = assertEquals(StepMath.MAX_STEP_JUMP, StepMath.delta(0, 10_000_000))
    @Test fun negativeIgnored() = assertEquals(0L, StepMath.delta(10, -1))
}
