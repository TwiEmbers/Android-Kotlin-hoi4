package com.honggezinezi.hoi4.screens

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.honggezinezi.hoi4.Hoi4Game
import com.honggezinezi.hoi4.SafeArea
import com.honggezinezi.hoi4.game.GameEngine
import com.honggezinezi.hoi4.game.Content
import com.honggezinezi.hoi4.game.Country
import com.honggezinezi.hoi4.game.EventDef
import com.honggezinezi.hoi4.game.Glossary
import com.honggezinezi.hoi4.game.Hoi4Library
import com.honggezinezi.hoi4.game.UnitType
import com.honggezinezi.hoi4.game.pointInProvince
import com.honggezinezi.hoi4.render.MapRenderer
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max

class GameScreen(private val game: Hoi4Game, private val autoLoad: Boolean = false) : ScreenAdapter() {
    private val engine = GameEngine()
    private val ui = game.ui
    private val fonts = game.fonts

    // UI 与地图都使用 ExtendViewport：屏幕多出来的部分由世界坐标填充，不再出现黑边。
    private val stage = Stage(ExtendViewport(1280f, 720f))
    private val mapCamera = OrthographicCamera()
    private val mapViewport = ExtendViewport(1280f, 720f, mapCamera)
    private val mapRenderer = MapRenderer(fonts, ui, engine.provinces)

    private var selectedProvince: Int? = engine.player.capitalProvinceId
    private var fitZoom = 1f
    private var lastSafeKey = ""
    private var showRightPanel = false
    private lateinit var rightToggle: TextButton
    private lateinit var zoomOutButton: TextButton
    private lateinit var zoomInButton: TextButton
    private lateinit var zoomResetButton: TextButton
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f

    private lateinit var topBar: Image
    private lateinit var topAccent: Image
    private lateinit var flagImage: Image
    private lateinit var provinceFlag: Image
    private lateinit var bottomPanel: Image
    private lateinit var bottomAccent: Image
    private lateinit var rightPanel: Image
    private lateinit var rightAccent: Image
    private lateinit var rightTitle: Label
    private lateinit var rightCrest: Image
    private lateinit var helpLabel: Label
    private lateinit var objectiveLabel: Label
    private val rightButtons = mutableListOf<TextButton>()

    private lateinit var countryLabel: Label
    private lateinit var dateLabel: Label
    private lateinit var statsLabel: Label
    private val statIcons = mutableListOf<Image>()
    private val statValues = mutableListOf<Label>()
    private var officialStats = false
    private lateinit var provinceLabel: Label
    private lateinit var provinceDetails: Label
    private lateinit var provinceUnits: Label
    private lateinit var logLabel: Label
    private lateinit var queueLabel: Label
    private lateinit var gameOverPanel: Image
    private lateinit var gameOverLabel: Label

    // 国策 / 科研弹层
    private val devLayer = Group()
    private lateinit var devBackdrop: Image
    private lateinit var devPanel: Image
    private lateinit var devTitle: Label
    private lateinit var devCrest: Image
    private lateinit var devSummary: Label
    private lateinit var devHint: Label
    private lateinit var devTabFocus: TextButton
    private lateinit var devTabTech: TextButton
    private lateinit var devTabMilitary: TextButton
    private lateinit var devTabDiplo: TextButton
    private lateinit var devTabArmy: TextButton
    private lateinit var devTabPolitics: TextButton
    private lateinit var devTabGlossary: TextButton
    private lateinit var devTabEconomy: TextButton
    private lateinit var devTabAir: TextButton
    private lateinit var devTabNavy: TextButton
    private lateinit var glossPrev: TextButton
    private lateinit var glossNext: TextButton
    private lateinit var focusPrev: TextButton
    private lateinit var focusNext: TextButton
    private var focusPage = 0
    private var glossaryPage = 0
    private var glossarySelected: String? = null
    private lateinit var devClose: TextButton
    private lateinit var diploPrev: TextButton
    private lateinit var diploNext: TextButton
    private lateinit var diploImprove: TextButton
    private lateinit var diploInvite: TextButton
    private lateinit var diploWar: TextButton
    private lateinit var diploJustify: TextButton
    private lateinit var diploGuarantee: TextButton
    private lateinit var diploVolunteer: TextButton
    private lateinit var diploLendLease: TextButton
    private lateinit var diploIntel: TextButton
    private lateinit var diploHint: Label
    private var diploPage = 0
    private var diploSelected: String? = null
    private val diploRowTags = mutableListOf<String?>()
    private lateinit var armyNew: TextButton
    private lateinit var armyAssign: TextButton
    private lateinit var armyPlan: TextButton
    private lateinit var armyTrain: TextButton
    private lateinit var armyHint: Label
    private lateinit var airDeploy: TextButton
    private lateinit var airMission: TextButton
    private lateinit var airHint: Label
    private lateinit var navyDeploy: TextButton
    private lateinit var navyMission: TextButton
    private lateinit var navyHint: Label
    private var airRegionSelected = -1
    private var navyZoneSelected = -1
    private var activeArmyId = 0
    private var lastBattleCount = 0
    private var devOpen = false
    private var devTab = 0
    private var devRefreshTimer = 0f
    private class DevRow(val name: Label, val detail: Label, val button: TextButton)
    private val devRows = mutableListOf<DevRow>()

    // 事件弹层
    private val eventLayer = Group()
    private lateinit var eventBackdrop: Image
    private lateinit var eventPanel: Image
    private lateinit var eventTitle: Label
    private lateinit var eventBody: Label
    private val eventOptionButtons = mutableListOf<TextButton>()
    private var shownEventId: String? = null
    private var shownPeaceTag: String? = null
    private var eventMode = 0

    // 新手指南弹层
    private val helpLayer = Group()
    private lateinit var helpBackdrop: Image
    private lateinit var helpPanel: Image
    private lateinit var helpTitle: Label
    private lateinit var helpBody: Label
    private lateinit var helpPrev: TextButton
    private lateinit var helpNext: TextButton
    private lateinit var helpClose: TextButton
    private var helpPage = 0
    private var helpOpen = false
    private val helpPages = listOf(
        "基本操作" to
            "1. 点选自己的省份，再点目标省份即可行军；进入敌国省份会自动开战。\n" +
            "2. 单指拖动地图，双指缩放；顶栏可调速度，暂停后可以慢慢规划。\n" +
            "3. 右侧按钮：训练师团、建造工厂、宣战/停战，以及「国策与科研」大弹层。\n" +
            "4. 大弹层有10个分页：国策、科研、军工、外交、编队、政治、图鉴、经济、空军、海军。\n" +
            "5. 选中省份后，底栏显示地形、胜利点、战斗宽度上限、补给和抵抗度。",
        "政治、经济与国策" to
            "• 政治点(PP)由稳定度决定每日增长，用于决议、宣战、贸易、保障独立、情报等。\n" +
            "• 稳定度影响PP增长和产出；战争支持度影响训练速度与投降阈值。民主国家每4年选举。\n" +
            "• 「政治」页可提升稳定/战争支持、宣传执政党、升级兵役/经济法案。\n" +
            "• 「经济」页管理六种资源与贸易；资源短缺会降低装备产出。\n" +
            "• 国策与科研提供长期加成；德国历史国策会依次推进莱茵兰、德奥合并、苏台德、但泽。",
        "陆军、将领与补给" to
            "• 「军工」页可训练4种师模板：步兵师(12宽)、七步二炮(20宽)、装甲师(20宽)、四十宽主力师(40宽)。\n" +
            "• 每场战斗只能容纳不超过地形宽度上限的师，超出的师作为预备队。\n" +
            "• 「编队」页建立集团军：任命将领(攻/防/计划/后勤)、授勋升级、切换作战计划(驻防/进攻线/突进)。\n" +
            "• 断补给或被包围会降低组织度并造成损耗；占领区需要驻军镇压抵抗。\n" +
            "• 战斗结果取决于组织度、兵力、地形、宽度、制空权和将领。",
        "空军与海军" to
            "• 空军按5个空域部署；任务：制空(战斗机抢制空)、近距支援(+25%对地火力)、战略轰炸(每日伤敌装备建设)。\n" +
            "• 海军按3个海域部署；任务：巡逻制海、护航抵消破交、破交每日伤敌装备建设。\n" +
            "• 跨海/登陆要求该海域己方战舰≥1且多于所有敌舰。\n" +
            "• 新造的飞机/战舰会加入当前部署区域；记得在空军/海军分页重新部署并设置任务。",
        "外交、事件与和平会议" to
            "• 外交页：改善关系、邀请入阵营、宣战、正当化战争目标(25政治，之后宣战免政治点)、保障独立、派遣志愿军、租借装备、情报渗透。\n" +
            "• 保障独立：受保障国被攻击时你会自动参战；1939年英法会保障波兰。\n" +
            "• 历史事件按日期触发：慕尼黑、苏德条约、但泽、冬季战争、巴巴罗萨、珍珠港等。\n" +
            "• 亲手打赢敌国后弹出和平会议：吞并可获得领土，傀儡可让战败国加入你的阵营。\n" +
            "• 抵抗与情报：驻军镇压占领区抵抗；情报网络提升镇压并给予对目标作战加成。",
        "图鉴与黑话怎么用" to
            "• 大弹层「图鉴」分页内置60多条术语解释，覆盖政治/经济/军事/外交/空军/海军/历史梗。\n" +
            "• 常见黑话：民工/军工(民用/军用工厂)、七步二炮/40宽(师编制与战斗宽度)、包饺子(合围断补给)、画线平推(作战计划)、静坐战(马奇诺对峙)、大清洗/巴巴罗萨/敦刻尔克等历史梗。\n" +
            "• 遇到不懂的词先查图鉴，再结合对应分页实际操作：例如造出七步二炮、把空军拉到目标空域设近距支援。\n" +
            "• 祝将军武运昌隆！"
    )

    // 原版资料库弹层
    private val libraryLayer = Group()
    private lateinit var libraryBackdrop: Image
    private lateinit var libraryPanel: Image
    private lateinit var libraryTitle: Label
    private lateinit var libTabEvent: TextButton
    private lateinit var libTabFocus: TextButton
    private lateinit var libTabDecision: TextButton
    private lateinit var libSearch: TextField
    private lateinit var libCount: Label
    private lateinit var libPrev: TextButton
    private lateinit var libNext: TextButton
    private val libRowButtons = mutableListOf<TextButton>()
    private lateinit var libDetailTitle: Label
    private lateinit var libDetailBody: Label
    private lateinit var libDetailPrev: TextButton
    private lateinit var libDetailNext: TextButton
    private lateinit var libBack: TextButton
    private lateinit var libClose: TextButton
    private var libOpen = false
    private var libDetail = false
    private var libTab = 0
    private var libPage = 0
    private var libQuery = ""
    private var libDetailPage = 0
    private var libEntries: List<LibEntry> = emptyList()
    private var libFiltered: List<LibEntry> = emptyList()
    private var libDetailChunks: List<String> = emptyList()
    private var focusNameCache: Map<String, String>? = null

    private class LibEntry(
        val id: String,
        val title: String,
        val body: String,
        val search: String
    )

    private val speedButtons = arrayOfNulls<TextButton>(6)
    private val speedPips = mutableListOf<Image>()
    private var speedPanelImage: Image? = null
    private var speedPauseImage: Image? = null
    private var officialSpeed = false
    private var resumeSpeed = 1
    private val pointers = LinkedHashMap<Int, Vector2>()
    private var dragging = false
    private var multiTouch = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L

    init {
        buildHud()
        if (autoLoad) engine.loadGame()
    }

    // ---------------------------------------------------------------- HUD

    private fun addImage(x: Float, y: Float, w: Float, h: Float, color: Color): Image {
        val image = Image(ui.drawable(color))
        image.setBounds(x, y, w, h)
        stage.addActor(image)
        return image
    }

    private fun addDrawableImage(x: Float, y: Float, w: Float, h: Float, drawable: Drawable): Image {
        val image = Image(drawable)
        image.setBounds(x, y, w, h)
        stage.addActor(image)
        return image
    }

    private fun addLabel(
        text: String,
        style: Label.LabelStyle,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        align: Int = Align.left
    ): Label {
        val label = Label(text, style)
        label.setAlignment(align)
        label.setBounds(x, y, w, h)
        stage.addActor(label)
        return label
    }

    private fun addButton(
        text: String,
        style: TextButton.TextButtonStyle,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        onClick: () -> Unit
    ): TextButton {
        val button = TextButton(text, style)
        button.setBounds(x, y, w, h)
        button.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                onClick()
            }
        })
        stage.addActor(button)
        return button
    }

    private fun buildHud() {
        // 顶栏
        topBar = addDrawableImage(0f, 0f, 1f, 1f, ui.officialTopbarDrawable ?: ui.topBarNine)
        topAccent = addImage(0f, 0f, 1f, 2f, ui.accent)
        val flag = engine.player.color
        flagImage = addDrawableImage(
            0f, 0f, 34f, 21f,
            ui.flagDrawable(engine.playerTag) ?: ui.drawable(Color(flag.r, flag.g, flag.b, 1f))
        )
        countryLabel = addLabel(engine.player.name, ui.labelStyle(fonts.ui, ui.text), 0f, 0f, 110f, 32f)
        dateLabel = addLabel("", ui.labelStyle(fonts.small, ui.text), 0f, 0f, 210f, 28f)
        statsLabel = addLabel("", ui.labelStyle(fonts.tiny, ui.text), 0f, 0f, 580f, 28f)
        if (ui.officialStatTextures.size == 7) {
            for (texture in ui.officialStatTextures) {
                val icon = addDrawableImage(
                    0f, 0f, 18f, 18f, TextureRegionDrawable(TextureRegion(texture))
                )
                icon.isVisible = false
                statIcons.add(icon)
                val value = addLabel("", ui.labelStyle(fonts.tiny, ui.text), 0f, 0f, 40f, 28f)
                value.isVisible = false
                statValues.add(value)
            }
        }

        val speedLabels = listOf("暂停", "1", "2", "3", "4", "5")
        for (i in speedLabels.indices) {
            speedButtons[i] = addButton(speedLabels[i], ui.tinyButton, 0f, 0f, 42f, 36f) {
                engine.speed = i
                if (i > 0) resumeSpeed = i
            }
        }
        val speedPanelDrawable = ui.officialSpeedPanelDrawable
        val speedPlayDrawable = ui.officialSpeedPlayDrawable
        val speedPauseDrawable = ui.officialSpeedPauseDrawable
        val speedPipDrawable = ui.officialSpeedPipDrawable
        if (speedPanelDrawable != null && speedPlayDrawable != null &&
            speedPauseDrawable != null && speedPipDrawable != null
        ) {
            officialSpeed = true
            speedPanelImage = addDrawableImage(0f, 0f, 260f, 36f, speedPanelDrawable).apply {
                isVisible = false
            }
            speedPauseImage = addDrawableImage(0f, 0f, 54f, 30f, speedPlayDrawable).apply {
                isVisible = false
            }
            speedPauseImage?.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    togglePause()
                }
            })
            for (i in 1..5) {
                val pip = addDrawableImage(0f, 0f, 28f, 12f, speedPipDrawable)
                pip.isVisible = false
                val targetSpeed = i
                pip.addListener(object : ClickListener() {
                    override fun clicked(event: InputEvent?, x: Float, y: Float) {
                        game.sounds.play("click")
                        engine.speed = targetSpeed
                        resumeSpeed = targetSpeed
                    }
                })
                speedPips.add(pip)
            }
        }

        // 右侧指令面板
        rightPanel = addDrawableImage(0f, 0f, 240f, 1f, ui.panelNine)
        rightAccent = addImage(0f, 0f, 2f, 1f, ui.accent)
        rightTitle = addLabel("国家指令", ui.labelStyle(fonts.small, ui.accent), 0f, 0f, 220f, 28f)
        rightCrest = addDrawableImage(0f, 0f, 28f, 28f, ui.crest)

        fun action(text: String, onClick: () -> Unit) {
            rightButtons.add(addButton(text, ui.tinyButton, 0f, 0f, 220f, 38f, onClick))
        }
        action("步兵师 3000人 150装") { engine.trainDivision(engine.playerTag, UnitType.INF) }
        action("装甲师 2500人 500装") { engine.trainDivision(engine.playerTag, UnitType.ARMOR) }
        action("建造军用工厂 150建设") { engine.buildFactory(engine.playerTag, true) }
        action("建造民用工厂 150建设") { engine.buildFactory(engine.playerTag, false) }
        action("宣战 50政治") {
            val id = selectedProvince
            if (id == null) {
                engine.log("请先选中一个外国省份，再按宣战。")
            } else {
                val target = engine.provinces[id].controller
                if (target == engine.playerTag) {
                    engine.log("请先选中一个外国省份，再按宣战。")
                } else {
                    if (engine.playerDeclareWar(target)) game.sounds.play("war")
                }
            }
        }
        action("停战 80政治") {
            val id = selectedProvince
            if (id == null) {
                engine.log("请先选中一个交战国省份，再按停战。")
            } else {
                val target = engine.provinces[id].controller
                if (!engine.atWar(engine.playerTag, target)) {
                    engine.log("当前没有与该国交战。")
                } else {
                    engine.playerMakePeace(target)
                }
            }
        }
        action("国策与科研") { openDevPanel() }
        action("新手指南") { openHelp() }
        action("原版资料库") { openLibrary() }
        action("保存进度") { engine.saveGame() }
        action("读取进度") { engine.loadGame() }
        action("返回主菜单") {
            Gdx.app.postRunnable {
                game.setScreen(MainMenuScreen(game))
                dispose()
            }
        }

        queueLabel = addLabel("", ui.labelStyle(fonts.tiny, ui.accent), 0f, 0f, 220f, 26f)
        objectiveLabel = addLabel(
            "目标\n攻占敌国首都，扩张版图。",
            ui.labelStyle(fonts.tiny, ui.muted),
            0f, 0f, 220f, 60f, Align.topLeft
        ).apply { setWrap(true) }
        helpLabel = addLabel(
            "操作\n点自己省份，再点目标省份\n单指拖动，双指缩放",
            ui.labelStyle(fonts.tiny, ui.muted),
            0f, 0f, 220f, 76f, Align.topLeft
        ).apply { setWrap(true) }

        rightToggle = addButton("指令", ui.tinyButton, 0f, 0f, 64f, 32f) {
            toggleRightPanel()
        }
        zoomOutButton = addButton("-", ui.tinyButton, 0f, 0f, 42f, 36f) {
            zoomAt(stage.viewport.worldWidth / 2f, stage.viewport.worldHeight / 2f, 0.8f)
        }
        zoomInButton = addButton("+", ui.tinyButton, 0f, 0f, 42f, 36f) {
            zoomAt(stage.viewport.worldWidth / 2f, stage.viewport.worldHeight / 2f, 1.25f)
        }
        zoomResetButton = addButton("复位", ui.tinyButton, 0f, 0f, 64f, 36f) {
            fitMapToVisibleArea()
        }

        // 底栏
        bottomPanel = addDrawableImage(0f, 0f, 1f, 1f, ui.officialBottomBarDrawable ?: ui.bottomBarNine)
        bottomAccent = addImage(0f, 0f, 1f, 2f, ui.accent)
        provinceFlag = addDrawableImage(
            0f, 0f, 34f, 21f,
            ui.flagDrawable(engine.playerTag) ?: ui.drawable(Color(flag.r, flag.g, flag.b, 1f))
        )
        provinceLabel = addLabel("", ui.labelStyle(fonts.ui, ui.accent), 0f, 0f, 340f, 34f).apply {
            setEllipsis(true)
        }
        provinceDetails = addLabel("", ui.labelStyle(fonts.small, ui.text), 0f, 0f, 700f, 26f)
        provinceUnits = addLabel("", ui.labelStyle(fonts.tiny, ui.muted), 0f, 0f, 700f, 24f)
        logLabel = addLabel("", ui.labelStyle(fonts.small, ui.good), 0f, 0f, 668f, 34f).apply {
            setEllipsis(true)
        }

        // 战败遮罩（默认隐藏）
        gameOverPanel = addDrawableImage(0f, 0f, 520f, 150f, ui.panelModalNine)
        gameOverLabel = addLabel("", ui.labelStyle(fonts.title, ui.bad), 0f, 0f, 520f, 150f, Align.center)
        gameOverPanel.isVisible = false
        gameOverLabel.isVisible = false
        buildDevLayer()
        buildEventLayer()
        buildHelpLayer()
        buildLibraryLayer()
        layoutHud()
    }

    private fun buildDevLayer() {
        devBackdrop = Image(ui.drawable(Color(0f, 0f, 0f, 0.55f))).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        devLayer.addActor(devBackdrop)
        devPanel = Image(ui.panelModalNine).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        devLayer.addActor(devPanel)
        devCrest = Image(ui.crest)
        devLayer.addActor(devCrest)
        devTitle = Label("国家发展", ui.labelStyle(fonts.ui, ui.accent))
        devLayer.addActor(devTitle)
        devSummary = Label("", ui.labelStyle(fonts.tiny, ui.text))
        devLayer.addActor(devSummary)
        devHint = Label(
            "国策同时只能进行一项；科研最多同时进行两项；军工消耗装备或建设点生产。",
            ui.labelStyle(fonts.tiny, ui.muted)
        ).apply { setWrap(true) }
        devLayer.addActor(devHint)
        devTabFocus = TextButton("国策", ui.tinyButton)
        devTabFocus.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 0
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabFocus)
        devTabTech = TextButton("科研", ui.tinyButton)
        devTabTech.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 1
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabTech)
        devTabMilitary = TextButton("军工", ui.tinyButton)
        devTabMilitary.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 2
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabMilitary)
        devTabDiplo = TextButton("外交", ui.tinyButton)
        devTabDiplo.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 3
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabDiplo)
        devTabArmy = TextButton("编队", ui.tinyButton)
        devTabArmy.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 4
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabArmy)
        devTabPolitics = TextButton("政治", ui.tinyButton)
        devTabPolitics.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 5
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabPolitics)
        devTabGlossary = TextButton("图鉴", ui.tinyButton)
        devTabGlossary.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 6
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabGlossary)
        devTabEconomy = TextButton("经济", ui.tinyButton)
        devTabEconomy.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 7
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabEconomy)
        devTabAir = TextButton("空军", ui.tinyButton)
        devTabAir.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 8
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabAir)
        devTabNavy = TextButton("海军", ui.tinyButton)
        devTabNavy.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                devTab = 9
                refreshDevPanel()
            }
        })
        devLayer.addActor(devTabNavy)
        devClose = TextButton("关闭", ui.tinyButton)
        devClose.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                closeDevPanel()
            }
        })
        devLayer.addActor(devClose)

        fun devAction(text: String, onClick: () -> Unit): TextButton {
            val button = TextButton(text, ui.tinyButton)
            button.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    onClick()
                }
            })
            devLayer.addActor(button)
            return button
        }
        diploPrev = devAction("上页") {
            if (diploPage > 0) {
                diploPage--
                refreshDevPanel()
            }
        }
        diploNext = devAction("下页") {
            diploPage++
            refreshDevPanel()
        }
        diploImprove = devAction("改善关系 15政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerImproveRelations(tag)
                refreshDevPanel()
            }
        }
        glossPrev = devAction("上页") {
            if (glossaryPage > 0) {
                glossaryPage--
                refreshDevPanel()
            }
        }
        glossNext = devAction("下页") {
            glossaryPage++
            refreshDevPanel()
        }
        focusPrev = devAction("上页") {
            if (focusPage > 0) {
                focusPage--
                refreshDevPanel()
            }
        }
        focusNext = devAction("下页") {
            focusPage++
            refreshDevPanel()
        }
        diploInvite = devAction("邀请入阵营 30政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerInviteToFaction(tag)
                refreshDevPanel()
            }
        }
        diploWar = devAction("宣战 50政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerDeclareWar(tag)
                refreshDevPanel()
            }
        }
        diploJustify = devAction("正当化 25政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerJustifyWarGoal(tag)
                refreshDevPanel()
            }
        }
        diploGuarantee = devAction("保障独立 25政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerGuarantee(tag)
                refreshDevPanel()
            }
        }
        diploVolunteer = devAction("派遣志愿军 20政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerSendVolunteers(tag)
                refreshDevPanel()
            }
        }
        diploLendLease = devAction("租借100装 15政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerLendLease(tag)
                refreshDevPanel()
            }
        }
        diploIntel = devAction("情报渗透 20政治") {
            val tag = diploSelected
            if (tag != null) {
                engine.playerIntelOperation(tag)
                refreshDevPanel()
            }
        }
        diploHint = Label("", ui.labelStyle(fonts.tiny, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        devLayer.addActor(diploHint)
        armyNew = devAction("新建集团军") {
            engine.createArmy(engine.playerTag)
            refreshDevPanel()
        }
        armyAssign = devAction("编入选中省份") {
            val pid = selectedProvince
            if (pid != null) engine.assignProvinceToArmy(engine.playerTag, activeArmyId, pid)
            refreshDevPanel()
        }
        armyPlan = devAction("自动进攻") {
            if (activeArmyId != 0) engine.cycleArmyPlan(engine.playerTag, activeArmyId)
            refreshDevPanel()
        }
        armyTrain = devAction("将领授勋 25政治") {
            if (activeArmyId != 0) engine.trainArmyGeneral(engine.playerTag, activeArmyId)
            refreshDevPanel()
        }
        armyHint = Label("", ui.labelStyle(fonts.tiny, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        devLayer.addActor(armyHint)
        airDeploy = devAction("空军部署到选中空域") {
            if (airRegionSelected in Content.airRegionNames.indices) {
                engine.deployAllAir(engine.playerTag, airRegionSelected)
                refreshDevPanel()
            }
        }
        airMission = devAction("空军任务：制空") {
            if (airRegionSelected in Content.airRegionNames.indices) {
                engine.cycleAirMission(engine.playerTag, airRegionSelected)
                refreshDevPanel()
            }
        }
        airHint = Label("", ui.labelStyle(fonts.tiny, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        devLayer.addActor(airHint)
        navyDeploy = devAction("舰队部署到选中海域") {
            if (navyZoneSelected in Content.navalZoneNames.indices) {
                engine.deployAllNavy(engine.playerTag, navyZoneSelected)
                refreshDevPanel()
            }
        }
        navyMission = devAction("舰队任务：巡逻") {
            if (navyZoneSelected in Content.navalZoneNames.indices) {
                engine.cycleNavalMission(engine.playerTag, navyZoneSelected)
                refreshDevPanel()
            }
        }
        navyHint = Label("", ui.labelStyle(fonts.tiny, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        devLayer.addActor(navyHint)

        val rowCount = 9
        for (i in 0 until rowCount) {
            val name = Label("", ui.labelStyle(fonts.small, ui.text))
            val detail = Label("", ui.labelStyle(fonts.tiny, ui.muted))
            val button = TextButton("开始", ui.tinyButton)
            val index = i
            button.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    when (devTab) {
                        0 -> {
                            val id = Content.focuses.getOrNull(
                                focusPage * devRows.size + index
                            )?.id ?: return
                            engine.startFocus(engine.playerTag, id)
                        }
                        1 -> {
                            val id = Content.techs.getOrNull(index)?.id ?: return
                            engine.startResearch(engine.playerTag, id)
                        }
                        2 -> when (index) {
                            in 0..3 -> engine.trainDivisionByTemplate(
                                engine.playerTag, Content.templates[index].id
                            )
                            4 -> engine.buildAircraft(engine.playerTag, true)
                            5 -> engine.buildAircraft(engine.playerTag, false)
                            6 -> engine.buildWarship(engine.playerTag)
                            else -> return
                        }
                        else -> {
                            when (devTab) {
                                3 -> diploSelected = diploRowTags.getOrNull(index)
                                4 -> {
                                    if (index == 0) {
                                        activeArmyId = 0
                                    } else if (engine.player.armies.any { it.id == index }) {
                                        activeArmyId = index
                                    } else {
                                        return
                                    }
                                }
                                5 -> when (index) {
                                    4 -> engine.decisionImproveStability(engine.playerTag)
                                    5 -> engine.decisionWarPropaganda(engine.playerTag)
                                    6 -> engine.upgradeConscriptionLaw(engine.playerTag)
                                    7 -> engine.upgradeEconomyLaw(engine.playerTag)
                                    8 -> engine.promoteRulingParty(engine.playerTag)
                                    else -> return
                                }
                                6 -> {
                                    val entry = Glossary.entries.getOrNull(
                                        glossaryPage * devRows.size + index
                                    ) ?: return
                                    glossarySelected = entry.id
                                }
                                7 -> when (index) {
                                    in 0..5 -> engine.tradeImport(
                                        engine.playerTag, Content.resourceIds[index]
                                    )
                                    6 -> engine.cancelLastTrade(engine.playerTag)
                                    else -> return
                                }
                                8 -> {
                                    if (index !in Content.airRegionNames.indices) return
                                    airRegionSelected = index
                                }
                                9 -> {
                                    if (index !in Content.navalZoneNames.indices) return
                                    navyZoneSelected = index
                                }
                                else -> return
                            }
                        }
                    }
                    refreshDevPanel()
                }
            })
            devLayer.addActor(name)
            devLayer.addActor(detail)
            devLayer.addActor(button)
            devRows.add(DevRow(name, detail, button))
        }
        devLayer.isVisible = false
        stage.addActor(devLayer)
    }

    private fun buildEventLayer() {
        eventBackdrop = Image(ui.drawable(Color(0f, 0f, 0f, 0.60f))).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        eventLayer.addActor(eventBackdrop)
        eventPanel = Image(ui.panelModalNine).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        eventLayer.addActor(eventPanel)
        eventTitle = Label("", ui.labelStyle(fonts.title, ui.accent))
        eventLayer.addActor(eventTitle)
        eventBody = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        eventLayer.addActor(eventBody)
        for (i in 0 until 3) {
            val button = TextButton("", ui.tinyButton)
            val index = i
            button.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    game.sounds.play("click")
                    if (eventMode == 0) engine.resolveEvent(index) else engine.resolvePeace(index)
                    shownEventId = null
                    shownPeaceTag = null
                    eventLayer.isVisible = false
                }
            })
            eventOptionButtons.add(button)
            eventLayer.addActor(button)
        }
        eventLayer.isVisible = false
        stage.addActor(eventLayer)
    }

    private fun buildHelpLayer() {
        helpBackdrop = Image(ui.drawable(Color(0f, 0f, 0f, 0.66f))).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        helpLayer.addActor(helpBackdrop)
        helpPanel = Image(ui.panelModalNine).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        helpLayer.addActor(helpPanel)
        helpTitle = Label("", ui.labelStyle(fonts.title, ui.accent))
        helpLayer.addActor(helpTitle)
        helpBody = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        helpLayer.addActor(helpBody)
        helpPrev = TextButton("上一页", ui.tinyButton)
        helpPrev.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                if (helpPage > 0) {
                    helpPage--
                    refreshHelp()
                }
            }
        })
        helpLayer.addActor(helpPrev)
        helpNext = TextButton("下一页", ui.tinyButton)
        helpNext.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                if (helpPage < helpPages.size - 1) {
                    helpPage++
                    refreshHelp()
                }
            }
        })
        helpLayer.addActor(helpNext)
        helpClose = TextButton("关闭", ui.tinyButton)
        helpClose.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                closeHelp()
            }
        })
        helpLayer.addActor(helpClose)
        helpLayer.isVisible = false
        stage.addActor(helpLayer)
    }

    private fun openHelp() {
        if (engine.gameOver) return
        if (engine.pendingEvent != null || engine.pendingPeaceTag != null) {
            engine.log("请先处理当前事件。")
            return
        }
        if (devOpen) closeDevPanel()
        helpPage = 0
        engine.speed = 0
        helpOpen = true
        refreshHelp()
        helpLayer.isVisible = true
        helpLayer.toFront()
        game.sounds.play("click")
    }

    private fun refreshHelp() {
        val page = helpPages[helpPage.coerceIn(0, helpPages.size - 1)]
        helpTitle.setText("新手指南 ${helpPage + 1}/${helpPages.size}：${page.first}")
        helpBody.setText(page.second)
        helpPrev.setDisabled(helpPage <= 0)
        helpNext.setDisabled(helpPage >= helpPages.size - 1)
    }

    private fun closeHelp() {
        helpOpen = false
        helpLayer.isVisible = false
    }

    private fun buildLibraryLayer() {
        libraryBackdrop = Image(ui.drawable(Color(0f, 0f, 0f, 0.72f))).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        libraryLayer.addActor(libraryBackdrop)
        libraryPanel = Image(ui.panelModalNine).apply {
            touchable = Touchable.enabled
            addListener(object : ClickListener() {})
        }
        libraryLayer.addActor(libraryPanel)
        libraryTitle = Label("原版资料库", ui.labelStyle(fonts.ui, ui.accent))
        libraryLayer.addActor(libraryTitle)
        libTabEvent = TextButton("事件", ui.tinyButton)
        libTabEvent.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                switchLibraryTab(0)
            }
        })
        libraryLayer.addActor(libTabEvent)
        libTabFocus = TextButton("国策", ui.tinyButton)
        libTabFocus.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                switchLibraryTab(1)
            }
        })
        libraryLayer.addActor(libTabFocus)
        libTabDecision = TextButton("决议", ui.tinyButton)
        libTabDecision.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                switchLibraryTab(2)
            }
        })
        libraryLayer.addActor(libTabDecision)
        libSearch = TextField("", ui.textFieldStyle)
        libSearch.messageText = "搜索标题、正文、标签或来源"
        libSearch.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (libOpen && !libDetail) {
                    libQuery = libSearch.text.trim()
                    libPage = 0
                    refreshLibraryList()
                }
            }
        })
        libraryLayer.addActor(libSearch)
        libCount = Label("", ui.labelStyle(fonts.tiny, ui.muted))
        libraryLayer.addActor(libCount)
        libPrev = TextButton("上页", ui.tinyButton)
        libPrev.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                if (libPage > 0) {
                    libPage--
                    refreshLibraryList()
                }
            }
        })
        libraryLayer.addActor(libPrev)
        libNext = TextButton("下页", ui.tinyButton)
        libNext.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                libPage++
                refreshLibraryList()
            }
        })
        libraryLayer.addActor(libNext)
        for (i in 0 until 7) {
            val button = TextButton("", ui.tinyButton)
            val index = i
            button.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    val entry = libFiltered.getOrNull(libPage * libRowButtons.size + index) ?: return
                    game.sounds.play("click")
                    showLibraryDetail(entry)
                }
            })
            libRowButtons.add(button)
            libraryLayer.addActor(button)
        }
        libDetailTitle = Label("", ui.labelStyle(fonts.ui, ui.accent)).apply { setEllipsis(true) }
        libraryLayer.addActor(libDetailTitle)
        libDetailBody = Label("", ui.labelStyle(fonts.small, ui.text)).apply {
            setWrap(true)
            setAlignment(Align.topLeft)
        }
        libraryLayer.addActor(libDetailBody)
        libDetailPrev = TextButton("上一段", ui.tinyButton)
        libDetailPrev.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                if (libDetailPage > 0) {
                    libDetailPage--
                    refreshLibraryDetail()
                }
            }
        })
        libraryLayer.addActor(libDetailPrev)
        libDetailNext = TextButton("下一段", ui.tinyButton)
        libDetailNext.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                if (libDetailPage < libDetailChunks.size - 1) {
                    libDetailPage++
                    refreshLibraryDetail()
                }
            }
        })
        libraryLayer.addActor(libDetailNext)
        libBack = TextButton("返回列表", ui.tinyButton)
        libBack.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                libDetail = false
                refreshLibraryList()
            }
        })
        libraryLayer.addActor(libBack)
        libClose = TextButton("关闭", ui.tinyButton)
        libClose.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                game.sounds.play("click")
                closeLibrary()
            }
        })
        libraryLayer.addActor(libClose)
        libraryLayer.isVisible = false
        stage.addActor(libraryLayer)
    }

    private fun openLibrary() {
        if (engine.gameOver) return
        if (engine.pendingEvent != null || engine.pendingPeaceTag != null) {
            engine.log("请先处理当前事件。")
            return
        }
        if (devOpen) closeDevPanel()
        if (helpOpen) closeHelp()
        engine.speed = 0
        libOpen = true
        libDetail = false
        libTab = 0
        libPage = 0
        libQuery = ""
        libEntries = loadLibraryEntries(0)
        libSearch.setText("")
        refreshLibraryList()
        libraryLayer.isVisible = true
        libraryLayer.toFront()
        game.sounds.play("click")
    }

    private fun closeLibrary() {
        libOpen = false
        libDetail = false
        libraryLayer.isVisible = false
        Gdx.input.setOnscreenKeyboardVisible(false)
    }

    private fun switchLibraryTab(tab: Int) {
        libTab = tab
        libDetail = false
        libPage = 0
        libQuery = ""
        libEntries = loadLibraryEntries(tab)
        libSearch.setText("")
        refreshLibraryList()
    }

    private fun focusNameCache(): Map<String, String> {
        focusNameCache?.let { return it }
        val map = HashMap<String, String>()
        for (f in Hoi4Library.loadFocuses()) map[f.id] = f.name.ifBlank { f.id }
        focusNameCache = map
        return map
    }

    private fun loadLibraryEntries(tab: Int): List<LibEntry> {
        return when (tab) {
            0 -> Hoi4Library.loadEvents().map { e ->
                val options = if (e.options.isEmpty()) "（无选项）" else
                    e.options.mapIndexed { i, o -> "${i + 1}. $o" }.joinToString("\n")
                val body = "事件ID：${e.id}\n来源：${e.source}\n\n" +
                    (if (e.desc.isBlank()) "（原版没有独立描述文本，可能是纯触发事件）" else e.desc) +
                    "\n\n选项：\n$options"
                LibEntry(
                    e.id, e.title.ifBlank { e.id }, body,
                    listOf(e.id, e.title, e.desc, e.options.joinToString(" "), e.source).joinToString(" ")
                )
            }
            1 -> {
                val names = focusNameCache()
                Hoi4Library.loadFocuses().map { f ->
                    val pre = if (f.prereqs.isEmpty()) "无" else
                        f.prereqs.joinToString("、") { names[it] ?: it }
                    val ex = if (f.exclusive.isEmpty()) "无" else
                        f.exclusive.joinToString("、") { names[it] ?: it }
                    val tags = if (f.tags.isEmpty()) "通用 / 共享" else f.tags.joinToString("、")
                    val body = "国策ID：${f.id}\n国策树：${f.tree}\n国家：$tags\n" +
                        "耗时：${f.days}天（${f.days / 7}国策点）\n前置：$pre\n互斥：$ex\n来源：${f.source}\n\n" +
                        (if (f.desc.isBlank()) "（原版未提供国策描述，通常由完成奖励提示说明效果）" else f.desc)
                    LibEntry(
                        f.id, f.name.ifBlank { f.id }, body,
                        listOf(
                            f.id, f.name, f.desc, f.tags.joinToString(" "), f.tree,
                            f.prereqs.joinToString(" "), f.source
                        ).joinToString(" ")
                    )
                }
            }
            else -> Hoi4Library.loadDecisions().map { d ->
                val body = "决议ID：${d.id}\n分类：${d.categoryName}（${d.category}）\n来源：${d.source}\n\n" +
                    (if (d.desc.isBlank()) "（原版未提供独立描述；决议效果由脚本定义）" else d.desc)
                LibEntry(
                    d.id, d.title.ifBlank { d.id }, body,
                    listOf(d.id, d.title, d.desc, d.category, d.categoryName, d.source).joinToString(" ")
                )
            }
        }
    }

    private fun truncateLib(text: String, limit: Int): String =
        if (text.length <= limit) text else text.substring(0, limit - 1) + "…"

    private fun refreshLibraryList() {
        libDetail = false
        val q = libQuery.lowercase()
        libFiltered = if (q.isEmpty()) libEntries else libEntries.filter { it.search.contains(q, ignoreCase = true) }
        val pageSize = libRowButtons.size
        val totalPages = maxOf(1, (libFiltered.size + pageSize - 1) / pageSize)
        libPage = libPage.coerceIn(0, totalPages - 1)
        libCount.setText(
            if (libEntries.isEmpty()) {
                "未找到原版数据：请用 tools/import_hoi4.py 从正版游戏生成后重新构建"
            } else {
                "共 ${libFiltered.size} 条 · 第 ${libPage + 1}/$totalPages 页"
            }
        )
        for (i in libRowButtons.indices) {
            val button = libRowButtons[i]
            val entry = libFiltered.getOrNull(libPage * pageSize + i)
            if (entry == null) {
                button.isVisible = false
            } else {
                button.isVisible = true
                button.setText(truncateLib(entry.title, 34))
                button.setDisabled(false)
            }
        }
        libTabEvent.isVisible = true
        libTabFocus.isVisible = true
        libTabDecision.isVisible = true
        libTabEvent.setChecked(libTab == 0)
        libTabFocus.setChecked(libTab == 1)
        libTabDecision.setChecked(libTab == 2)
        libSearch.isVisible = true
        libCount.isVisible = true
        libPrev.isVisible = true
        libNext.isVisible = true
        libPrev.setDisabled(libPage <= 0)
        libNext.setDisabled(libPage >= totalPages - 1)
        libDetailTitle.isVisible = false
        libDetailBody.isVisible = false
        libDetailPrev.isVisible = false
        libDetailNext.isVisible = false
        libBack.isVisible = false
    }

    private fun showLibraryDetail(entry: LibEntry) {
        libDetail = true
        libDetailPage = 0
        libDetailTitle.setText(entry.title)
        libDetailChunks = chunkText(entry.body, 680)
        Gdx.input.setOnscreenKeyboardVisible(false)
        refreshLibraryDetail()
    }

    private fun refreshLibraryDetail() {
        libDetailTitle.isVisible = true
        libDetailBody.isVisible = true
        libDetailPrev.isVisible = true
        libDetailNext.isVisible = true
        libBack.isVisible = true
        libTabEvent.isVisible = false
        libTabFocus.isVisible = false
        libTabDecision.isVisible = false
        libSearch.isVisible = false
        libCount.isVisible = false
        libPrev.isVisible = false
        libNext.isVisible = false
        for (b in libRowButtons) b.isVisible = false
        val total = libDetailChunks.size.coerceAtLeast(1)
        libDetailPage = libDetailPage.coerceIn(0, total - 1)
        libDetailBody.setText(libDetailChunks.getOrElse(libDetailPage) { "" })
        libDetailPrev.setDisabled(libDetailPage <= 0)
        libDetailNext.setDisabled(libDetailPage >= total - 1)
        libDetailNext.setText(if (total > 1) "下一段 ${libDetailPage + 1}/$total" else "下一段")
    }

    private fun chunkText(text: String, limit: Int): List<String> {
        if (text.length <= limit) return listOf(text)
        val chunks = ArrayList<String>()
        val current = StringBuilder()
        for (line in text.split("\n")) {
            var part = line
            while (part.length > limit) {
                if (current.isNotEmpty()) {
                    chunks.add(current.toString())
                    current.setLength(0)
                }
                chunks.add(part.substring(0, limit))
                part = part.substring(limit)
            }
            if (current.length + part.length + 1 > limit && current.isNotEmpty()) {
                chunks.add(current.toString())
                current.setLength(0)
            }
            if (current.isNotEmpty()) current.append('\n')
            current.append(part)
        }
        if (current.isNotEmpty()) chunks.add(current.toString())
        return chunks.ifEmpty { listOf("") }
    }

    private fun openDevPanel() {
        if (engine.gameOver) return
        if (engine.pendingEvent != null) {
            engine.log("请先处理当前事件。")
            return
        }
        devOpen = true
        devTab = 0
        devLayer.isVisible = true
        devLayer.toFront()
        refreshDevPanel()
    }

    private fun closeDevPanel() {
        devOpen = false
        devLayer.isVisible = false
    }

    private fun refreshDevPanel() {
        if (!devOpen) return
        val c = engine.player
        val isDiplo = devTab == 3
        val isArmy = devTab == 4
        val isPolitics = devTab == 5
        val isGlossary = devTab == 6
        val isEconomy = devTab == 7
        val isAir = devTab == 8
        val isNavy = devTab == 9
        val isFocus = devTab == 0
        if (airRegionSelected !in Content.airRegionNames.indices) {
            airRegionSelected = engine.provinces[c.capitalProvinceId]?.airRegion ?: 0
        }
        if (navyZoneSelected !in Content.navalZoneNames.indices) {
            navyZoneSelected = c.navyDeployed.entries.firstOrNull { it.value > 0 }?.key
                ?: Content.initialNavalZone(c.tag)
        }
        val diploList = if (isDiplo) {
            engine.countries.values
                .filter { it.alive && it.tag != engine.playerTag }
                .sortedWith(
                    compareByDescending<Country> { engine.relation(engine.playerTag, it.tag) }
                        .thenBy { it.tag }
                )
        } else {
            emptyList()
        }
        val pageSize = devRows.size
        val totalPages = maxOf(1, (diploList.size + pageSize - 1) / pageSize)
        diploPage = diploPage.coerceIn(0, totalPages - 1)
        diploRowTags.clear()
        if (isDiplo) {
            for (i in 0 until pageSize) diploRowTags.add(diploList.getOrNull(diploPage * pageSize + i)?.tag)
        }
        val glossList = if (isGlossary) Glossary.entries else emptyList()
        val glossTotalPages = maxOf(1, (glossList.size + pageSize - 1) / pageSize)
        glossaryPage = glossaryPage.coerceIn(0, glossTotalPages - 1)
        val focusList = if (isFocus) Content.focuses else emptyList()
        val focusTotalPages = maxOf(1, (focusList.size + pageSize - 1) / pageSize)
        focusPage = focusPage.coerceIn(0, focusTotalPages - 1)

        val focusDef = c.currentFocus?.let { Content.focus(it) }
        val focusText = if (c.currentFocus == null || focusDef == null) {
            "无"
        } else {
            "${focusDef.name}（${c.focusProgressDays}/${focusDef.days}天）"
        }
        when (devTab) {
            0 -> devSummary.setText(
                "当前国策：$focusText    第${focusPage + 1}/${focusTotalPages}页"
            )
            2 -> devSummary.setText(
                "装备 ${c.equipment}  建设 ${c.construction.toInt()}  " +
                    "资源满足率 ${(engine.resourceCoverage(c) * 100).toInt()}%  " +
                    "训练队列 ${c.trainingQueue.size}/4"
            )
            3 -> devSummary.setText(
                "政治 ${c.politicalPower.toInt()}  阵营 ${engine.factionName(c.faction)}  " +
                    "第${diploPage + 1}/${totalPages}页"
            )
            4 -> {
                val activeName = if (activeArmyId == 0) "全军" else
                    (c.armies.firstOrNull { it.id == activeArmyId }?.name ?: "全军")
                val provName = selectedProvince?.let { engine.provinces[it].name } ?: "未选择"
                devSummary.setText("当前指挥：$activeName    选中省份：$provName    集团军 ${c.armies.size}/8")
            }
            5 -> devSummary.setText(
                "意识形态 ${Content.ideologyName(c.ideology)}  政治 ${c.politicalPower.toInt()}  " +
                    "稳定 ${c.stability.toInt()}%  战争支持 ${c.warSupport.toInt()}%"
            )
            6 -> devSummary.setText(
                "钢4术语图鉴  共${Glossary.entries.size}条  第${glossaryPage + 1}/${glossTotalPages}页"
            )
            7 -> devSummary.setText(
                "资源满足率 ${(engine.resourceCoverage(c) * 100).toInt()}%  " +
                    "民工 ${c.civFactories}（贸易占用 ${c.tradeDeals.size}）  " +
                    "军工 ${c.milFactories}  贸易 ${c.tradeDeals.size}笔"
            )
            8 -> devSummary.setText(
                "空军 战${c.fighters} 轰${c.bombers}  " +
                    "选中空域：${Content.airRegionNames[airRegionSelected]}  " +
                    "任务：${Content.airMissionName(engine.airMissionOf(c, airRegionSelected))}"
            )
            9 -> devSummary.setText(
                "海军 战舰${c.warships}  " +
                    "选中海域：${Content.navalZoneNames[navyZoneSelected]}  " +
                    "任务：${Content.navalMissionName(engine.navalMissionOf(c, navyZoneSelected))}"
            )
            else -> devSummary.setText("科研槽：${c.researchQueue.size}/2")
        }
        devTabFocus.setChecked(devTab == 0)
        devTabTech.setChecked(devTab == 1)
        devTabMilitary.setChecked(devTab == 2)
        devTabDiplo.setChecked(devTab == 3)
        devTabArmy.setChecked(devTab == 4)
        devTabPolitics.setChecked(devTab == 5)
        devTabGlossary.setChecked(devTab == 6)
        devTabEconomy.setChecked(devTab == 7)
        devTabAir.setChecked(devTab == 8)
        devTabNavy.setChecked(devTab == 9)

        for (i in devRows.indices) {
            val row = devRows[i]
            when (devTab) {
                0 -> {
                    val def = Content.focuses.getOrNull(focusPage * pageSize + i)
                    if (def == null) {
                        row.name.setText("")
                        row.detail.setText("")
                        row.button.isVisible = false
                        continue
                    }
                    row.button.isVisible = true
                    row.name.setText(def.name)
                    val completed = def.id in c.completedFocuses
                    val current = c.currentFocus == def.id
                    val prereqOk = def.prereq == null || def.prereq in c.completedFocuses
                    val status = when {
                        completed -> "已完成"
                        current -> "进行中 ${c.focusProgressDays}/${def.days}天"
                        !prereqOk -> "需先完成：${Content.focus(def.prereq)?.name ?: def.prereq}"
                        else -> "可开始（${def.days}天）"
                    }
                    row.detail.setText("${def.desc}  ·  $status")
                    row.button.setText(
                        when {
                            completed -> "已完成"
                            current -> "进行中"
                            !prereqOk -> "锁定"
                            else -> "开始"
                        }
                    )
                    row.button.setDisabled(completed || current || !prereqOk)
                }
                1 -> {
                    val def = Content.techs.getOrNull(i)
                    if (def == null) {
                        row.name.setText("")
                        row.detail.setText("")
                        row.button.isVisible = false
                        continue
                    }
                    row.button.isVisible = true
                    row.name.setText(def.name)
                    val completed = def.id in c.completedTechs
                    val queued = c.researchQueue.firstOrNull { it.techId == def.id }
                    val prereqOk = def.prereq == null || def.prereq in c.completedTechs
                    val status = when {
                        completed -> "已完成"
                        queued != null -> "研究中 剩${queued.daysLeft}天"
                        !prereqOk -> "需先研究：${Content.tech(def.prereq)?.name ?: def.prereq}"
                        c.researchQueue.size >= 2 -> "科研槽已满"
                        else -> "可研究（${def.days}天）"
                    }
                    row.detail.setText("${def.desc}  ·  $status")
                    row.button.setText(
                        when {
                            completed -> "已完成"
                            queued != null -> "研究中"
                            !prereqOk -> "锁定"
                            else -> "研究"
                        }
                    )
                    row.button.setDisabled(completed || queued != null || !prereqOk)
                }
                2 -> {
                    var showButton = true
                    var enough = true
                    var title: String
                    var detail: String
                    var action = "生产"
                    when (i) {
                        in 0..3 -> {
                            val t = Content.templates[i]
                            title = t.name
                            detail = "${t.desc} · 攻${t.attack} 防${t.defense} · " +
                                "${t.manpower}人 ${t.equipment}装"
                            enough = c.manpower >= t.manpower && c.equipment >= t.equipment
                            action = "训练"
                        }
                        4 -> {
                            title = "战斗机中队"
                            enough = c.equipment >= 80
                            detail = "制空与护航，提升空战优势 · 当前${c.fighters}架 · 消耗80装备"
                        }
                        5 -> {
                            title = "轰炸机中队"
                            enough = c.equipment >= 120
                            detail = "对地支援，提升进攻火力 · 当前${c.bombers}架 · 消耗120装备"
                        }
                        6 -> {
                            title = "海军舰队"
                            enough = c.construction >= 100f && c.equipment >= 80
                            detail = "跨海登陆需要海军 · 当前${c.warships}艘 · 消耗100建设80装备"
                        }
                        7 -> {
                            showButton = false
                            title = "资源短缺"
                            val demand = engine.resourceDemand(c)
                            val shortages = Content.resourceIds.filter { res ->
                                (engine.resourceProductionOf(c, res) + engine.resourceImports(c, res)) <
                                    (demand[res] ?: 0)
                            }
                            detail = if (shortages.isEmpty()) {
                                "所有资源满足，工厂全效运转"
                            } else {
                                "短缺：" + shortages.joinToString(" ") { Content.resourceNames[it] ?: it } +
                                    " · 影响工厂产出"
                            }
                        }
                        else -> {
                            showButton = false
                            title = "训练队列 ${c.trainingQueue.size}/4"
                            val first = c.trainingQueue.firstOrNull()
                            detail = if (first == null) "空闲" else {
                                "正在训练：${Content.template(first.templateId)?.name ?: first.type.label}"
                            }
                        }
                    }
                    row.button.isVisible = showButton
                    row.name.setText(title)
                    row.detail.setText(
                        if (showButton) "$detail  ·  ${if (enough) "可执行" else "资源不足"}" else detail
                    )
                    if (showButton) {
                        row.button.setText(if (enough) action else "不足")
                        row.button.setDisabled(!enough)
                    }
                }
                3 -> {
                    val tag = diploRowTags.getOrNull(i)
                    if (tag == null) {
                        row.name.setText("")
                        row.detail.setText("")
                        row.button.isVisible = false
                        continue
                    }
                    val country = engine.countries[tag] ?: continue
                    row.button.isVisible = true
                    row.name.setText(country.name)
                    val rel = engine.relation(engine.playerTag, tag)
                    var divs = 0
                    for (d in engine.divisions) if (d.isAlive && d.owner == tag) divs++
                    row.detail.setText(
                        "关系 $rel  阵营 ${engine.factionName(country.faction)}  师 $divs"
                    )
                    row.button.setText(if (diploSelected == tag) "已选" else "选择")
                    row.button.setDisabled(false)
                }
                4 -> {
                    if (i == 0) {
                        row.button.isVisible = true
                        row.name.setText("全军（不分组）")
                        row.detail.setText("手动命令作用于选中省份内全部空闲部队")
                        row.button.setText(if (activeArmyId == 0) "已启用" else "启用")
                        row.button.setDisabled(false)
                    } else {
                        val army = c.armies.firstOrNull { it.id == i }
                        if (army == null) {
                            row.name.setText("")
                            row.detail.setText("")
                            row.button.isVisible = false
                            continue
                        }
                        var divs = 0
                        for (d in engine.divisions) {
                            if (d.isAlive && d.owner == engine.playerTag && d.armyId == army.id) divs++
                        }
                        row.button.isVisible = true
                        row.name.setText(army.name)
                        row.detail.setText(
                            "${divs}个师 · ${Content.planName(army.plan)} · " +
                                "${army.generalName.ifBlank { "无将领" }} Lv${army.generalLevel}"
                        )
                        row.button.setText(if (activeArmyId == army.id) "已启用" else "启用")
                        row.button.setDisabled(false)
                    }
                }
                5 -> {
                    when (i) {
                        0, 1, 2, 3 -> {
                            val ids = listOf("democratic", "fascist", "communist", "neutral")
                            val id = ids[i]
                            row.name.setText(Content.ideologyName(id))
                            row.detail.setText(
                                "支持率 ${engine.supportOf(c, id).toInt()}%  ·  " +
                                    if (c.ideology == id) "执政党" else "在野"
                            )
                            row.button.isVisible = false
                        }
                        4 -> {
                            row.button.isVisible = true
                            row.name.setText("稳定度")
                            row.detail.setText(
                                "${c.stability.toInt()}%  ·  决议消耗45政治点 +8%  ·  影响政治点与产出"
                            )
                            row.button.setText("提升")
                            row.button.setDisabled(c.politicalPower < 45f || c.stability >= 100f)
                        }
                        5 -> {
                            row.button.isVisible = true
                            row.name.setText("战争支持度")
                            row.detail.setText(
                                "${c.warSupport.toInt()}%  ·  决议消耗30政治点 +8%  ·  影响训练与投降"
                            )
                            row.button.setText("宣传")
                            row.button.setDisabled(c.politicalPower < 30f || c.warSupport >= 100f)
                        }
                        6 -> {
                            row.button.isVisible = true
                            row.name.setText("兵役法案：${Content.conscriptionLaws[c.conscriptionLaw]}")
                            row.detail.setText(
                                "人力增长+${c.conscriptionLaw * 30}%  训练时间-${c.conscriptionLaw * 5}%  ·  升级40政治"
                            )
                            row.button.setText(if (c.conscriptionLaw >= 3) "已达上限" else "升级")
                            row.button.setDisabled(c.conscriptionLaw >= 3 || c.politicalPower < 40f)
                        }
                        7 -> {
                            row.button.isVisible = true
                            row.name.setText("经济法案：${Content.economyLaws[c.economyLaw]}")
                            row.detail.setText(
                                "产出+${c.economyLaw * 15}%  建设+${c.economyLaw * 10}%  ·  升级50政治"
                            )
                            row.button.setText(if (c.economyLaw >= 3) "已达上限" else "升级")
                            row.button.setDisabled(c.economyLaw >= 3 || c.politicalPower < 50f)
                        }
                        else -> {
                            row.button.isVisible = true
                            row.name.setText("执政党：${Content.ideologyName(c.ideology)}")
                            val election = if (c.nextElectionYear > 0) "${c.nextElectionYear}年" else "不适用"
                            row.detail.setText(
                                "支持率 ${engine.rulingPartySupport(c).toInt()}%  下次选举 $election  ·  宣传25政治"
                            )
                            row.button.setText("宣传")
                            row.button.setDisabled(c.politicalPower < 25f)
                        }
                    }
                }
                6 -> {
                    val entry = glossList.getOrNull(glossaryPage * pageSize + i)
                    if (entry == null) {
                        row.name.setText("")
                        row.detail.setText("")
                        row.button.isVisible = false
                        continue
                    }
                    row.button.isVisible = true
                    row.name.setText(entry.term)
                    row.detail.setText("【${entry.category}】${entry.summary}")
                    row.button.setText(if (glossarySelected == entry.id) "已读" else "查看")
                    row.button.setDisabled(false)
                }
                7 -> {
                    when (i) {
                        in 0..5 -> {
                            val res = Content.resourceIds[i]
                            val name = Content.resourceNames[res] ?: res
                            val prod = engine.resourceProductionOf(c, res)
                            val need = engine.resourceDemandOf(c, res)
                            val imp = engine.resourceImports(c, res)
                            val exp = engine.resourceExports(c, res)
                            val enough = prod + imp >= need
                            row.button.isVisible = true
                            row.name.setText("$name  产$prod/需$need")
                            row.detail.setText(
                                "进口 $imp  出口 $exp  ·  ${if (enough) "充足" else "短缺"}  ·  " +
                                    if (c.politicalPower >= 10f && c.tradeDeals.size < c.civFactories) {
                                        "可进口(10政治+1民工)"
                                    } else {
                                        "无法进口"
                                    }
                            )
                            row.button.setText("进口")
                            row.button.setDisabled(
                                c.politicalPower < 10f || c.tradeDeals.size >= c.civFactories
                            )
                        }
                        6 -> {
                            row.button.isVisible = true
                            row.name.setText("民用工厂：${c.civFactories}（贸易占用 ${c.tradeDeals.size}）")
                            val deals = c.tradeDeals.take(2).joinToString(" ") { d ->
                                "${Content.resourceNames[d.resource] ?: d.resource}←" +
                                    "${engine.countries[d.partner]?.name ?: d.partner}(${d.amount})"
                            } + if (c.tradeDeals.size > 2) " 等${c.tradeDeals.size}笔" else ""
                            row.detail.setText(
                                if (c.tradeDeals.isEmpty()) "暂无贸易协定 · 每笔贸易占用1民工" else deals
                            )
                            row.button.setText("取消贸易")
                            row.button.setDisabled(c.tradeDeals.isEmpty())
                        }
                        7 -> {
                            row.button.isVisible = false
                            row.name.setText("资源满足率 ${(engine.resourceCoverage(c) * 100).toInt()}%")
                            row.detail.setText(
                                "产出修饰 ${((0.65f + 0.35f * engine.resourceCoverage(c)) * 100).toInt()}%" +
                                    "  ·  资源短缺会降低装备产出"
                            )
                        }
                        else -> {
                            row.button.isVisible = false
                            row.name.setText("")
                            row.detail.setText("")
                        }
                    }
                }
                8 -> {
                    if (i !in Content.airRegionNames.indices) {
                        row.button.isVisible = false
                        row.name.setText("")
                        row.detail.setText("")
                        continue
                    }
                    val dep = engine.airDeployedOf(c, i)
                    val hostile = engine.hostileAirInRegion(engine.playerTag, i)
                    row.button.isVisible = true
                    row.name.setText("${Content.airRegionNames[i]}  我方战${dep[0]}轰${dep[1]}")
                    val control = when {
                        hostile[0] + hostile[1] <= 0 -> "无敌对空军"
                        dep[0] > hostile[0] -> "制空权：我方优势"
                        dep[0] == hostile[0] -> "制空权：争夺中"
                        else -> "制空权：敌方优势"
                    }
                    row.detail.setText(
                        "任务 ${Content.airMissionName(engine.airMissionOf(c, i))} · " +
                            "敌方战${hostile[0]}轰${hostile[1]} · $control"
                    )
                    row.button.setText(if (airRegionSelected == i) "已选" else "选择")
                    row.button.setDisabled(false)
                }
                else -> {
                    if (i !in Content.navalZoneNames.indices) {
                        row.button.isVisible = false
                        row.name.setText("")
                        row.detail.setText("")
                        continue
                    }
                    val ships = c.navyDeployed[i] ?: 0
                    val hostile = engine.hostileNavalInZone(engine.playerTag, i)
                    row.button.isVisible = true
                    row.name.setText("${Content.navalZoneNames[i]}  我方舰$ships")
                    val control = when {
                        ships <= 0 -> "无我方舰队"
                        hostile < ships -> "制海权：我方"
                        hostile > ships -> "制海权：敌方"
                        else -> "制海权：争夺中"
                    }
                    row.detail.setText(
                        "任务 ${Content.navalMissionName(engine.navalMissionOf(c, i))} · 敌方舰$hostile · $control"
                    )
                    row.button.setText(if (navyZoneSelected == i) "已选" else "选择")
                    row.button.setDisabled(false)
                }
            }
        }

        if (isPolitics) {
            devHint.setText(
                "政治点由稳定度决定每日增长；稳定度影响政治点与装备产出，战争支持度影响训练速度和投降阈值。" +
                    "升级法案会降低稳定度。民主国家每4年举行选举。"
            )
        } else if (isGlossary) {
            val sel = Glossary.byId(glossarySelected)
            devHint.setText(
                if (sel == null) {
                    "钢4术语图鉴：点「查看」阅读完整解释，覆盖政治、国策、经济、军事、外交与常见梗。"
                } else {
                    "${sel.term}：${sel.detail}"
                }
            )
        } else if (isEconomy) {
            devHint.setText(
                "工厂生产需要战略资源，资源满足率不足会降低装备产出。可与关系≥-20且未交战的国家贸易，" +
                    "每笔进口最多3单位，花费10政治点并占用1座民用工厂。"
            )
        } else if (devTab == 0) {
            devHint.setText(
                "国策树：同时只能推进一项国策，完成后解锁后续国策。德国历史国策依次通往莱茵兰、德奥合并、" +
                    "苏台德要求与但泽或战争；用上页/下页查看全部国策。"
            )
        } else if (devTab == 1) {
            devHint.setText(
                "科研：最多同时研究2项科技，完成后获得永久战斗或工业加成；部分科技需要先完成前置科技。"
            )
        }
        devHint.isVisible = devTab <= 2 || isPolitics || isGlossary || isEconomy
        diploPrev.isVisible = isDiplo
        diploNext.isVisible = isDiplo
        diploImprove.isVisible = isDiplo
        diploInvite.isVisible = isDiplo
        diploWar.isVisible = isDiplo
        diploJustify.isVisible = isDiplo
        diploGuarantee.isVisible = isDiplo
        diploVolunteer.isVisible = isDiplo
        diploLendLease.isVisible = isDiplo
        diploIntel.isVisible = isDiplo
        diploHint.isVisible = isDiplo
        glossPrev.isVisible = isGlossary
        glossNext.isVisible = isGlossary
        focusPrev.isVisible = isFocus
        focusNext.isVisible = isFocus
        armyNew.isVisible = isArmy
        armyAssign.isVisible = isArmy
        armyPlan.isVisible = isArmy
        armyTrain.isVisible = isArmy
        armyHint.isVisible = isArmy
        airDeploy.isVisible = isAir
        airMission.isVisible = isAir
        airHint.isVisible = isAir
        navyDeploy.isVisible = isNavy
        navyMission.isVisible = isNavy
        navyHint.isVisible = isNavy
        if (isGlossary) {
            glossPrev.setDisabled(glossaryPage <= 0)
            glossNext.setDisabled(glossaryPage >= glossTotalPages - 1)
        }
        if (isFocus) {
            focusPrev.setDisabled(focusPage <= 0)
            focusNext.setDisabled(focusPage >= focusTotalPages - 1)
        }
        if (isArmy) {
            if (activeArmyId != 0 && c.armies.none { it.id == activeArmyId }) activeArmyId = 0
            armyNew.setDisabled(c.armies.size >= 8)
            val active = c.armies.firstOrNull { it.id == activeArmyId }
            val prov = selectedProvince
            val ownInProv = prov != null && engine.divisions.any {
                it.isAlive && it.owner == engine.playerTag && it.province == prov
            }
            armyAssign.setDisabled(activeArmyId == 0 || prov == null || !ownInProv)
            armyPlan.setDisabled(activeArmyId == 0)
            armyTrain.setDisabled(activeArmyId == 0 || c.politicalPower < 25f)
            armyPlan.setText("计划：${Content.planName(active?.plan ?: "garrison")}")
            if (active == null) {
                armyHint.setText("当前命令作用于全部空闲部队。先在列表启用一个集团军并编入部队。")
            } else {
                val traits = active.generalTraits
                    .mapNotNull { Content.traitById(it)?.name }
                    .joinToString("、")
                    .ifBlank { "无" }
                armyHint.setText(
                    "将领：${active.generalName} Lv${active.generalLevel}  " +
                        "攻${active.generalAttack} 防${active.generalDefense} " +
                        "计划${active.generalPlanning} 后勤${active.generalLogistics}  " +
                        "特质：$traits  经验 ${active.generalXp.toInt()}/${active.generalLevel * 100}"
                )
            }
        }
        if (isAir) {
            airDeploy.setDisabled(airRegionSelected !in Content.airRegionNames.indices || c.fighters + c.bombers <= 0)
            airMission.setDisabled(airRegionSelected !in Content.airRegionNames.indices)
            airMission.setText(
                "空军任务：${Content.airMissionName(engine.airMissionOf(c, airRegionSelected))}"
            )
            airHint.setText(
                "空域决定制空权与近距支援：制空提供制空权，近距支援让轰炸机+25%对地支援，" +
                    "战略轰炸每日打击该空域敌国。选中空域后点部署/切换任务。"
            )
        }
        if (isNavy) {
            navyDeploy.setDisabled(navyZoneSelected !in Content.navalZoneNames.indices || c.warships <= 0)
            navyMission.setDisabled(navyZoneSelected !in Content.navalZoneNames.indices)
            navyMission.setText(
                "舰队任务：${Content.navalMissionName(engine.navalMissionOf(c, navyZoneSelected))}"
            )
            navyHint.setText(
                "跨海需在对应海域有舰队且多于敌舰。巡逻夺取制海权，护航抵消破交伤害，破交每日削减敌装备与建设。"
            )
        }
        if (isDiplo) {
            diploPrev.setDisabled(diploPage <= 0)
            diploNext.setDisabled(diploPage >= totalPages - 1)
            val selTag = diploSelected
            if (selTag != null) {
                val sc = engine.countries[selTag]
                if (sc == null || !sc.alive || selTag == engine.playerTag) diploSelected = null
            }
            val targetTag = diploSelected
            if (targetTag == null) {
                diploHint.setText("先在列表中选择一个国家，再进行外交操作。")
                diploImprove.setDisabled(true)
                diploInvite.setDisabled(true)
                diploWar.setDisabled(true)
                diploJustify.setDisabled(true)
                diploGuarantee.setDisabled(true)
                diploGuarantee.setText("保障独立 25政治")
                diploVolunteer.setDisabled(true)
                diploLendLease.setDisabled(true)
                diploIntel.setDisabled(true)
            } else {
                val sc = engine.countries[targetTag]!!
                val intel = c.intelOn[targetTag] ?: 0f
                diploHint.setText(
                    "目标：${sc.name}  关系 ${engine.relation(engine.playerTag, targetTag)}  " +
                        "阵营 ${engine.factionName(sc.faction)}  " +
                        "政治 ${c.politicalPower.toInt()}  情报 ${intel.toInt()}%" +
                        if (targetTag in c.guarantees) "  [已保障]" else ""
                )
                diploImprove.setDisabled(false)
                diploInvite.setDisabled(sc.faction != null || engine.atWar(engine.playerTag, targetTag))
                diploWar.setDisabled(engine.atWar(engine.playerTag, targetTag))
                diploJustify.setDisabled(
                    engine.atWar(engine.playerTag, targetTag) ||
                        targetTag in c.warGoals || c.politicalPower < 25f
                )
                val guaranteed = targetTag in c.guarantees
                diploGuarantee.setText(if (guaranteed) "已保障独立" else "保障独立 25政治")
                diploGuarantee.setDisabled(
                    engine.atWar(engine.playerTag, targetTag) || guaranteed || c.politicalPower < 25f
                )
                diploVolunteer.setDisabled(
                    engine.atWar(engine.playerTag, targetTag) ||
                        !engine.isCountryAtWar(targetTag) ||
                        c.politicalPower < 20f || c.manpower < 1000 || c.equipment < 100
                )
                diploLendLease.setDisabled(
                    engine.atWar(engine.playerTag, targetTag) ||
                        c.politicalPower < 15f || c.equipment < 100
                )
                diploIntel.setDisabled(c.politicalPower < 20f || intel >= 100f)
            }
        }
    }

    private fun showEvent(ev: EventDef) {
        if (devOpen) closeDevPanel()
        game.sounds.play("event")
        eventMode = 0
        eventTitle.setText(ev.title)
        eventBody.setText(ev.body)
        for (i in eventOptionButtons.indices) {
            val button = eventOptionButtons[i]
            val option = ev.options.getOrNull(i)
            if (option == null) {
                button.isVisible = false
            } else {
                button.isVisible = true
                button.setText("${option.label}\n${option.effectText}")
            }
        }
        eventLayer.isVisible = true
        eventLayer.toFront()
    }

    private fun showPeace(tag: String) {
        val target = engine.countries[tag] ?: return
        if (devOpen) closeDevPanel()
        game.sounds.play("event")
        eventMode = 1
        eventTitle.setText("和平会议：${target.name}")
        eventBody.setText(
            "${target.name}已经投降，和平会议开始。作为战胜国，你可以决定它的命运：\n" +
                "吞并：直接取得其全部领土，紧张度上升。\n" +
                "傀儡：保留${target.name}，让它成为听命于你的傀儡国并加入你的阵营。\n" +
                "原版和平会议按战争分数分配领土、傀儡和赔款，这里是简化版。"
        )
        eventOptionButtons[0].isVisible = true
        eventOptionButtons[0].setText("吞并${target.name}\n直接取得全部领土，紧张度+5")
        eventOptionButtons[1].isVisible = true
        eventOptionButtons[1].setText("扶植傀儡国\n保留${target.name}，使其加入你的阵营")
        eventOptionButtons[2].isVisible = false
        eventLayer.isVisible = true
        eventLayer.toFront()
    }

    private fun safeInsets(): FloatArray {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val screenW = Gdx.graphics.width.toFloat().coerceAtLeast(1f)
        val screenH = Gdx.graphics.height.toFloat().coerceAtLeast(1f)
        return floatArrayOf(
            (SafeArea.left * W / screenW).coerceIn(0f, 120f),
            (SafeArea.right * W / screenW).coerceIn(0f, 120f),
            (SafeArea.top * H / screenH).coerceIn(0f, 120f),
            (SafeArea.bottom * H / screenH).coerceIn(0f, 120f)
        )
    }

    private fun layoutHud() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val safeL = safe[0]
        val safeR = safe[1]
        val safeT = safe[2]
        val safeB = safe[3]

        val topH = 56f
        val bottomH = 92f
        val rightW = 240f
        val topBase = H - safeT
        topBar.setBounds(0f, topBase - topH, W, topH + safeT)
        topAccent.setBounds(0f, topBase - topH - 2f, W, 2f)
        flagImage.setBounds(safeL + 12f, topBase - 40f, 34f, 21f)
        countryLabel.setBounds(safeL + 54f, topBase - 44f, 100f, 32f)
        dateLabel.setBounds(safeL + 160f, topBase - 40f, 210f, 28f)

        val speedTotal = if (officialSpeed) 260f else 296f
        val speedX = W - safeR - 16f - speedTotal
        if (officialSpeed) {
            for (b in speedButtons) b?.isVisible = false
            speedPanelImage?.isVisible = true
            speedPanelImage?.setBounds(speedX, topBase - 48f, 260f, 40f)
            speedPauseImage?.isVisible = true
            speedPauseImage?.setBounds(speedX + 8f, topBase - 44f, 54f, 30f)
            for (i in speedPips.indices) {
                speedPips[i].isVisible = true
                speedPips[i].setBounds(speedX + 70f + i * 36f, topBase - 36f, 28f, 12f)
            }
        } else {
            var sx = speedX
            for (i in speedButtons.indices) {
                val w = if (i == 0) 62f else 42f
                speedButtons[i]?.isVisible = true
                speedButtons[i]?.setBounds(sx, topBase - 46f, w, 36f)
                sx += w + 4f
            }
            speedPanelImage?.isVisible = false
            speedPauseImage?.isVisible = false
            for (p in speedPips) p.isVisible = false
        }
        val statsX = safeL + 375f
        statsLabel.setBounds(statsX, topBase - 40f, max(120f, speedX - 12f - statsX), 28f)
        officialStats = ui.officialStatTextures.size == 7 &&
            speedX - 12f - statsX >= 7f * 66f
        if (officialStats) {
            statsLabel.isVisible = false
            val itemW = (speedX - 12f - statsX) / 7f
            for (i in statIcons.indices) {
                val x = statsX + i * itemW
                statIcons[i].isVisible = true
                statIcons[i].setBounds(x, topBase - 34f, 18f, 18f)
                statValues[i].isVisible = true
                statValues[i].setBounds(x + 22f, topBase - 40f, itemW - 24f, 28f)
            }
        } else {
            statsLabel.isVisible = true
            for (i in statIcons.indices) {
                statIcons[i].isVisible = false
                statValues[i].isVisible = false
            }
        }

        val panelX = W - safeR - rightW
        val panelTop = topBase - topH - 2f
        rightPanel.setBounds(panelX, safeB, rightW, panelTop - safeB)
        rightAccent.setBounds(panelX, safeB, 2f, panelTop - safeB)
        rightCrest.setBounds(panelX + 8f, panelTop - 38f, 28f, 28f)
        rightTitle.setBounds(panelX + 40f, panelTop - 38f, rightW - 50f, 28f)
        var by = panelTop - 80f
        for (b in rightButtons) {
            b.setBounds(panelX + 10f, by, rightW - 20f, 32f)
            by -= 34f
        }
        queueLabel.setBounds(panelX + 10f, by - 22f, rightW - 20f, 26f)
        objectiveLabel.setBounds(panelX + 10f, safeB + 84f, rightW - 20f, 58f)
        helpLabel.setBounds(panelX + 10f, safeB + 146f, rightW - 20f, 68f)
        rightPanel.isVisible = showRightPanel
        rightAccent.isVisible = showRightPanel
        rightCrest.isVisible = showRightPanel
        rightTitle.isVisible = showRightPanel
        for (b in rightButtons) b.isVisible = showRightPanel
        queueLabel.isVisible = showRightPanel
        objectiveLabel.isVisible = showRightPanel
        helpLabel.isVisible = showRightPanel
        if (showRightPanel) {
            rightToggle.setText("收起")
            rightToggle.setBounds(panelX + rightW - 66f, panelTop - 36f, 58f, 28f)
        } else {
            rightToggle.setText("指令")
            rightToggle.setBounds(W - safeR - 72f, topBase - topH - 40f, 64f, 32f)
        }
        val mapControlY = safeB + bottomH + 8f
        zoomOutButton.setBounds(safeL + 12f, mapControlY, 42f, 36f)
        zoomInButton.setBounds(safeL + 58f, mapControlY, 42f, 36f)
        zoomResetButton.setBounds(safeL + 104f, mapControlY, 64f, 36f)

        val overW = 520f
        val overH = 150f
        gameOverPanel.setBounds((W - overW) / 2f, (H - overH) / 2f, overW, overH)
        gameOverLabel.setBounds((W - overW) / 2f, (H - overH) / 2f, overW, overH)

        val bottomW = max(200f, W - safeR - (if (showRightPanel) rightW else 0f))
        bottomPanel.setBounds(0f, 0f, bottomW, bottomH + safeB)
        bottomAccent.setBounds(0f, safeB + 90f, bottomW, 2f)
        provinceFlag.setBounds(safeL + 12f, safeB + 55f, 34f, 21f)
        provinceLabel.setBounds(safeL + 54f, safeB + 52f, 300f, 34f)
        val detailsW = max(200f, bottomW - safeL - 24f)
        provinceDetails.setBounds(safeL + 12f, safeB + 28f, detailsW, 26f)
        provinceUnits.setBounds(safeL + 12f, safeB + 4f, detailsW, 24f)
        val logX = safeL + 360f
        logLabel.setBounds(logX, safeB + 52f, max(100f, bottomW - logX - 12f), 34f)

        // 国策 / 科研弹层
        devBackdrop.setBounds(0f, 0f, W, H)
        val devW = minOf(920f, W - 40f)
        val devH = minOf(610f, H - 40f)
        val devX = (W - devW) / 2f
        val devY = (H - devH) / 2f
        val devTop = devY + devH
        devPanel.setBounds(devX, devY, devW, devH)
        devCrest.setBounds(devX + 24f, devTop - 50f, 30f, 30f)
        devTitle.setBounds(devX + 62f, devTop - 50f, 264f, 36f)
        devSummary.setBounds(devX + 24f, devTop - 80f, max(120f, devW - 330f), 24f)
        val closeX = devX + devW - 24f - 64f
        devClose.setBounds(closeX, devTop - 52f, 64f, 34f)
        val tabW = 68f
        val tabGap = 6f
        val navyTabX = closeX - tabGap - tabW
        devTabNavy.setBounds(navyTabX, devTop - 52f, tabW, 34f)
        val airTabX = navyTabX - tabGap - tabW
        devTabAir.setBounds(airTabX, devTop - 52f, tabW, 34f)
        val economyTabX = airTabX - tabGap - tabW
        devTabEconomy.setBounds(economyTabX, devTop - 52f, tabW, 34f)
        val glossaryTabX = economyTabX - tabGap - tabW
        devTabGlossary.setBounds(glossaryTabX, devTop - 52f, tabW, 34f)
        val politicsTabX = glossaryTabX - tabGap - tabW
        devTabPolitics.setBounds(politicsTabX, devTop - 52f, tabW, 34f)
        val armyTabX = politicsTabX - tabGap - tabW
        devTabArmy.setBounds(armyTabX, devTop - 52f, tabW, 34f)
        val diploTabX = armyTabX - tabGap - tabW
        devTabDiplo.setBounds(diploTabX, devTop - 52f, tabW, 34f)
        val milTabX = diploTabX - tabGap - tabW
        devTabMilitary.setBounds(milTabX, devTop - 52f, tabW, 34f)
        val techTabX = milTabX - tabGap - tabW
        devTabTech.setBounds(techTabX, devTop - 52f, tabW, 34f)
        val focusTabX = techTabX - tabGap - tabW
        devTabFocus.setBounds(focusTabX, devTop - 52f, tabW, 34f)
        var rowY = devTop - 108f
        for (row in devRows) {
            row.name.setBounds(devX + 24f, rowY + 2f, 230f, 28f)
            row.detail.setBounds(devX + 258f, rowY + 2f, max(80f, devW - 258f - 144f), 28f)
            row.button.setBounds(devX + devW - 24f - 92f, rowY, 92f, 32f)
            rowY -= 46f
        }
        devHint.setBounds(devX + 24f, devY + 50f, devW - 48f, 78f)
        diploPrev.setBounds(devX + devW - 24f - 150f, devTop - 84f, 70f, 26f)
        diploNext.setBounds(devX + devW - 24f - 70f, devTop - 84f, 70f, 26f)
        glossPrev.setBounds(devX + devW - 24f - 150f, devTop - 84f, 70f, 26f)
        glossNext.setBounds(devX + devW - 24f - 70f, devTop - 84f, 70f, 26f)
        focusPrev.setBounds(devX + devW - 24f - 150f, devTop - 84f, 70f, 26f)
        focusNext.setBounds(devX + devW - 24f - 70f, devTop - 84f, 70f, 26f)
        diploHint.setBounds(devX + 24f, devY + 66f, devW - 48f, 28f)
        val actionW = 256f
        val actionGap = 8f
        val diploW = 168f
        diploImprove.setBounds(devX + 24f, devY + 22f, diploW, 38f)
        diploInvite.setBounds(devX + 24f + diploW + actionGap, devY + 22f, diploW, 38f)
        diploWar.setBounds(devX + 24f + (diploW + actionGap) * 2f, devY + 22f, diploW, 38f)
        diploJustify.setBounds(devX + 24f + (diploW + actionGap) * 3f, devY + 22f, diploW, 38f)
        diploGuarantee.setBounds(devX + 24f + (diploW + actionGap) * 4f, devY + 22f, diploW, 38f)
        diploVolunteer.setBounds(devX + 24f, devY + 98f, diploW, 30f)
        diploLendLease.setBounds(devX + 24f + diploW + actionGap, devY + 98f, diploW, 30f)
        diploIntel.setBounds(devX + 24f + (diploW + actionGap) * 2f, devY + 98f, diploW, 30f)
        val armyW = 196f
        armyNew.setBounds(devX + 24f, devY + 22f, armyW, 38f)
        armyAssign.setBounds(devX + 24f + armyW + actionGap, devY + 22f, armyW, 38f)
        armyPlan.setBounds(devX + 24f + (armyW + actionGap) * 2f, devY + 22f, armyW, 38f)
        armyTrain.setBounds(devX + 24f + (armyW + actionGap) * 3f, devY + 22f, armyW, 38f)
        armyHint.setBounds(devX + 24f, devY + 66f, devW - 48f, 28f)
        airDeploy.setBounds(devX + 24f, devY + 22f, actionW, 38f)
        airMission.setBounds(devX + 24f + actionW + actionGap, devY + 22f, actionW, 38f)
        airHint.setBounds(devX + 24f, devY + 66f, devW - 48f, 28f)
        navyDeploy.setBounds(devX + 24f, devY + 22f, actionW, 38f)
        navyMission.setBounds(devX + 24f + actionW + actionGap, devY + 22f, actionW, 38f)
        navyHint.setBounds(devX + 24f, devY + 66f, devW - 48f, 28f)

        // 事件弹层
        eventBackdrop.setBounds(0f, 0f, W, H)
        val evW = minOf(760f, W - 40f)
        val evH = minOf(430f, H - 40f)
        val evX = (W - evW) / 2f
        val evY = (H - evH) / 2f
        eventPanel.setBounds(evX, evY, evW, evH)
        eventTitle.setBounds(evX + 24f, evY + evH - 58f, evW - 48f, 42f)
        eventBody.setBounds(evX + 24f, evY + evH - 215f, evW - 48f, 140f)
        for (i in eventOptionButtons.indices) {
            eventOptionButtons[i].setBounds(evX + 24f, evY + 150f - i * 62f, evW - 48f, 52f)
        }

        // 新手指南弹层
        helpBackdrop.setBounds(0f, 0f, W, H)
        val hpW = minOf(840f, W - 40f)
        val hpH = minOf(600f, H - 40f)
        val hpX = (W - hpW) / 2f
        val hpY = (H - hpH) / 2f
        helpPanel.setBounds(hpX, hpY, hpW, hpH)
        helpTitle.setBounds(hpX + 24f, hpY + hpH - 58f, hpW - 48f, 40f)
        helpBody.setBounds(hpX + 24f, hpY + 100f, hpW - 48f, hpH - 170f)
        helpPrev.setBounds(hpX + 24f, hpY + 30f, 130f, 38f)
        helpNext.setBounds(hpX + 24f + 142f, hpY + 30f, 130f, 38f)
        helpClose.setBounds(hpX + hpW - 24f - 110f, hpY + 30f, 110f, 38f)

        // 原版资料库弹层
        libraryBackdrop.setBounds(0f, 0f, W, H)
        val lbW = minOf(920f, W - 40f)
        val lbH = minOf(640f, H - 40f)
        val lbX = (W - lbW) / 2f
        val lbY = (H - lbH) / 2f
        val lbTop = lbY + lbH
        libraryPanel.setBounds(lbX, lbY, lbW, lbH)
        libraryTitle.setBounds(lbX + 24f, lbTop - 50f, 260f, 36f)
        libClose.setBounds(lbX + lbW - 24f - 80f, lbTop - 48f, 80f, 34f)
        libTabEvent.setBounds(lbX + 24f, lbTop - 98f, 100f, 32f)
        libTabFocus.setBounds(lbX + 132f, lbTop - 98f, 100f, 32f)
        libTabDecision.setBounds(lbX + 240f, lbTop - 98f, 100f, 32f)
        libSearch.setBounds(lbX + 352f, lbTop - 100f, lbW - 352f - 24f, 36f)
        libCount.setBounds(lbX + 24f, lbTop - 134f, 420f, 26f)
        for (i in libRowButtons.indices) {
            libRowButtons[i].setBounds(lbX + 24f, lbTop - 176f - i * 46f, lbW - 48f, 38f)
        }
        libDetailTitle.setBounds(lbX + 24f, lbTop - 134f, lbW - 48f, 32f)
        libDetailBody.setBounds(lbX + 24f, lbY + 82f, lbW - 48f, lbH - 232f)
        libPrev.setBounds(lbX + 24f, lbY + 30f, 110f, 36f)
        libNext.setBounds(lbX + 24f + 122f, lbY + 30f, 110f, 36f)
        libDetailPrev.setBounds(lbX + 24f, lbY + 30f, 110f, 36f)
        libDetailNext.setBounds(lbX + 24f + 122f, lbY + 30f, 160f, 36f)
        libBack.setBounds(lbX + lbW - 24f - 120f, lbY + 30f, 120f, 36f)
    }

    /** 让整张欧洲地图恰好放进未被界面遮挡的区域，并处理刘海安全区。 */
    private fun fitMapToVisibleArea() {
        val W = stage.viewport.worldWidth
        val H = stage.viewport.worldHeight
        val safe = safeInsets()
        val visLeft = safe[0]
        val rightReserve = if (showRightPanel) 240f else 0f
        val visRight = W - safe[1] - rightReserve
        val visBottom = safe[3] + 92f
        val visTop = H - safe[2] - 56f
        val visW = max(200f, visRight - visLeft)
        val visH = max(200f, visTop - visBottom)
        fitZoom = max(1000f * 1.01f / visW, 640f * 1.01f / visH)
        mapCamera.zoom = fitZoom
        val visCx = (visLeft + visRight) / 2f
        val visCy = (visBottom + visTop) / 2f
        mapCamera.position.set(
            500f - (visCx - W / 2f) * fitZoom,
            320f - (visCy - H / 2f) * fitZoom,
            0f
        )
        clampCamera()
        mapCamera.update()
    }

    private fun updateHud() {
        val c = engine.player
        dateLabel.setText(engine.dateText())
        if (officialStats && statValues.size == 7) {
            statValues[0].setText(c.politicalPower.toInt().toString())
            statValues[1].setText(manpowerText(c.manpower))
            statValues[2].setText(c.civFactories.toString())
            statValues[3].setText(c.milFactories.toString())
            statValues[4].setText(c.equipment.toString())
            statValues[5].setText(c.construction.toInt().toString())
            statValues[6].setText(engine.tension.toString())
        } else {
            statsLabel.setText("政治 ${c.politicalPower.toInt()}  人力 ${manpowerText(c.manpower)}  " +
                "民用 ${c.civFactories}  军用 ${c.milFactories}  装备 ${c.equipment}  " +
                "建设 ${c.construction.toInt()}  紧张 ${engine.tension}")
        }
        if (officialSpeed) {
            speedPauseImage?.setDrawable(
                (if (engine.speed == 0) ui.officialSpeedPlayDrawable
                 else ui.officialSpeedPauseDrawable)!!
            )
            for (i in speedPips.indices) {
                speedPips[i].color =
                    if (engine.speed == i + 1) Color.WHITE
                    else Color(0.30f, 0.30f, 0.30f, 0.75f)
            }
        } else {
            for (i in speedButtons.indices) speedButtons[i]?.setChecked(engine.speed == i)
        }

        val queue = c.trainingQueue
        if (queue.isEmpty()) {
            queueLabel.setText("训练队列：空闲")
        } else {
            val item = queue.first()
            val days = ceil(item.hoursLeft / 24f).toInt().coerceAtLeast(1)
            val tplName = Content.template(item.templateId)?.name ?: item.type.label
            queueLabel.setText("训练队列 ${queue.size}/4：$tplName 剩${days}天")
        }

        val id = selectedProvince
        if (id == null) {
            provinceLabel.setText("未选择省份")
            provinceDetails.setText("点击地图上的省份查看信息。")
            provinceUnits.setText("")
            provinceFlag.isVisible = false
        } else {
            val p = engine.provinces[id]
            provinceFlag.isVisible = true
            provinceFlag.drawable = ui.flagDrawable(p.controller)
                ?: ui.drawable(Color.GRAY)
            val ownerName = engine.countries[p.owner]?.name ?: p.owner
            val ctrlName = engine.countries[p.controller]?.name ?: p.controller
            provinceLabel.setText("${p.name} · ${ownerName}" +
                if (p.controller != p.owner) "（${ctrlName}占领）" else "")
            val supplyText = when {
                !p.supplied -> "断绝"
                p.supplyUsed > p.supplyCapacity -> "超载(${p.supplyUsed}/${p.supplyCapacity})"
                else -> "充足(${p.supplyUsed}/${p.supplyCapacity})"
            }
            provinceDetails.setText("地形 ${p.terrain.label}  胜利点 ${p.victoryPoints}  " +
                "控制 ${ctrlName}  宽度上限 ${p.terrain.frontWidth.toInt()}  补给 $supplyText  " +
                (if (p.owner != p.controller) "抵抗 ${p.resistance.toInt()}%  " else "") +
                (if (engine.atWar(engine.playerTag, p.controller)) "状态 交战中" else "状态 非交战"))
            val byOwner = LinkedHashMap<String, IntArray>()
            for (d in engine.divisions) {
                if (!d.isAlive || d.province != id) continue
                val counts = byOwner.getOrPut(d.owner) { IntArray(2) }
                if (d.type == UnitType.INF) counts[0]++ else counts[1]++
            }
            provinceUnits.setText(if (byOwner.isEmpty()) {
                "驻军：无"
            } else {
                "驻军：" + byOwner.entries.joinToString("   ") { (tag, counts) ->
                    val name = engine.countries[tag]?.name ?: tag
                    val text = buildString {
                        if (counts[0] > 0) append("步").append(counts[0])
                        if (counts[1] > 0) {
                            if (isNotEmpty()) append(" ")
                            append("坦").append(counts[1])
                        }
                    }
                    "$name $text"
                }
            })
        }
        logLabel.setText(engine.logs.lastOrNull() ?: "")
        val over = engine.gameOver
        gameOverPanel.isVisible = over
        gameOverLabel.isVisible = over
        if (over) {
            gameOverLabel.setText("${engine.player.name}已投降\n战争结束")
            if (devOpen) closeDevPanel()
            eventLayer.isVisible = false
            shownEventId = null
            shownPeaceTag = null
        } else if (engine.pendingPeaceTag != null) {
            val ptag = engine.pendingPeaceTag
            if (shownPeaceTag != ptag) {
                shownPeaceTag = ptag
                showPeace(ptag!!)
            }
        } else {
            shownPeaceTag = null
            val ev = engine.pendingEvent
            if (ev == null) {
                if (eventLayer.isVisible) {
                    eventLayer.isVisible = false
                    shownEventId = null
                }
            } else if (shownEventId != ev.id) {
                shownEventId = ev.id
                showEvent(ev)
            }
        }
    }

    private fun manpowerText(value: Int): String =
        if (value >= 10000) "${value / 10000}万" else value.toString()

    // ---------------------------------------------------------------- input

    private fun worldAt(sx: Float, sy: Float): Vector2 {
        val v = Vector2(sx, sy)
        mapViewport.unproject(v)
        return v
    }

    private fun clampCamera() {
        mapCamera.position.x = mapCamera.position.x.coerceIn(0f, 1000f)
        mapCamera.position.y = mapCamera.position.y.coerceIn(0f, 640f)
    }

    private fun toggleRightPanel() {
        showRightPanel = !showRightPanel
        game.sounds.play("click")
        layoutHud()
        fitMapToVisibleArea()
    }

    private fun togglePause() {
        game.sounds.play("click")
        if (engine.speed == 0) {
            engine.speed = if (resumeSpeed > 0) resumeSpeed else 1
        } else {
            resumeSpeed = engine.speed
            engine.speed = 0
        }
    }

    /** 以屏幕坐标为锚点缩放地图；factor > 1 放大。 */
    private fun zoomAt(sx: Float, sy: Float, factor: Float) {
        val before = worldAt(sx, sy)
        val nextZoom = (mapCamera.zoom / factor).coerceIn(fitZoom * 0.7f, 10f)
        if (nextZoom == mapCamera.zoom) return
        mapCamera.zoom = nextZoom
        mapCamera.update()
        val after = worldAt(sx, sy)
        mapCamera.position.add(before.x - after.x, before.y - after.y, 0f)
        clampCamera()
        mapCamera.update()
    }

    private fun hasPlayerDivisions(provinceId: Int): Boolean =
        engine.divisions.any {
            it.isAlive && it.owner == engine.playerTag && it.province == provinceId &&
                it.battleTarget == -1 && it.path.isEmpty() &&
                (activeArmyId == 0 || it.armyId == activeArmyId)
        }

    private fun handleTap(sx: Float, sy: Float) {
        val w = worldAt(sx, sy)
        val p = engine.provinces.firstOrNull { pointInProvince(w.x, w.y, it) }
        if (p == null) {
            selectedProvince = null
            return
        }
        val sel = selectedProvince
        if (sel == p.id) {
            selectedProvince = null
            return
        }
        if (sel != null && hasPlayerDivisions(sel)) {
            val moved = if (activeArmyId == 0) {
                engine.orderMove(engine.playerTag, sel, p.id)
            } else {
                engine.orderArmyMove(engine.playerTag, activeArmyId, sel, p.id)
            }
            if (moved) {
                game.sounds.play("order")
                return
            }
        }
        selectedProvince = p.id
    }

    private val mapInput = object : InputAdapter() {
        override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            pointers[pointer] = Vector2(screenX.toFloat(), screenY.toFloat())
            if (pointers.size == 1) {
                downX = screenX.toFloat()
                downY = screenY.toFloat()
                downTime = System.currentTimeMillis()
                dragging = false
                multiTouch = false
            } else {
                multiTouch = true
                dragging = true
            }
            return true
        }

        override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
            val prev = pointers[pointer] ?: return true
            val current = Vector2(screenX.toFloat(), screenY.toFloat())
            if (pointers.size >= 2) {
                val otherId = pointers.keys.firstOrNull { it != pointer } ?: pointer
                val other = pointers[otherId] ?: return true
                val oldDist = prev.dst(other)
                val oldMid = Vector2((prev.x + other.x) / 2f, (prev.y + other.y) / 2f)
                pointers[pointer] = current
                val newDist = current.dst(other)
                val newMid = Vector2((current.x + other.x) / 2f, (current.y + other.y) / 2f)
                if (oldDist > 2f && newDist > 2f) {
                    val wOld = worldAt(oldMid.x, oldMid.y)
                    val wNew = worldAt(newMid.x, newMid.y)
                    mapCamera.position.add(wOld.x - wNew.x, wOld.y - wNew.y, 0f)
                    mapCamera.zoom = (mapCamera.zoom * oldDist / newDist)
                        .coerceIn(fitZoom * 0.7f, 10f)
                    clampCamera()
                    mapCamera.update()
                }
            } else {
                if (!dragging &&
                    hypot((screenX - downX).toDouble(), (screenY - downY).toDouble()) > 14.0
                ) dragging = true
                if (dragging) {
                    val wOld = worldAt(prev.x, prev.y)
                    val wNew = worldAt(screenX.toFloat(), screenY.toFloat())
                    mapCamera.position.add(wOld.x - wNew.x, wOld.y - wNew.y, 0f)
                    clampCamera()
                    mapCamera.update()
                }
                pointers[pointer] = current
            }
            return true
        }

        override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
            pointers.remove(pointer)
            if (pointers.isEmpty()) {
                val duration = System.currentTimeMillis() - downTime
                if (!dragging && !multiTouch && duration < 500L) {
                    val sx = screenX.toFloat()
                    val sy = screenY.toFloat()
                    val now = System.currentTimeMillis()
                    val doubleTap = now - lastTapTime in 0L..320L &&
                        hypot((sx - lastTapX).toDouble(), (sy - lastTapY).toDouble()) < 48.0
                    if (doubleTap) {
                        lastTapTime = 0L
                        zoomAt(sx, sy, 1.6f)
                    } else {
                        lastTapTime = now
                        lastTapX = sx
                        lastTapY = sy
                        handleTap(sx, sy)
                    }
                }
                dragging = false
                multiTouch = false
            } else {
                dragging = true
            }
            return true
        }
    }

    // ---------------------------------------------------------------- lifecycle

    override fun show() {
        Gdx.input.inputProcessor = InputMultiplexer(stage, mapInput)
        mapCamera.update()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
        mapViewport.update(width, height, false)
        mapCamera.update()
        layoutHud()
        fitMapToVisibleArea()
    }

    override fun render(delta: Float) {
        // 刘海 / 安全区变化后（部分机型首次布局后才回调）重新排版。
        val key = "${SafeArea.left},${SafeArea.right},${SafeArea.top},${SafeArea.bottom}"
        if (key != lastSafeKey) {
            lastSafeKey = key
            layoutHud()
            fitMapToVisibleArea()
        }

        if (devOpen) {
            devRefreshTimer -= delta
            if (devRefreshTimer <= 0f) {
                devRefreshTimer = 0.3f
                refreshDevPanel()
            }
        } else {
            devRefreshTimer = 0f
        }

        engine.update(delta)
        if (engine.battles.size > lastBattleCount) game.sounds.play("battle", 0.5f)
        lastBattleCount = engine.battles.size
        updateHud()

        Gdx.gl.glClearColor(0.03f, 0.05f, 0.07f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        mapViewport.apply()
        mapRenderer.render(engine, mapCamera, game.batch, selectedProvince, fitZoom)

        stage.viewport.apply()
        stage.act(delta)
        stage.draw()
    }

    override fun dispose() {
        mapRenderer.dispose()
        stage.dispose()
    }
}
