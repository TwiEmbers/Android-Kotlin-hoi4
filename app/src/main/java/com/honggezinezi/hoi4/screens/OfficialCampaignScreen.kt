package com.honggezinezi.hoi4.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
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
    private val topBar = Image(ui.officialTopbarDrawable ?: ui.topBarNine)
    private val mapImage: Image
    private val lookup: Pixmap
    private val marker = Image(ui.drawable(Color(1f, 0.83f, 0.25f, 0.9f)))
    private val unitLayer = UnitLayer()

    private val topLabel: Label
    private val statIcons = mutableListOf<Image?>()
    private val statLabels = mutableListOf<Label>()
    private val infoLabel: Label
    private val infoBg = Image(
        ui.officialGenericHeader ?: ui.drawable(Color(0.04f, 0.05f, 0.06f, 0.86f))
    )
    private val backButton: TextButton
    private val recruitButton: TextButton
    private val actionButton: TextButton
    private val zoomOutButton: TextButton
    private val zoomInButton: TextButton
    private val zoomResetButton: TextButton
    private val speedButtons = arrayOfNulls<TextButton>(6)
    private val speedPips = mutableListOf<Image>()
    private var speedPanelImage: Image? = null
    private var speedPauseImage: Image? = null
    private var officialSpeed = false
    private var resumeSpeed = 1

    private val selectGroup = Group()
    private val countryLabel: Label
    private val selectHint: Label
    private val randomButton: TextButton
    private val randomMajorButton: TextButton
    private val startButton: TextButton

    private val diploGroup = Group()
    private val diploBg = Image(ui.officialDiploPanel ?: ui.panelNine)
    private val diploTitle: Label
    private val diploName: Label
    private val diploInfo: Label
    private val declareButton: TextButton
    private val diploCloseButton: TextButton
    private var diploTag: String? = null

    private val formationGroup = Group()
    private val formationCards = mutableListOf<FormationCard>()
    private var selectedFormationType = 0 // 1 = 集团军群，2 = 集团军
    private var selectedFormationId = -1
    private var formationMode = false

    private class FormationCard(
        val type: Int,
        val id: Int,
        val card: Group,
        val background: Image,
        val badge: Image,
        val nameLabel: Label,
        val countLabel: Label
    )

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
        unitLayer.touchable = Touchable.disabled
        root.addActor(unitLayer)
        topBar.touchable = Touchable.enabled
        root.addActor(topBar)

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
        val statTextureIndex = listOf(0, 1, 4) // 政治点 / 人力 / 师（装备图标）
        for (idx in statTextureIndex) {
            val texture = ui.officialStatTextures.getOrNull(idx)
            val icon = if (texture != null) {
                Image(TextureRegionDrawable(TextureRegion(texture)))
            } else null
            if (icon != null) {
                root.addActor(icon)
            }
            statIcons.add(icon)
            val label = Label("", ui.labelStyle(fonts.small, ui.text))
            root.addActor(label)
            statLabels.add(label)
        }

        val speedLabels = listOf("暂停", "1", "2", "3", "4", "5")
        for (i in speedLabels.indices) {
            speedButtons[i] = TextButton(speedLabels[i], ui.tinyButton)
            speedButtons[i]?.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    campaign?.speed = i
                    if (i > 0) resumeSpeed = i
                    updateHud()
                }
            })
            root.addActor(speedButtons[i])
        }
        val speedPanel = ui.officialSpeedPanelDrawable
        val speedPlay = ui.officialSpeedPlayDrawable
        val speedPause = ui.officialSpeedPauseDrawable
        val speedPip = ui.officialSpeedPipDrawable
        if (speedPanel != null && speedPlay != null && speedPause != null && speedPip != null) {
            officialSpeed = true
            speedPanelImage = Image(speedPanel).apply { isVisible = false }
            root.addActor(speedPanelImage)
            speedPauseImage = Image(speedPlay).apply { isVisible = false }
            speedPauseImage?.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    val c = campaign ?: return
                    if (c.speed == 0) {
                        c.speed = if (resumeSpeed > 0) resumeSpeed else 1
                    } else {
                        resumeSpeed = c.speed
                        c.speed = 0
                    }
                    updateHud()
                }
            })
            root.addActor(speedPauseImage)
            for (i in 1..5) {
                val pip = Image(speedPip).apply { isVisible = false }
                val target = i
                pip.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        game.sounds.play("click")
                        campaign?.speed = target
                        resumeSpeed = target
                        updateHud()
                    }
                })
                root.addActor(pip)
                speedPips.add(pip)
            }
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
                    if (actionMode) {
                        formationMode = false
                        closeDiplomacy()
                        c.lastMessage = "请点击相邻目标州（再点进军取消）"
                    }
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
        infoBg.touchable = Touchable.disabled
        infoLabel.touchable = Touchable.disabled
        root.addActor(infoBg)
        root.addActor(infoLabel)
        formationGroup.isVisible = false
        formationGroup.touchable = Touchable.childrenOnly
        root.addActor(formationGroup)

        // 国家选择面板
        selectGroup.setSize(1280f, 720f)
        // 只让面板子控件接收点击，地图区域必须能穿透给 mapImage
        selectGroup.touchable = Touchable.childrenOnly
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

        // 外交面板：点击外国州弹出
        diploGroup.setSize(1280f, 720f)
        diploGroup.touchable = Touchable.childrenOnly
        diploGroup.isVisible = false
        root.addActor(diploGroup)
        diploBg.touchable = Touchable.enabled
        diploGroup.addActor(diploBg)
        diploTitle = Label("外交", ui.labelStyle(fonts.ui, ui.accent))
        diploTitle.setAlignment(Align.center)
        diploGroup.addActor(diploTitle)
        diploName = Label("", ui.labelStyle(fonts.ui, ui.text))
        diploName.setAlignment(Align.center)
        diploGroup.addActor(diploName)
        diploInfo = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        diploGroup.addActor(diploInfo)
        declareButton = TextButton("宣战", ui.normalButton)
        declareButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                val c = campaign ?: return
                val target = diploTag ?: return
                c.declareWar(c.playerTag, target)
                updateDiploPanel()
                updateHud()
            }
        })
        diploGroup.addActor(declareButton)
        diploCloseButton = TextButton("关闭", ui.normalButton)
        diploCloseButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                closeDiplomacy()
            }
        })
        diploGroup.addActor(diploCloseButton)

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

    private fun openDiplomacy(tag: String) {
        diploTag = tag
        diploGroup.isVisible = true
        updateDiploPanel()
        layoutHud()
    }

    private fun closeDiplomacy() {
        diploTag = null
        diploGroup.isVisible = false
    }

    private fun updateDiploPanel() {
        val tag = diploTag ?: return
        val c = campaign ?: return
        val country = world.countries[tag]
        val states = world.states.values.count { it.owner == tag }
        val major = if (states >= 20) "主要国家" else "次要国家"
        val war = c.atWar(c.playerTag, tag)
        diploName.setText("${world.countryName(tag)}（$tag）")
        diploInfo.setText(
            "$major · $states 个州\n" +
                "首都：${stateOf(country?.capitalState ?: 0)}\n" +
                "关系：${if (war) "战争状态" else "和平"}\n" +
                "点击「宣战」后，部署在相邻州的部队才能进攻该国。"
        )
        declareButton.setText(if (war) "已处于战争" else "宣战")
        declareButton.isDisabled = war || states == 0
    }

    private fun startCampaign() {
        val tag = selectedCountryTag ?: return
        if (started) return
        campaign = OfficialCampaign(world, tag)
        started = true
        selectGroup.isVisible = false
        closeDiplomacy()
        selectedState = world.countries[tag]?.capitalState ?: -1
        marker.isVisible = false
        actionMode = false
        selectedFormationType = 0
        selectedFormationId = -1
        formationMode = false
        if (selectedState >= 0) {
            campaign?.lastMessage = "已选择 ${stateOf(selectedState)}，点击地图上的州进行操作"
        }
        buildFormationCards()
        resetMapFit()
        layoutHud()
    }

    private fun buildFormationCards() {
        val c = campaign ?: return
        formationGroup.clearChildren()
        formationCards.clear()
        val badgeDrawable = ui.officialArmyGroupBadge ?: ui.drawable(Color(0.25f, 0.2f, 0.12f, 1f))
        val cardBgDrawable = ui.officialArmyCardBg ?: ui.panelNine
        for (group in c.armyGroups.values.filter { it.owner == c.playerTag }.sortedBy { it.id }) {
            formationCards.add(makeFormationCard(1, group.id, group.name, badgeDrawable, cardBgDrawable))
            for (army in c.fieldArmies.values.filter { it.owner == c.playerTag && it.groupId == group.id }.sortedBy { it.id }) {
                formationCards.add(makeFormationCard(2, army.id, army.name, badgeDrawable, cardBgDrawable))
            }
        }
        formationGroup.isVisible = started
    }

    private fun makeFormationCard(
        type: Int,
        id: Int,
        name: String,
        badgeDrawable: Drawable,
        cardBgDrawable: Drawable
    ): FormationCard {
        val card = Group()
        val bg = Image(cardBgDrawable)
        bg.touchable = Touchable.enabled
        bg.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                selectFormation(type, id)
            }
        })
        card.addActor(bg)
        val badge = Image(badgeDrawable)
        badge.touchable = Touchable.disabled
        card.addActor(badge)
        val nameLabel = Label(name, ui.labelStyle(fonts.tiny, ui.text))
        nameLabel.touchable = Touchable.disabled
        card.addActor(nameLabel)
        val countLabel = Label("", ui.labelStyle(fonts.tiny, ui.accent))
        countLabel.touchable = Touchable.disabled
        card.addActor(countLabel)
        formationGroup.addActor(card)
        return FormationCard(type, id, card, bg, badge, nameLabel, countLabel)
    }

    private fun selectFormation(type: Int, id: Int) {
        val c = campaign ?: return
        if (selectedFormationType == type && selectedFormationId == id && formationMode) {
            formationMode = false
            c.lastMessage = "已取消集团军命令"
        } else {
            selectedFormationType = type
            selectedFormationId = id
            formationMode = true
            actionMode = false
            closeDiplomacy()
            c.lastMessage = if (type == 1) "已选择集团军群，点击相邻目标州进军"
            else "已选择集团军，点击相邻目标州进军"
        }
        updateHud()
    }

    private fun updateFormationCards() {
        val c = campaign ?: return
        val normal = ui.officialArmyGroupBadge ?: return
        val selected = ui.officialArmyGroupBadgeSelected ?: normal
        for (card in formationCards) {
            val isSelected = card.type == selectedFormationType && card.id == selectedFormationId &&
                formationMode
            card.badge.setDrawable(if (isSelected) selected else normal)
            card.nameLabel.color = if (isSelected) ui.accent else ui.text
            val count = if (card.type == 1) c.armyGroupDivisions(card.id) else c.armyDivisions(card.id)
            card.countLabel.setText("$count 师")
        }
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
        val reserve = 112f + safe[3]
        val availH = H - safe[2] - 56f - reserve - 8f
        var w = availW
        var h = w / mapAspect
        if (h > availH) {
            h = availH
            w = h * mapAspect
        }
        mapImage.setBounds((W - w) / 2f, reserve + 4f + (availH - h) / 2f, w, h)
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
        // 官方地图原生 5632 宽；限制到 5 倍，接近原图分辨率避免拉伸模糊
        val maxW = stage.viewport.worldWidth * 10f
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

        if (formationMode) {
            val targetOwner = c.ownerOf(stateId)
            if (targetOwner.isNotEmpty() && targetOwner != c.playerTag &&
                !c.atWar(c.playerTag, targetOwner)
            ) {
                c.lastMessage = "需要先向 ${c.countryName(targetOwner)} 宣战"
            } else {
                val acted = when (selectedFormationType) {
                    1 -> c.orderArmyGroup(selectedFormationId, stateId)
                    2 -> c.orderArmy(selectedFormationId, stateId)
                    else -> 0
                }
                c.lastMessage = if (acted > 0) "集团军命令已下达（目标：${stateOf(stateId)}）"
                else "没有与该州相邻的部队"
            }
            formationMode = false
            actionMode = false
            selectedState = stateId
            closeDiplomacy()
            updateHud()
            return
        }
        if (actionMode && selectedState >= 0 && stateId != selectedState &&
            c.neighbors(selectedState).contains(stateId)
        ) {
            c.moveOrAttack(selectedState, stateId)
            actionMode = false
            selectedState = stateId
            closeDiplomacy()
        } else {
            selectedState = stateId
            actionMode = false
            val owner = c.ownerOf(stateId)
            if (owner.isNotEmpty() && owner != c.playerTag) {
                openDiplomacy(owner)
            } else {
                closeDiplomacy()
            }
        }
        updateHud()
    }

    private fun updateHud() {
        val c = campaign
        if (!started || c == null) {
            topLabel.setText("官方世界 · 选择国家（1936）")
            for (l in statLabels) l.setText("")
            infoLabel.setText(
                if (selectedCountryTag == null)
                    "点击地图上的国家选择；也可以使用随机国家 / 随机主要国家。"
                else
                    "已选择 ${world.countryName(selectedCountryTag!!)}；点击「开始战役」进入世界。"
            )
            return
        }
        topLabel.setText("${c.countryName(c.playerTag)}  ${c.dateLabel()}")
        statLabels.getOrNull(0)?.setText("${c.politicalPower[c.playerTag] ?: 0}")
        statLabels.getOrNull(1)?.setText("${c.manpower[c.playerTag] ?: 0}")
        statLabels.getOrNull(2)?.setText("${c.totalDivisions(c.playerTag)}")
        val sb = StringBuilder()
        if (selectedState < 0) {
            sb.append("点击地图上的州；选择己方州后可以征兵或进军。")
        } else {
            val st = world.states[selectedState]
            val owner = c.ownerOf(selectedState)
            val army = c.armyOf(selectedState)
            sb.append("${st?.name ?: "州 #$selectedState"}  ·  ${c.countryName(owner)}  ·  驻军 $army 个师")
            if (st != null) sb.append("  ·  胜利点 ${st.vp}")
            sb.append("\n相邻：")
            sb.append(c.neighbors(selectedState).take(8).joinToString("、") { stateOf(it) })
            if (c.neighbors(selectedState).size > 8) sb.append("…")
        }
        if (c.lastMessage.isNotEmpty()) sb.append("\n").append(c.lastMessage)
        infoLabel.setText(sb.toString())
        if (officialSpeed) {
            speedPauseImage?.setDrawable(
                (if (c.speed == 0) ui.officialSpeedPlayDrawable
                 else ui.officialSpeedPauseDrawable)!!
            )
            for (i in speedPips.indices) {
                speedPips[i].color = if (c.speed == i + 1) Color.WHITE
                else Color(0.30f, 0.30f, 0.30f, 0.75f)
            }
        } else {
            for (i in speedButtons.indices) speedButtons[i]?.setChecked(c.speed == i)
        }
        if (diploTag != null) updateDiploPanel()
        updateFormationCards()
        actionButton.setText(if (actionMode) "取消进军" else "进军")
    }

    private fun layoutHud() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val topH = 56f
        root.setSize(W, H)
        background.setBounds(0f, 0f, W, H)
        mapImage.setSize(mapImage.width, mapImage.height)
        topBar.setBounds(0f, H - topH - safe[2], W, topH + safe[2])
        unitLayer.setBounds(0f, 0f, W, H)
        backButton.setBounds(safe[0] + 12f, H - safe[2] - 44f, 64f, 32f)
        topLabel.setBounds(safe[0] + 86f, H - safe[2] - 44f, 210f, 32f)
        val statX = safe[0] + 306f
        for (i in 0..2) {
            val icon = statIcons.getOrNull(i)
            icon?.isVisible = started
            icon?.setBounds(statX + i * 142f, H - safe[2] - 39f, 22f, 22f)
            val label = statLabels.getOrNull(i)
            label?.isVisible = started
            label?.setBounds(statX + i * 142f + 27f, H - safe[2] - 44f, 108f, 30f)
        }
        val speedTotal = if (officialSpeed) 260f else 280f
        val speedX = W - safe[1] - 14f - speedTotal
        if (officialSpeed) {
            for (b in speedButtons) b?.isVisible = false
            speedPanelImage?.isVisible = started
            speedPanelImage?.setBounds(speedX, H - safe[2] - 46f, 260f, 38f)
            speedPauseImage?.isVisible = started
            speedPauseImage?.setBounds(speedX + 8f, H - safe[2] - 43f, 54f, 30f)
            for (i in speedPips.indices) {
                speedPips[i].isVisible = started
                speedPips[i].setBounds(speedX + 70f + i * 36f, H - safe[2] - 35f, 28f, 12f)
            }
        } else {
            var sx = speedX
            for (i in speedButtons.indices) {
                val w = if (i == 0) 58f else 40f
                speedButtons[i]?.setBounds(sx, H - safe[2] - 42f, w, 30f)
                speedButtons[i]?.isVisible = started
                sx += w + 4f
            }
            speedPanelImage?.isVisible = false
            speedPauseImage?.isVisible = false
            for (p in speedPips) p.isVisible = false
        }
        recruitButton.setBounds(safe[0] + 12f, safe[3] + 72f, 78f, 36f)
        actionButton.setBounds(safe[0] + 96f, safe[3] + 72f, 104f, 36f)
        zoomOutButton.setBounds(W - safe[1] - 166f, safe[3] + 72f, 40f, 36f)
        zoomInButton.setBounds(W - safe[1] - 122f, safe[3] + 72f, 40f, 36f)
        zoomResetButton.setBounds(W - safe[1] - 78f, safe[3] + 72f, 66f, 36f)
        recruitButton.isVisible = started
        actionButton.isVisible = started
        zoomOutButton.isVisible = true
        zoomInButton.isVisible = true
        zoomResetButton.isVisible = true
        val infoW = (W - safe[0] - safe[1] - 32f).coerceAtMost(540f)
        val infoY = H - safe[2] - 56f - 80f
        infoBg.setBounds(safe[0] + 12f, infoY, infoW, 72f)
        infoLabel.setBounds(safe[0] + 24f, infoY + 8f, infoW - 24f, 60f)
        infoBg.isVisible = started
        infoLabel.isVisible = started
        formationGroup.setBounds(0f, 0f, W, H)
        var cardX = safe[0] + 12f
        for (card in formationCards) {
            val cw = if (card.type == 1) 146f else 112f
            card.card.setBounds(cardX, safe[3] + 6f, cw, 58f)
            card.background.setBounds(0f, 0f, cw, 58f)
            card.badge.setBounds(4f, 13f, 32f, 28f)
            card.nameLabel.setBounds(40f, 32f, cw - 44f, 20f)
            card.countLabel.setBounds(40f, 10f, cw - 44f, 20f)
            cardX += cw + 6f
        }
        formationGroup.isVisible = started && formationCards.isNotEmpty()
        val dpW = 500f
        val dpH = 300f
        val dpx = W - safe[1] - dpW - 24f
        val dpy = H - safe[2] - 70f - dpH
        diploGroup.setBounds(0f, 0f, W, H)
        diploBg.setBounds(dpx, dpy, dpW, dpH)
        diploTitle.setBounds(dpx + 24f, dpy + dpH - 58f, dpW - 48f, 34f)
        diploName.setBounds(dpx + 24f, dpy + dpH - 104f, dpW - 48f, 40f)
        diploInfo.setBounds(dpx + 28f, dpy + 78f, dpW - 56f, 112f)
        declareButton.setBounds(dpx + 36f, dpy + 20f, 180f, 42f)
        diploCloseButton.setBounds(dpx + dpW - 196f, dpy + 20f, 160f, 42f)
        diploGroup.isVisible = diploTag != null && started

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

    /** 用官方地图计数牌 + 步兵图标 + 师数量把州级驻军画在地图上。 */
    private inner class UnitLayer : Actor() {
        private val layout = GlyphLayout()

        override fun draw(batch: Batch, parentAlpha: Float) {
            val c = campaign ?: return
            if (!started) return
            val counter = ui.officialUnitCounter ?: return
            val selectedCounter = ui.officialUnitCounterSelected
            val infantry = ui.officialUnitInfantry
            val drawAll = mapImage.width > stage.viewport.worldWidth * 1.6f
            val br = batch.color.r
            val bg = batch.color.g
            val bb = batch.color.b
            val ba = batch.color.a
            val viewW = stage.viewport.worldWidth
            val viewH = stage.viewport.worldHeight
            val font = fonts.tiny
            val fr = font.color.r
            val fg = font.color.g
            val fb = font.color.b
            val fa = font.color.a
            for ((sid, owner) in c.owners) {
                if (owner.isEmpty()) continue
                val army = c.armyOf(sid)
                if (army <= 0) continue
                if (!drawAll && owner != c.playerTag && sid != selectedState && army < 3) continue
                val uv = world.centers[sid] ?: continue
                val sx = mapImage.x + uv[0] * mapImage.width
                val sy = mapImage.y + uv[1] * mapImage.height
                if (sx < 0f || sx > viewW || sy < 0f || sy > viewH) continue
                val w = 46f
                val h = 16f
                val x = sx - w / 2f
                val y = sy - h / 2f
                if (sid == selectedState && selectedCounter != null) {
                    batch.color.set(1f, 1f, 1f, parentAlpha)
                    selectedCounter.draw(batch, x - 8f, y - 4f, w + 16f, h + 8f)
                }
                val color = world.countries[owner]?.color ?: 0x909090
                val cr = ((color ushr 16) and 0xFF) / 255f
                val cg = ((color ushr 8) and 0xFF) / 255f
                val cb = (color and 0xFF) / 255f
                batch.color.set(cr, cg, cb, parentAlpha)
                counter.draw(batch, x, y, w, h)
                batch.color.set(1f, 1f, 1f, parentAlpha)
                infantry?.draw(batch, x + 2f, y + 4f, 20f, 8f)
                val text = army.toString()
                layout.setText(font, text)
                font.color.set(1f, 0.95f, 0.78f, parentAlpha)
                font.draw(batch, layout, x + w - layout.width - 3f, y + h - 4f)
            }
            font.color.set(fr, fg, fb, fa)
            batch.color.set(br, bg, bb, ba)
        }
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
