package com.switchmute.arrows

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ModeCycleLogic のモード巡回遷移を検証するユニットテスト。
 */
class ModeCycleLogicTest {
    @Test
    fun ThreeStateCyclesCorrectly() {
        val pattern = CyclePattern.THREE_STATE
        assertEquals(RingerModeType.VIBRATE, ModeCycleLogic.ResolveNextMode(RingerModeType.NORMAL, pattern))
        assertEquals(RingerModeType.SILENT, ModeCycleLogic.ResolveNextMode(RingerModeType.VIBRATE, pattern))
        assertEquals(RingerModeType.NORMAL, ModeCycleLogic.ResolveNextMode(RingerModeType.SILENT, pattern))
    }

    @Test
    fun ThreeStateReverseCyclesCorrectly() {
        val pattern = CyclePattern.THREE_STATE_REVERSE
        assertEquals(RingerModeType.SILENT, ModeCycleLogic.ResolveNextMode(RingerModeType.NORMAL, pattern))
        assertEquals(RingerModeType.VIBRATE, ModeCycleLogic.ResolveNextMode(RingerModeType.SILENT, pattern))
        assertEquals(RingerModeType.NORMAL, ModeCycleLogic.ResolveNextMode(RingerModeType.VIBRATE, pattern))
    }

    @Test
    fun NormalVibrateCyclesCorrectly() {
        val pattern = CyclePattern.NORMAL_VIBRATE
        assertEquals(RingerModeType.VIBRATE, ModeCycleLogic.ResolveNextMode(RingerModeType.NORMAL, pattern))
        assertEquals(RingerModeType.NORMAL, ModeCycleLogic.ResolveNextMode(RingerModeType.VIBRATE, pattern))
    }

    @Test
    fun VibrateSilentCyclesCorrectly() {
        val pattern = CyclePattern.VIBRATE_SILENT
        assertEquals(RingerModeType.SILENT, ModeCycleLogic.ResolveNextMode(RingerModeType.VIBRATE, pattern))
        assertEquals(RingerModeType.VIBRATE, ModeCycleLogic.ResolveNextMode(RingerModeType.SILENT, pattern))
    }

    @Test
    fun NormalSilentCyclesCorrectly() {
        val pattern = CyclePattern.NORMAL_SILENT
        assertEquals(RingerModeType.SILENT, ModeCycleLogic.ResolveNextMode(RingerModeType.NORMAL, pattern))
        assertEquals(RingerModeType.NORMAL, ModeCycleLogic.ResolveNextMode(RingerModeType.SILENT, pattern))
    }

    @Test
    fun OutOfSequenceModeFallsBackToFirstElement() {
        assertEquals(
            RingerModeType.NORMAL,
            ModeCycleLogic.ResolveNextMode(RingerModeType.SILENT, CyclePattern.NORMAL_VIBRATE)
        )
        assertEquals(
            RingerModeType.VIBRATE,
            ModeCycleLogic.ResolveNextMode(RingerModeType.NORMAL, CyclePattern.VIBRATE_SILENT)
        )
        assertEquals(
            RingerModeType.NORMAL,
            ModeCycleLogic.ResolveNextMode(RingerModeType.VIBRATE, CyclePattern.NORMAL_SILENT)
        )
    }
}
