package com.switchmute.arrows

/**
 * トグル時の次モード決定ロジック（JVM単体テスト可能な純粋関数）。
 */
object ModeCycleLogic {
    /**
     * 現在のモードと巡回パターンから、次に切り替えるモードを決定する。
     * 現在のモードがパターンに含まれない場合は、パターンの先頭モードを返す。
     */
    fun ResolveNextMode(currentMode: RingerModeType, pattern: CyclePattern): RingerModeType {
        val currentIndex = pattern.sequence.indexOf(currentMode)
        if (currentIndex < 0) {
            return pattern.sequence.first()
        }
        val nextIndex = (currentIndex + 1) % pattern.sequence.size
        return pattern.sequence[nextIndex]
    }
}
