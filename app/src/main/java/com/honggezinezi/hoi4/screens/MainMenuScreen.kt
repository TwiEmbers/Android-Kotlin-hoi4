package com.honggezinezi.hoi4.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.honggezinezi.hoi4.Hoi4Game

class MainMenuScreen(private val game: Hoi4Game) : ScreenAdapter() {
    // ExtendViewport 铺满全面屏；内容放在 1280x720 的逻辑画布里并居中。
    private val stage = Stage(ExtendViewport(1280f, 720f))
    private val root = Group()
    private val ui = game.ui
    private val fonts = game.fonts
    private val background = Image(ui.menuBackground)
    private val lowBand = Image(ui.drawable(Color(0.04f, 0.07f, 0.10f, 0.72f)))

    init {
        background.setBounds(0f, 0f, 1280f, 720f)
        lowBand.setBounds(0f, 0f, 1280f, 240f)
        stage.addActor(background)
        stage.addActor(lowBand)
        root.setSize(1280f, 720f)
        stage.addActor(root)

        addImage(420f, 512f, 440f, 3f, ui.accent)

        val plaque = Image(ui.titlePlaque)
        plaque.setBounds(210f, 538f, 860f, 118f)
        root.addActor(plaque)
        val crest = Image(ui.crest)
        crest.setBounds(608f, 656f, 64f, 64f)
        root.addActor(crest)

        addLabel("钢铁雄心4", ui.labelStyle(fonts.huge, ui.text), 240f, 545f, 800f, 90f, Align.center)
        addLabel("MOBILE STRATEGY  ·  1936", ui.labelStyle(fonts.small, ui.accent), 240f, 510f, 800f, 30f, Align.center)
        addLabel(
            "指挥一个国家，经营工厂、训练军队、选择你的战争。\n从1936年开始，改写欧洲的历史。",
            ui.labelStyle(fonts.ui, ui.text), 200f, 360f, 880f, 110f, Align.center
        )
        addLabel(
            "操作：单指拖动地图，双指缩放；点选自己的省份，再点目标省份即可移动或进攻。",
            ui.labelStyle(fonts.small, ui.muted), 140f, 300f, 1000f, 40f, Align.center
        )

        val cont = TextButton("继续战役", ui.normalButton)
        cont.setBounds(460f, 240f, 360f, 54f)
        cont.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                Gdx.app.postRunnable {
                    game.setScreen(GameScreen(game, autoLoad = true))
                    dispose()
                }
            }
        })
        root.addActor(cont)

        val start = TextButton("新的战役", ui.normalButton)
        start.setBounds(460f, 180f, 360f, 54f)
        start.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                Gdx.app.postRunnable {
                    game.setScreen(GameScreen(game))
                    dispose()
                }
            }
        })
        root.addActor(start)

        if (Gdx.files.internal("hoi4_map/world.png").exists()) {
            val map = TextButton("原版地图", ui.normalButton)
            map.setBounds(460f, 120f, 360f, 54f)
            map.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    Gdx.app.postRunnable {
                        game.setScreen(OfficialMapScreen(game))
                        dispose()
                    }
                }
            })
            root.addActor(map)
        }

        val quit = TextButton("退出游戏", ui.normalButton)
        quit.setBounds(460f, 60f, 360f, 44f)
        quit.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                Gdx.app.exit()
            }
        })
        root.addActor(quit)

        addLabel(
            "精简版 · 存档 / 地图 / 时间 / 经济 / 建军 / 战斗",
            ui.labelStyle(fonts.tiny, ui.muted), 340f, 18f, 600f, 30f, Align.center
        )
        layout()
    }

    private fun addImage(x: Float, y: Float, w: Float, h: Float, color: Color) {
        val image = Image(ui.drawable(color))
        image.setBounds(x, y, w, h)
        root.addActor(image)
    }

    private fun addLabel(
        text: String,
        style: Label.LabelStyle,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        align: Int
    ) {
        val label = Label(text, style)
        label.setAlignment(align)
        label.setBounds(x, y, w, h)
        root.addActor(label)
    }

    private fun layout() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        background.setBounds(0f, 0f, W, H)
        lowBand.setBounds(0f, 0f, W, 240f)
        root.setPosition((W - 1280f) / 2f, (H - 720f) / 2f)
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.03f, 0.05f, 0.07f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(delta)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
        layout()
    }

    override fun dispose() {
        stage.dispose()
    }
}
