package com.honggezinezi.hoi4.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound

/** 简单的音效管理。音频设备不可用时静默失败，不影响游戏运行。 */
class SoundManager {
    private val sounds = HashMap<String, Sound>()
    private var enabled = true

    fun load() {
        for (name in listOf("click", "order", "battle", "event", "war")) {
            try {
                sounds[name] = Gdx.audio.newSound(Gdx.files.internal("sounds/$name.wav"))
            } catch (e: Exception) {
                // 忽略单个音效加载失败
            }
        }
    }

    fun play(name: String, volume: Float = 0.55f) {
        if (!enabled) return
        try {
            sounds[name]?.play(volume)
        } catch (e: Exception) {
            // 某些设备上音频可能不可用
        }
    }

    fun dispose() {
        for (s in sounds.values) {
            try {
                s.dispose()
            } catch (e: Exception) {
            }
        }
        sounds.clear()
    }
}
