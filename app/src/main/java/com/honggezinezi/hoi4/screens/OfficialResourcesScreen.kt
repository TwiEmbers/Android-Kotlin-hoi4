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
import java.io.InputStreamReader
import java.util.zip.ZipInputStream

/** 官方资源测试包的自检入口：确认资源已内置，并列出当前引擎移植进度。 */
class OfficialResourcesScreen(private val game: Hoi4Game) : ScreenAdapter() {
    private val stage = Stage(ExtendViewport(1280f, 720f))
    private val ui = game.ui
    private val fonts = game.fonts
    private val root = Group()
    private val title = Label("官方资源与移植自检", ui.labelStyle(fonts.ui, ui.accent))
    private val body = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
        setWrap(true)
        setAlignment(Align.topLeft)
    }
    private val back = TextButton("返回", ui.tinyButton)
    private val openMap = TextButton("打开官方地图", ui.tinyButton)

    init {
        stage.addActor(Image(ui.drawable(Color(0.02f, 0.025f, 0.035f, 1f))).apply {
            setBounds(0f, 0f, 1280f, 720f)
        })
        root.setSize(1280f, 720f)
        stage.addActor(root)
        root.addActor(Image(ui.topBarNine).apply {
            touchable = com.badlogic.gdx.scenes.scene2d.Touchable.enabled
        })
        root.addActor(title)
        root.addActor(body)
        back.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                Gdx.app.postRunnable {
                    game.setScreen(MainMenuScreen(game))
                    dispose()
                }
            }
        })
        root.addActor(back)
        openMap.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                Gdx.app.postRunnable {
                    game.setScreen(OfficialMapScreen(game))
                    dispose()
                }
            }
        })
        root.addActor(openMap)
        body.setText(readStatus())
    }

    private fun readStatus(): String {
        val manifest = readZipEntry("hoi4_root.zip", "manifest.txt")
        val sb = StringBuilder()
        if (manifest != null) {
            sb.append("官方资源已内置到测试 APK：\n")
            sb.append(manifest.trim()).append("\n\n")
        } else {
            sb.append("未找到已内置的官方资源包。\n\n")
        }
        sb.append("当前引擎移植进度：\n")
        sb.append("✓ 官方地图查看器（省份查询、鼠标/触屏操作）\n")
        sb.append("✓ 原版文本资料库（事件 / 国策 / 决议）\n")
        sb.append("✓ Clausewitz 脚本语法解析器\n")
        sb.append("○ 触发器 / 效果解释器：尚未完成\n")
        sb.append("○ 官方事件 / 国策 / 决议执行：尚未完成\n")
        sb.append("○ 官方世界主战役：尚未完成\n\n")
        sb.append("官方原版数据当前只用于查看与解析测试；主战役仍是 Android 友好 Mod。")
        return sb.toString()
    }

    private fun readZipEntry(zipPath: String, target: String): String? {
        return try {
            Gdx.files.internal(zipPath).read().use { input ->
                ZipInputStream(input).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.name == target) {
                            return InputStreamReader(zip, Charsets.UTF_8).readText()
                        }
                    }
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun layoutHud() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        root.setSize(W, H)
        (stage.actors.firstOrNull() as? Image)?.setBounds(0f, 0f, W, H)
        (root.children.firstOrNull() as? Image)?.setBounds(0f, H - 56f, W, 56f)
        title.setBounds(24f, H - 46f, 400f, 34f)
        back.setBounds(W - 96f, H - 46f, 72f, 34f)
        body.setBounds(32f, 110f, W - 64f, H - 190f)
        openMap.setBounds(32f, 34f, 180f, 40f)
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
        layoutHud()
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.02f, 0.025f, 0.035f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(delta)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
        layoutHud()
    }

    override fun dispose() {
        stage.dispose()
    }
}
