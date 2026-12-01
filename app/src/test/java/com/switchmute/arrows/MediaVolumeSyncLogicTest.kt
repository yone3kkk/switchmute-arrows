package com.switchmute.arrows

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * MediaVolumeSyncLogic のメディア音量連動および出力経路保護判定を検証するユニットテスト。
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
        assertEquals(MediaVolumeAction.MuteAndSave(8, MediaOutputRoute.SPEAKER), action)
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
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.SPEAKER,
            savedOutputRoute = MediaOutputRoute.SPEAKER
        )
        assertEquals(MediaVolumeAction.RestoreAndClear(7), action)
    }

    @Test
    fun UnmuteWhenManuallyRaisedDoesNotOverwriteVolume() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.VIBRATE,
            currentMediaVolume = 4,
            savedMediaVolume = 9,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.SPEAKER,
            savedOutputRoute = MediaOutputRoute.SPEAKER
        )
        assertEquals(MediaVolumeAction.ClearSavedOnly, action)
    }

    @Test
    fun UnmuteClampsRestoredVolumeToMax() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 20,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.SPEAKER,
            savedOutputRoute = MediaOutputRoute.SPEAKER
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

    @Test
    fun SilentWithExternalAudioAndSkipEnabledReturnsSkipped() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.SILENT,
            currentMediaVolume = 6,
            savedMediaVolume = AppPreferences.NO_SAVED_MEDIA_VOLUME,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            savedOutputRoute = null,
            skipWhenExternalAudioConnected = true
        )
        assertEquals(MediaVolumeAction.SkippedExternalAudio, action)
    }

    @Test
    fun SilentWithExternalAudioAndSkipDisabledSavesAndMutes() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.SILENT,
            currentMediaVolume = 6,
            savedMediaVolume = AppPreferences.NO_SAVED_MEDIA_VOLUME,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            savedOutputRoute = null,
            skipWhenExternalAudioConnected = false
        )
        assertEquals(MediaVolumeAction.MuteAndSave(6, MediaOutputRoute.EXTERNAL_AUDIO), action)
    }

    @Test
    fun UnmuteOnExternalAudioWhenSavedOnSpeakerSkipsRestore() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 8,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            savedOutputRoute = MediaOutputRoute.SPEAKER,
            skipWhenExternalAudioConnected = false
        )
        assertEquals(MediaVolumeAction.SkipRouteMismatchAndClear, action)
    }

    @Test
    fun UnmuteOnSpeakerWhenSavedOnExternalAudioSkipsRestore() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 8,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.SPEAKER,
            savedOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            skipWhenExternalAudioConnected = false
        )
        assertEquals(MediaVolumeAction.SkipRouteMismatchAndClear, action)
    }

    @Test
    fun UnmuteOnExternalAudioWhenSavedOnExternalAudioRestores() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 5,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            savedOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            skipWhenExternalAudioConnected = false
        )
        assertEquals(MediaVolumeAction.RestoreAndClear(5), action)
    }

    @Test
    fun UnmuteOnExternalAudioWithLegacyNullRouteAndSkipEnabledSkipsRestore() {
        val action = MediaVolumeSyncLogic.ResolveAction(
            targetMode = RingerModeType.NORMAL,
            currentMediaVolume = 0,
            savedMediaVolume = 8,
            maxMediaVolume = 15,
            currentOutputRoute = MediaOutputRoute.EXTERNAL_AUDIO,
            savedOutputRoute = null,
            skipWhenExternalAudioConnected = true
        )
        assertEquals(MediaVolumeAction.SkipRouteMismatchAndClear, action)
    }
}
