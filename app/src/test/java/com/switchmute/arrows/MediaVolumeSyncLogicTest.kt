package com.switchmute.arrows

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * MediaVolumeSyncLogic のメディア音量連動判定を検証するユニットテスト。
 */
class MediaVolumeSyncLogicTest {
    @Test
    fun SilentWithPositiveVolumeSavesAndMutes() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.SILENT,
            currentMediaVolume = 8,
            savedMediaVolume = AppPreferences.NO_SAVED_MEDIA_VOLUME,
            maxMediaVolume = 15
        )
        assertEquals(MediaVolumeAction.MuteAndSave(8), action)
    }

    @Test
    fun SilentWhenAlreadyZeroDoesNothing() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.SILENT,
            currentMediaVolume = 0,
            savedMediaVolume = 6,
            maxMediaVolume = 15
        )
        assertEquals(MediaVolumeAction.NoOp, action)
    }

    @Test
    fun UnmuteWhenZeroWithSavedVolumeRestoresAndClears() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 7,
            maxMediaVolume = 15
        )
        assertEquals(MediaVolumeAction.RestoreAndClear(7), action)
    }

    @Test
    fun UnmuteWhenManuallyRaisedDoesNotOverwriteVolume() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.VIBRATE,
            currentMediaVolume = 4,
            savedMediaVolume = 9,
            maxMediaVolume = 15
        )
        assertEquals(MediaVolumeAction.ClearSavedOnly, action)
    }

    @Test
    fun UnmuteClampsRestoredVolumeToMax() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 20,
            maxMediaVolume = 15
        )
        assertEquals(MediaVolumeAction.RestoreAndClear(15), action)
    }

    @Test
    fun UnmuteWithoutSavedVolumeDoesNothing() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = AppPreferences.NO_SAVED_MEDIA_VOLUME,
            maxMediaVolume = 15
        )
        assertEquals(MediaVolumeAction.NoOp, action)
    }
}
