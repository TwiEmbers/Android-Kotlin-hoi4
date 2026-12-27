package com.honggezinezi.hoi4

import com.badlogic.gdx.Game
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.honggezinezi.hoi4.ui.Fonts
import com.honggezinezi.hoi4.ui.SoundManager
import com.honggezinezi.hoi4.ui.UiKit
import com.honggezinezi.hoi4.screens.MainMenuScreen

class Hoi4Game : Game() {
    lateinit var fonts: Fonts
    lateinit var ui: UiKit
    lateinit var sounds: SoundManager
    lateinit var batch: SpriteBatch

    override fun create() {
        batch = SpriteBatch()
        fonts = Fonts()
        ui = UiKit(fonts)
        sounds = SoundManager()
        sounds.load()
        setScreen(MainMenuScreen(this))
    }

    override fun dispose() {
        screen?.dispose()
        sounds.dispose()
        ui.dispose()
        fonts.dispose()
        batch.dispose()
        super.dispose()
    }
}
