package com.honggezinezi.hoi4.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.honggezinezi.hoi4.Hoi4Game
import com.honggezinezi.hoi4.SafeArea
import com.honggezinezi.hoi4.game.OfficialWorld
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.math.min

/**
 * 原版地图查看器：读取由 tools/import_hoi4_map.py 从用户自备的《钢铁雄心4》文件中
 * 生成的世界政治地图与省份查询表。此界面只做浏览和查看，不驱动游戏玩法。
 */
class OfficialMapScreen(private val game: Hoi4Game) : ScreenAdapter() {
    private val stage = Stage(ExtendViewport(1280f, 720f))
    private val ui = game.ui
    private val fonts = game.fonts
    private val root = Group()
    private val topBar = Image(ui.topBarNine)
    private val bottomBar = Image(ui.bottomBarNine)
    private val background = Image(ui.drawable(Color(0.02f, 0.025f, 0.03f, 1f)))
    private val mapImage: Image
    private val title: Label
    private val subtitle: Label
    private val infoLabel: Label
    private val backButton: TextButton
    private val zoomOutButton: TextButton
    private val zoomInButton: TextButton
    private val zoomResetButton: TextButton
    private val lookup: Pixmap
    private val provinces = HashMap<Int, ProvinceInfo>()
    private var viewReady = false
    private var mapAspect = 2048f / 745f
    private val officialWorld = try { OfficialWorld.load() } catch (e: Exception) { null }

    private class ProvinceInfo(
        val id: Int,
        val stateId: Int,
        val owner: String,
        val ownerName: String,
        val stateName: String,
        val terrain: String,
        val type: String,
        val vp: Int
    )

    init {
        val worldTexture = Texture(Gdx.files.internal("hoi4_map/world.png")).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        mapAspect = worldTexture.width.toFloat() / worldTexture.height.toFloat()
        mapImage = Image(TextureRegionDrawable(worldTexture))
        mapImage.touchable = Touchable.enabled
        lookup = Pixmap(Gdx.files.internal("hoi4_map/lookup.png"))

        loadProvinceInfo()

        stage.addActor(background)
        root.setSize(1280f, 720f)
        stage.addActor(root)

        root.addActor(mapImage)
        topBar.touchable = Touchable.enabled
        bottomBar.touchable = Touchable.enabled
        root.addActor(topBar)
        root.addActor(bottomBar)

        title = Label("原版地图预览", ui.labelStyle(fonts.ui, ui.accent))
        root.addActor(title)
        val counts = officialWorld?.let {
            "${it.provinces.size} 省 / ${it.states.size} 州 / ${it.owners.size} 个有领土国家 / ${it.countries.size} 个国家标签"
        } ?: "地图数据"
        subtitle = Label(
            "正版世界数据：$counts · 当前为查看器，完整战役引擎仍在接入",
            ui.labelStyle(fonts.tiny, ui.muted)
        )
        root.addActor(subtitle)
        backButton = TextButton("返回", ui.tinyButton)
        backButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                Gdx.app.postRunnable {
                    game.setScreen(MainMenuScreen(game))
                    dispose()
                }
            }
        })
        root.addActor(backButton)
        zoomOutButton = TextButton("-", ui.tinyButton)
        zoomOutButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                zoomAt(stage.viewport.worldWidth / 2f, stage.viewport.worldHeight / 2f, 0.8f)
            }
        })
        root.addActor(zoomOutButton)
        zoomInButton = TextButton("+", ui.tinyButton)
        zoomInButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                zoomAt(stage.viewport.worldWidth / 2f, stage.viewport.worldHeight / 2f, 1.25f)
            }
        })
        root.addActor(zoomInButton)
        zoomResetButton = TextButton("复位", ui.tinyButton)
        zoomResetButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                resetView()
            }
        })
        root.addActor(zoomResetButton)
        infoLabel = Label(
            "点击地图上的省份查看所属州、国家和胜利点；单指拖动，双指缩放。",
            ui.labelStyle(fonts.small, ui.text)
        )
        infoLabel.setWrap(true)
        infoLabel.setAlignment(Align.topLeft)
        root.addActor(infoLabel)

        mapImage.addListener(object : InputListener() {
            var lastX = 0f
            var lastY = 0f
            var downX = 0f
            var moved = 0f

            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                lastX = event?.stageX ?: x
                lastY = event?.stageY ?: y
                downX = lastX
                moved = 0f
                return true
            }

            override fun touchDragged(event: InputEvent?, x: Float, y: Float, pointer: Int) {
                val sx = event?.stageX ?: x
                val sy = event?.stageY ?: y
                val dx = sx - lastX
                val dy = sy - lastY
                mapImage.moveBy(dx, dy)
                moved += abs(dx) + abs(dy)
                lastX = sx
                lastY = sy
                clampMap()
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                if (moved < 10f) pick(event?.stageX ?: x, event?.stageY ?: y)
            }

            override fun scrolled(event: InputEvent?, x: Float, y: Float, amountX: Float, amountY: Float): Boolean {
                val sx = event?.stageX ?: x
                val sy = event?.stageY ?: y
                zoomAt(sx, sy, if (amountY > 0f) 1.18f else 1f / 1.18f)
                return true
            }
        })
    }

    private fun loadProvinceInfo() {
        val file = Gdx.files.internal("hoi4_map/provinces.tsv.gz")
        if (!file.exists()) return
        GZIPInputStream(file.read()).use { gz ->
            BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).use { reader ->
                reader.readLine()
                while (true) {
                    val line = reader.readLine() ?: break
                    val p = line.split("\t")
                    if (p.size < 8) continue
                    val id = p[0].toIntOrNull() ?: continue
                    provinces[id] = ProvinceInfo(
                        id,
                        p[1].toIntOrNull() ?: 0,
                        p[2], p[3], p[4], p[5], p[6],
                        p[7].toIntOrNull() ?: 0
                    )
                }
            }
        }
    }

    private fun safeInsets(): FloatArray {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val sw = Gdx.graphics.width.toFloat().coerceAtLeast(1f)
        val sh = Gdx.graphics.height.toFloat().coerceAtLeast(1f)
        return floatArrayOf(
            (SafeArea.left * W / sw).coerceIn(0f, 120f),
            (SafeArea.right * W / sw).coerceIn(0f, 120f),
            (SafeArea.top * H / sh).coerceIn(0f, 120f),
            (SafeArea.bottom * H / sh).coerceIn(0f, 120f)
        )
    }

    private fun layoutHud() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val topH = 52f
        val bottomH = 84f + safe[3]
        root.setPosition(0f, 0f)
        root.setSize(W, H)
        background.setBounds(0f, 0f, W, H)
        topBar.setBounds(0f, H - topH - safe[2], W, topH + safe[2])
        bottomBar.setBounds(0f, 0f, W, bottomH)
        backButton.setBounds(safe[0] + 12f, H - safe[2] - 42f, 70f, 32f)
        title.setBounds(safe[0] + 92f, H - safe[2] - 42f, 220f, 32f)
        subtitle.setBounds(safe[0] + 300f, H - safe[2] - 38f, W - safe[0] - safe[1] - 330f, 26f)
        infoLabel.setBounds(safe[0] + 18f, 18f, W - safe[0] - safe[1] - 36f, 60f)
        val controlY = safe[3] + 84f + 10f
        zoomOutButton.setBounds(safe[0] + 12f, controlY, 42f, 34f)
        zoomInButton.setBounds(safe[0] + 58f, controlY, 42f, 34f)
        zoomResetButton.setBounds(safe[0] + 104f, controlY, 64f, 34f)
        if (!viewReady) resetView()
    }

    private fun resetView() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val availW = W - safe[0] - safe[1] - 24f
        val availH = H - safe[2] - 70f - 116f
        var w = availW
        var h = w / mapAspect
        if (h > availH) {
            h = availH
            w = h * mapAspect
        }
        mapImage.setBounds(
            (W - w) / 2f,
            safe[3] + 84f + (availH - h) / 2f,
            w, h
        )
        viewReady = true
    }

    private fun clampMap() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val w = mapImage.width
        val h = mapImage.height
        if (w <= W) mapImage.x = (W - w) / 2f
        else mapImage.x = mapImage.x.coerceIn(W - w, 0f)
        if (h <= H) mapImage.y = (H - h) / 2f
        else mapImage.y = mapImage.y.coerceIn(H - h, 0f)
    }

    private fun zoomAt(sx: Float, sy: Float, factor: Float) {
        val imgX = mapImage.x
        val imgY = mapImage.y
        val imgW = mapImage.width
        val imgH = mapImage.height
        val minW = stage.viewport.worldWidth * 0.35f
        val maxW = stage.viewport.worldWidth * 10f
        val newW = (imgW * factor).coerceIn(minW, maxW)
        val newH = newW / mapAspect
        val fx = ((sx - imgX) / imgW).coerceIn(0f, 1f)
        val fy = ((sy - imgY) / imgH).coerceIn(0f, 1f)
        mapImage.setBounds(sx - fx * newW, sy - fy * newH, newW, newH)
        clampMap()
    }

    private fun pick(sx: Float, sy: Float) {
        val imgX = mapImage.x
        val imgY = mapImage.y
        val imgW = mapImage.width
        val imgH = mapImage.height
        if (sx < imgX || sx > imgX + imgW || sy < imgY || sy > imgY + imgH) return
        val px = (((sx - imgX) / imgW) * lookup.width).toInt().coerceIn(0, lookup.width - 1)
        val py = ((1f - (sy - imgY) / imgH) * lookup.height).toInt().coerceIn(0, lookup.height - 1)
        val c = lookup.getPixel(px, py)
        val r = (c ushr 24) and 0xFF
        val g = (c ushr 16) and 0xFF
        val id = r + (g shl 8)
        if (id <= 0) {
            infoLabel.setText("点击地图上的省份查看信息。")
            return
        }
        val info = provinces[id]
        if (info == null) {
            infoLabel.setText("省份 #$id（无州归属数据）")
            return
        }
        val terrain = when (info.terrain) {
            "forest" -> "森林"
            "hills" -> "丘陵"
            "mountain" -> "山地"
            "plains" -> "平原"
            "urban" -> "城市"
            "desert" -> "沙漠"
            "marsh" -> "沼泽"
            "jungle" -> "丛林"
            else -> info.terrain
        }
        val type = when (info.type) {
            "land" -> "陆地"
            "lake" -> "湖泊"
            "sea" -> "海洋"
            else -> info.type
        }
        val owner = if (info.owner.isBlank()) "无主" else "${info.ownerName}（${info.owner}）"
        val state = officialWorld?.states?.get(info.stateId)
        val extra = if (state != null) {
            "  ·  州类别：${state.category}  ·  核心：${state.cores.joinToString("/")}"
        } else ""
        infoLabel.setText(
            "省份 #${info.id}  ·  州：${info.stateName}（#${info.stateId}）  ·  所有者：$owner\n" +
                "地形：$terrain  ·  类型：$type  ·  胜利点：${info.vp}$extra"
        )
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
        layoutHud()
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.02f, 0.025f, 0.03f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(delta)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
        layoutHud()
    }

    override fun dispose() {
        lookup.dispose()
        stage.dispose()
    }
}
