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
import com.honggezinezi.hoi4.game.Clausewitz
import com.honggezinezi.hoi4.game.EffectExecutor
import com.honggezinezi.hoi4.game.OfficialWorld
import com.honggezinezi.hoi4.game.ScriptLibrary
import com.honggezinezi.hoi4.game.ScriptScope
import com.honggezinezi.hoi4.game.ScriptWorld
import com.honggezinezi.hoi4.game.TriggerEvaluator
import java.io.InputStreamReader
import java.util.Random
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
        sb.append(officialWorldStatus()).append("\n\n")
        sb.append("✓ 官方地图查看器（省份查询、鼠标/触屏操作）\n")
        sb.append("✓ 原版文本资料库（事件 / 国策 / 决议）\n")
        sb.append("✓ Clausewitz 脚本语法解析器\n")
        sb.append("✓ 触发器 / 效果解释器：基础子集已实现，运行时自检")
        sb.append(if (runtimeSelfTest()) "通过\n" else "失败\n")
        sb.append("○ 官方事件 / 国策 / 决议执行：尚未完成\n")
        sb.append("△ 官方世界主战役：第一版可玩（州级征兵 / 移动 / 进攻 / AI）\n\n")
        sb.append("官方原版数据当前只用于查看与解析测试；主战役仍是 Android 友好 Mod。")
        return sb.toString()
    }

    private fun officialWorldStatus(): String {
        return try {
            val world = OfficialWorld.load()
            val scriptWorld = world.toScriptWorld()
            val triggers = TriggerEvaluator(ScriptLibrary())
            val ownsBerlin = triggers.evaluate(
                Clausewitz.parse("GER = { owns_state = 64 }"),
                ScriptScope(
                    scriptWorld, scriptWorld.country("GER"), null,
                    scriptWorld.country("GER"), null
                )
            )
            "官方世界数据：${world.countries.size} 个国家标签 / ${world.owners.size} 个有领土国家 / " +
                "${world.states.size} 个州 / ${world.provinces.size} 个省份 / " +
                "${world.adjacency.values.sumOf { it.size } / 2} 条州邻接\n" +
                "官方国家-州-解释器联动自检：" + if (ownsBerlin) "通过" else "未通过"
        } catch (e: Exception) {
            "官方世界数据：加载失败（${e.message ?: "未知错误"}）"
        }
    }

    /** 在手机上直接跑一段合成的 trigger/effect 脚本，确认解释器核心可用。 */
    private fun runtimeSelfTest(): Boolean {
        return try {
            val definitions = Clausewitz.parse(
                "test_effect = { add_political_power = 5 set_country_flag = self_test }\n" +
                    "test_trigger = { has_country_flag = self_test }"
            )
            val library = ScriptLibrary()
            library.addEffects(definitions)
            library.addTriggers(definitions)
            val world = ScriptWorld()
            val germany = world.country("GER")
            val triggers = TriggerEvaluator(library)
            val effects = EffectExecutor(library, triggers, Random(1L))
            effects.execute(
                Clausewitz.parse(
                    "test_effect = yes\n" +
                        "if = { limit = { test_trigger = yes } add_stability = 0.1 }\n" +
                        "country_event = { id = self_test.1 }"
                ),
                ScriptScope(world, germany, null, germany, null)
            )
            germany.politicalPower == 5f &&
                germany.flags.contains("self_test") &&
                world.eventQueue.size == 1
        } catch (e: Exception) {
            false
        }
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
