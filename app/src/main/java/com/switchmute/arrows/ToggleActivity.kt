package com.switchmute.arrows

import android.app.Activity
import android.os.Bundle

/**
 * アクションキーに割り当てて使用する透明・即時終了のトグルアクティビティ。
 * 起動時に現在のリンガーモードを次段階へ切り替え、履歴を残さず即終了する。
 */
class ToggleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val result = RingerController.ExecuteToggle(this, "TOGGLE")
            RingerController.HandleNoDisplayActivityResult(this, result)
        } finally {
            // Theme.NoDisplay は onCreate 終了前に必ず finish 系メソッドを呼ぶ必要がある
            finishAndRemoveTask()
        }
    }
}
