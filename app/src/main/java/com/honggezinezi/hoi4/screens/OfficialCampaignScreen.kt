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
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.honggezinezi.hoi4.Hoi4Game
import com.honggezinezi.hoi4.SafeArea
import com.honggezinezi.hoi4.game.OfficialCampaign
import com.honggezinezi.hoi4.game.OfficialWorld
import kotlin.math.abs

/**
 * 官方世界可玩模式：全部 1,081 州 / 90 个有领土国家。
 * 目标是先让官方世界“能玩”：选国家、日期推进、征兵、州级移动、进攻与 AI。
 * 经济、事件、国策和完整官方 UI 仍在继续接入。
 */
class OfficialCampaignScreen(private val game: Hoi4Game) : ScreenAdapter() {
    private val stage = Stage(ExtendViewport(1280f, 720f))
    private val ui = game.ui
    private val fonts = game.fonts
    private val root = Group()
    private val world = OfficialWorld.load()
    private val background = Image(ui.drawable(Color(0.02f, 0.025f, 0.03f, 1f)))
    private val topBar = Image(ui.topBarNine)
    private val bottomBar = Image(ui.officialBottomBarDrawable ?: ui.bottomBarNine)
    private val mapImage: Image
    private val lookup: Pixmap
    private val marker = Image(ui.drawable(Color(1f, 0.83f, 0.25f, 0.9f)))

    private val topLabel: Label
    private val infoLabel: Label
    private val backButton: TextButton
    private val recruitButton: TextButton
    private val actionButton: TextButton
    private val zoomOutButton: TextButton
    private val zoomInButton: TextButton
    private val zoomResetButton: TextButton
    private val speedButtons = arrayOfNulls<TextButton>(6)

    private val selectGroup = Group()
    private val countryLabel: Label
    private val selectHint: Label
    private val randomButton: TextButton
    private val randomMajorButton: TextButton
    private val startButton: TextButton

    private var mapAspect = 2048f / 744f
    private var viewReady = false
    private var started = false
    private var campaign: OfficialCampaign? = null
    private var selectedState = -1
    private var actionMode = false
    private var markerU = 0.5f
    private var markerV = 0.5f
    private var tickAccumulator = 0f

    private val countryTags = world.owners.sortedBy { world.countryName(it) }
    private val majorTags = countryTags.filter { (world.countries[it]?.stateCount ?: 0) >= 20 }
    private val rng = java.util.Random()
    private var selectedCountryTag: String? = null

    init {
        val worldTexture = Texture(Gdx.files.internal("hoi4_map/world.png")).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        mapAspect = worldTexture.width.toFloat() / worldTexture.height.toFloat()
        mapImage = Image(TextureRegionDrawable(worldTexture))
        lookup = Pixmap(Gdx.files.internal("hoi4_map/lookup.png"))
        mapImage.touchable = Touchable.enabled
        marker.isVisible = false

        stage.addActor(background)
        root.setSize(1280f, 720f)
        stage.addActor(root)
        root.addActor(mapImage)
        root.addActor(marker)
        topBar.touchable = Touchable.enabled
        bottomBar.touchable = Touchable.enabled
        root.addActor(topBar)
        root.addActor(bottomBar)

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

        topLabel = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
            setAlignment(Align.left)
        }
        root.addActor(topLabel)

        val speedLabels = listOf("暂停", "1", "2", "3", "4", "5")
        for (i in speedLabels.indices) {
            speedButtons[i] = TextButton(speedLabels[i], ui.tinyButton)
            speedButtons[i]?.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    campaign?.speed = i
                    updateHud()
                }
            })
            root.addActor(speedButtons[i])
        }

        recruitButton = TextButton("征兵", ui.tinyButton)
        recruitButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                val c = campaign ?: return
                if (selectedState >= 0) c.recruit(selectedState)
                updateHud()
            }
        })
        root.addActor(recruitButton)

        actionButton = TextButton("进军", ui.tinyButton)
        actionButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                val c = campaign ?: return
                if (selectedState < 0 || c.ownerOf(selectedState) != c.playerTag) {
                    c.lastMessage = "请先选择本国州"
                } else if (c.armyOf(selectedState) <= 0) {
                    c.lastMessage = "该州没有可调动的师"
                } else {
                    actionMode = !actionMode
                    if (actionMode) c.lastMessage = "请点击相邻目标州（再点进军取消）"
                }
                updateHud()
            }
        })
        root.addActor(actionButton)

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
                resetMapFit()
            }
        })
        root.addActor(zoomResetButton)

        infoLabel = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        root.addActor(infoLabel)

        // 国家选择面板
        selectGroup.setSize(1280f, 720f)
        root.addActor(selectGroup)
        val selectBg = Image(ui.officialCountrySelectBg ?: ui.panelNine)
        selectBg.touchable = Touchable.enabled
        selectGroup.addActor(selectBg)
        val selectTitle = Label("官方世界 · 选择国家", ui.labelStyle(fonts.ui, ui.accent))
        selectTitle.setAlignment(Align.center)
        selectGroup.addActor(selectTitle)
        countryLabel = Label("", ui.labelStyle(fonts.ui, ui.text))
        countryLabel.setAlignment(Align.center)
        selectGroup.addActor(countryLabel)
        selectHint = Label("点击地图上的国家选择；可拖动、缩放地图", ui.labelStyle(fonts.tiny, ui.muted))
        selectHint.setAlignment(Align.center)
        selectGroup.addActor(selectHint)
        randomButton = TextButton("随机国家", ui.tinyButton)
        randomMajorButton = TextButton("随机主要国家", ui.tinyButton)
        startButton = TextButton("开始战役", ui.normalButton)
        randomButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                randomCountry(false)
            }
        })
        randomMajorButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                randomCountry(true)
            }
        })
        startButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                startCampaign()
            }
        })
        selectGroup.addActor(randomButton)
        selectGroup.addActor(randomMajorButton)
        selectGroup.addActor(startButton)
        // 保存选择面板的位置供 layoutHud 使用
        selectBg.name = "bg"
        selectTitle.name = "title"

        mapImage.addListener(object : InputListener() {
            var lastX = 0f
            var lastY = 0f
            var moved = 0f
            var pinchDist = 0f
            var lastTapTime = 0L
            var lastTapX = 0f
            var lastTapY = 0f

            private fun pointerWorld(index: Int): Vector2 {
                val v = Vector2(Gdx.input.getX(index).toFloat(), Gdx.input.getY(index).toFloat())
                stage.screenToStageCoordinates(v)
                return v
            }

            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                lastX = event?.stageX ?: x
                lastY = event?.stageY ?: y
                moved = 0f
                pinchDist = 0f
                return true
            }

            override fun touchDragged(event: InputEvent?, x: Float, y: Float, pointer: Int) {
                if (Gdx.input.isTouched(0) && Gdx.input.isTouched(1)) {
                    val p0 = pointerWorld(0)
                    val p1 = pointerWorld(1)
                    val dist = kotlin.math.hypot(p0.x - p1.x, p0.y - p1.y)
                    if (pinchDist > 0f) {
                        zoomAt((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f, dist / pinchDist)
                    }
                    pinchDist = dist
                    moved = 999f
                    return
                }
                val sx = event?.stageX ?: x
                val sy = event?.stageY ?: y
                val dx = sx - lastX
                val dy = sy - lastY
                mapImage.moveBy(dx, dy)
                moved += abs(dx) + abs(dy)
                lastX = sx
                lastY = sy
                clampMap()
                updateMarker()
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                pinchDist = 0f
                if (moved >= 10f) return
                val sx = event?.stageX ?: x
                val sy = event?.stageY ?: y
                val now = System.currentTimeMillis()
                if (now - lastTapTime in 0L..320L &&
                    abs(sx - lastTapX) < 64f && abs(sy - lastTapY) < 64f
                ) {
                    zoomAt(sx, sy, 1.6f)
                    lastTapTime = 0L
                } else {
                    lastTapTime = now
                    lastTapX = sx
                    lastTapY = sy
                    pick(sx, sy)
                }
            }
        })
        updateSelectionPanel()
    }

    private fun randomCountry(majorOnly: Boolean) {
        val pool = if (majorOnly) majorTags else countryTags
        if (pool.isEmpty()) return
        val tag = pool[rng.nextInt(pool.size)]
        selectedCountryTag = tag
        selectedState = world.countries[tag]?.capitalState ?: -1
        marker.isVisible = false
        updateSelectionPanel()
        updateHud()
    }

    private fun updateSelectionPanel() {
        val tag = selectedCountryTag
        startButton.isDisabled = tag == null
        if (tag == null) {
            countryLabel.setText("未选择国家\n点击地图上的国家，或使用随机按钮")
            return
        }
        val country = world.countries[tag]
        val states = world.states.values.count { it.owner == tag }
        val major = if (states >= 20) "主要国家" else "次要国家"
        countryLabel.setText(
            "${world.countryName(tag)}（$tag）\n$major · $states 个州\n" +
                "首都：${stateOf(country?.capitalState ?: 0)}"
        )
    }

    private fun startCampaign() {
        val tag = selectedCountryTag ?: return
        if (started) return
        campaign = OfficialCampaign(world, tag)
        started = true
        selectGroup.isVisible = false
        selectedState = world.countries[tag]?.capitalState ?: -1
        marker.isVisible = false
        actionMode = false
        if (selectedState >= 0) {
            campaign?.lastMessage = "已选择 ${stateOf(selectedState)}，点击地图上的州进行操作"
        }
        resetMapFit()
        layoutHud()
    }

    private fun stateOf(stateId: Int): String {
        val st = world.states[stateId] ?: return "州 #$stateId"
        return st.name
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

    private fun resetMapFit() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val availW = W - safe[0] - safe[1] - 24f
        val availH = H - safe[2] - 60f - 190f
        var w = availW
        var h = w / mapAspect
        if (h > availH) {
            h = availH
            w = h * mapAspect
        }
        mapImage.setBounds((W - w) / 2f, 154f + safe[3] + (availH - h) / 2f, w, h)
        viewReady = true
        updateMarker()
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
        // 官方地图源是 4096 宽，限制放大倍率避免过度拉伸导致模糊
        val maxW = stage.viewport.worldWidth * 6f
        val newW = (imgW * factor).coerceIn(minW, maxW)
        val newH = newW / mapAspect
        val fx = ((sx - imgX) / imgW).coerceIn(0f, 1f)
        val fy = ((sy - imgY) / imgH).coerceIn(0f, 1f)
        mapImage.setBounds(sx - fx * newW, sy - fy * newH, newW, newH)
        clampMap()
        updateMarker()
    }

    private fun updateMarker() {
        if (!marker.isVisible) return
        marker.setPosition(
            mapImage.x + markerU * mapImage.width - 8f,
            mapImage.y + markerV * mapImage.height - 8f
        )
    }

    private fun pick(sx: Float, sy: Float) {
        val imgX = mapImage.x
        val imgY = mapImage.y
        val imgW = mapImage.width
        val imgH = mapImage.height
        if (sx < imgX || sx > imgX + imgW || sy < imgY || sy > imgY + imgH) return
        val u = ((sx - imgX) / imgW).coerceIn(0f, 1f)
        val v = ((sy - imgY) / imgH).coerceIn(0f, 1f)
        val px = (u * lookup.width).toInt().coerceIn(0, lookup.width - 1)
        val py = ((1f - v) * lookup.height).toInt().coerceIn(0, lookup.height - 1)
        val color = lookup.getPixel(px, py)
        val provinceId = ((color ushr 24) and 0xFF) + (((color ushr 16) and 0xFF) shl 8)
        val stateId = world.provinces[provinceId]?.stateId ?: 0
        if (stateId <= 0) return
        markerU = u
        markerV = v
        marker.isVisible = true
        updateMarker()
        if (!started) {
            val owner = world.states[stateId]?.owner ?: ""
            if (owner.isEmpty()) return
            selectedCountryTag = owner
            selectedState = stateId
            updateSelectionPanel()
            updateHud()
            return
        }
        val c = campaign ?: return

        if (actionMode && selectedState >= 0 && stateId != selectedState &&
            c.neighbors(selectedState).contains(stateId)
        ) {
            c.moveOrAttack(selectedState, stateId)
            actionMode = false
            selectedState = stateId
        } else {
            selectedState = stateId
            actionMode = false
        }
        updateHud()
    }

    private fun updateHud() {
        val c = campaign
        if (!started || c == null) {
            topLabel.setText("官方世界 · 选择国家（1936）")
            infoLabel.setText(
                if (selectedCountryTag == null)
                    "点击地图上的国家选择；也可以使用随机国家 / 随机主要国家。"
                else
                    "已选择 ${world.countryName(selectedCountryTag!!)}；点击「开始战役」进入世界。"
            )
            return
        }
        topLabel.setText(
            "${c.countryName(c.playerTag)}  ${c.dateLabel()}  政治点 ${c.politicalPower[c.playerTag] ?: 0}  " +
                "人力 ${c.manpower[c.playerTag] ?: 0}  师 ${c.totalDivisions(c.playerTag)}  速度 ${c.speed}"
        )
        val sb = StringBuilder()
        if (selectedState < 0) {
            sb.append("点击地图上的州；选择己方州后可以征兵或进军。")
        } else {
            val st = world.states[selectedState]
            val owner = c.ownerOf(selectedState)
            val army = c.armyOf(selectedState)
            sb.append("选中：${st?.name ?: "州 #$selectedState"}  ·  ${c.countryName(owner)}  ·  驻军 $army 个师")
            if (st != null) sb.append("  ·  胜利点 ${st.vp}")
            sb.append("\n相邻：")
            sb.append(c.neighbors(selectedState).take(8).joinToString("、") { stateOf(it) })
            if (c.neighbors(selectedState).size > 8) sb.append("…")
        }
        if (c.lastMessage.isNotEmpty()) sb.append("\n").append(c.lastMessage)
        infoLabel.setText(sb.toString())
        for (i in speedButtons.indices) speedButtons[i]?.setChecked(c.speed == i)
        actionButton.setText(if (actionMode) "取消进军" else "进军")
    }

    private fun layoutHud() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val topH = 56f
        val bottomH = 100f + safe[3]
        root.setSize(W, H)
        background.setBounds(0f, 0f, W, H)
        mapImage.setSize(mapImage.width, mapImage.height)
        topBar.setBounds(0f, H - topH - safe[2], W, topH + safe[2])
        bottomBar.setBounds(0f, 0f, W, bottomH)
        backButton.setBounds(safe[0] + 12f, H - safe[2] - 44f, 64f, 32f)
        topLabel.setBounds(safe[0] + 86f, H - safe[2] - 44f, W - safe[0] - safe[1] - 390f, 32f)
        var sx = W - safe[1] - 280f
        for (i in speedButtons.indices) {
            val w = if (i == 0) 58f else 40f
            speedButtons[i]?.setBounds(sx, H - safe[2] - 42f, w, 30f)
            speedButtons[i]?.isVisible = started
            sx += w + 4f
        }
        recruitButton.setBounds(safe[0] + 12f, bottomH + 10f, 78f, 38f)
        actionButton.setBounds(safe[0] + 96f, bottomH + 10f, 104f, 38f)
        zoomOutButton.setBounds(W - safe[1] - 166f, bottomH + 10f, 40f, 38f)
        zoomInButton.setBounds(W - safe[1] - 122f, bottomH + 10f, 40f, 38f)
        zoomResetButton.setBounds(W - safe[1] - 78f, bottomH + 10f, 66f, 38f)
        recruitButton.isVisible = started
        actionButton.isVisible = started
        zoomOutButton.isVisible = true
        zoomInButton.isVisible = true
        zoomResetButton.isVisible = true
        infoLabel.setBounds(safe[0] + 14f, 12f, W - safe[0] - safe[1] - 28f, bottomH - 24f)

        if (!started) {
            if (!viewReady) resetMapFit()
            selectGroup.setBounds(0f, 0f, W, H)
            selectGroup.isVisible = true
            val panelW = 480f
            val panelH = 285f
            val px = 34f + safe[0]
            val py = H - safe[2] - 70f - panelH
            (selectGroup.findActor<Image>("bg"))?.setBounds(px, py, panelW, panelH)
            (selectGroup.findActor<Label>("title"))?.setBounds(px + 20f, py + panelH - 48f, panelW - 40f, 36f)
            countryLabel.setBounds(px + 24f, py + 130f, panelW - 48f, 100f)
            selectHint.setBounds(px + 24f, py + 100f, panelW - 48f, 24f)
            randomButton.setBounds(px + 24f, py + 54f, 126f, 40f)
            randomMajorButton.setBounds(px + 160f, py + 54f, 180f, 40f)
            startButton.setBounds(px + 24f, py + 12f, panelW - 48f, 36f)
        } else {
            selectGroup.isVisible = false
            if (!viewReady) resetMapFit()
        }
        updateHud()
    }

    override fun show() {
        Gdx.input.inputProcessor = stage
        layoutHud()
    }

    override fun render(delta: Float) {
        Gdx.gl.glClearColor(0.02f, 0.025f, 0.03f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        if (started) {
            val c = campaign
            if (c != null && c.speed > 0) {
                tickAccumulator += delta * c.speed
                var changed = false
                while (tickAccumulator >= 0.6f) {
                    tickAccumulator -= 0.6f
                    c.advanceDay()
                    changed = true
                }
                if (changed) updateHud()
            }
        }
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
