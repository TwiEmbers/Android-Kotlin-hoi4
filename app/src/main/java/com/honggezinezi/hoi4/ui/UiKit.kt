package com.honggezinezi.hoi4.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.honggezinezi.hoi4.GAME_CHARS

class Fonts {
    val huge: BitmapFont
    val title: BitmapFont
    val ui: BitmapFont
    val small: BitmapFont
    val tiny: BitmapFont
    val map: BitmapFont
    val mapName: BitmapFont
    private val all: List<BitmapFont>

    init {
        val generator = FreeTypeFontGenerator(Gdx.files.internal("fonts/ui.otf"))
        fun make(size: Int): BitmapFont {
            val parameter = FreeTypeFontGenerator.FreeTypeFontParameter()
            parameter.size = size
            parameter.characters = GAME_CHARS
            parameter.incremental = false
            parameter.minFilter = Texture.TextureFilter.Linear
            parameter.magFilter = Texture.TextureFilter.Linear
            parameter.hinting = FreeTypeFontGenerator.Hinting.AutoMedium
            return generator.generateFont(parameter)
        }
        huge = make(64)
        title = make(34)
        ui = make(24)
        small = make(19)
        tiny = make(16)
        map = make(15)
        mapName = make(12)
        generator.dispose()
        all = listOf(huge, title, ui, small, tiny, map, mapName)
    }

    fun dispose() {
        for (f in all) f.dispose()
    }
}

class UiKit(val fonts: Fonts) {
    private val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888).apply {
        setColor(Color.WHITE)
        fill()
    }
    private val whiteTexture = Texture(pixmap).apply { pixmap.dispose() }
    private val textures = mutableListOf<Texture>()

    val panel = Color(0.06f, 0.08f, 0.10f, 0.93f)
    val panelLight = Color(0.11f, 0.14f, 0.16f, 0.95f)
    val accent = Color(0.80f, 0.66f, 0.38f, 1f)
    val text = Color(0.93f, 0.91f, 0.86f, 1f)
    val muted = Color(0.65f, 0.67f, 0.66f, 1f)
    val good = Color(0.62f, 0.84f, 0.55f, 1f)
    val bad = Color(0.90f, 0.45f, 0.40f, 1f)
    val buttonText = Color(0.94f, 0.92f, 0.86f, 1f)

    private fun loadTexture(path: String): Texture {
        val texture = Texture(Gdx.files.internal(path))
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        textures.add(texture)
        return texture
    }

    private fun optionalTexture(path: String): Texture? = try {
        if (Gdx.files.internal(path).exists()) loadTexture(path) else null
    } catch (e: Exception) {
        null
    }

    private fun nine(path: String, slice: Int = 14): NinePatchDrawable {
        val texture = loadTexture(path)
        return NinePatchDrawable(NinePatch(texture, slice, slice, slice, slice))
    }

    // ---- 贴图面板与按钮
    val panelNine: NinePatchDrawable = nine("ui/panel.png", 24)
    val panelModalNine: NinePatchDrawable = nine("ui/panel_modal.png", 24)
    val topBarNine: NinePatchDrawable = nine("ui/topbar.png", 18)
    val bottomBarNine: NinePatchDrawable = nine("ui/bottombar.png", 18)
    private val officialButtonNine: NinePatchDrawable? =
        optionalTexture("hoi4_gfx/button_official.png")?.let {
            NinePatchDrawable(NinePatch(it, 12, 12, 12, 12))
        }
    private val buttonUp: NinePatchDrawable = officialButtonNine ?: nine("ui/button_up.png", 16)
    private val buttonOver: NinePatchDrawable = officialButtonNine ?: nine("ui/button_over.png", 16)
    private val buttonDown: NinePatchDrawable = officialButtonNine ?: nine("ui/button_down.png", 16)
    private val buttonChecked: NinePatchDrawable = officialButtonNine ?: nine("ui/button_checked.png", 16)
    private val buttonDisabled: NinePatchDrawable = officialButtonNine ?: nine("ui/button_disabled.png", 16)

    // ---- 地图、图标、菜单背景
    val oceanTexture: Texture = loadTexture("map/ocean.png")
    val terrainMapTexture: Texture = loadTexture("map/terrain_map.png")
    val infantryIcon: Texture = loadTexture("ui/unit_inf.png")
    val armorIcon: Texture = loadTexture("ui/unit_armor.png")
    val battleIcon: Texture = loadTexture("ui/battle.png")
    val counterInfantry: Texture = loadTexture("ui/counter_inf.png")
    val counterArmor: Texture = loadTexture("ui/counter_armor.png")
    val menuBackground: Drawable = TextureRegionDrawable(TextureRegion(loadTexture("ui/menu_bg.png")))
    val crest: Drawable = TextureRegionDrawable(TextureRegion(loadTexture("ui/crest.png")))
    val titlePlaque: Drawable = TextureRegionDrawable(TextureRegion(loadTexture("ui/title_plaque.png")))
    // 可选：本地导入的官方 UI 贴图。开源仓库不包含这些文件，缺失时回退到自绘 UI。
    val officialTopbarDrawable: Drawable? = optionalTexture("hoi4_gfx/topbar_bg.png")?.let {
        TextureRegionDrawable(TextureRegion(it))
    }
    val officialStatTextures: List<Texture> = listOf(
        "pol_power", "manpower", "civ_factory", "mil_factory",
        "equipment", "construction", "world_tension"
    ).mapNotNull { optionalTexture("hoi4_gfx/$it.png") }
    private fun optionalDrawable(path: String): Drawable? =
        optionalTexture(path)?.let { TextureRegionDrawable(TextureRegion(it)) }
    val officialMenuTop: Drawable? = optionalDrawable("hoi4_gfx/menu_top.png")
    val officialMenuPanel: Drawable? = optionalDrawable("hoi4_gfx/menu_panel.png")
    val officialSelectDateBg: Drawable? = optionalDrawable("hoi4_gfx/select_date_bg.png")
    val officialSelectDate1936: Drawable? = optionalDrawable("hoi4_gfx/select_date_1936.png")
    val officialSelectDate1939: Drawable? = optionalDrawable("hoi4_gfx/select_date_1939.png")
    val officialCountrySelectBg: Drawable? = optionalDrawable("hoi4_gfx/country_selection_bg.png")
    val officialProvinceHeader: Drawable? = optionalDrawable("hoi4_gfx/province_header.png")
    val officialUnitCounter: Drawable? = optionalDrawable("hoi4_gfx/unit_counter.png")
    val officialUnitCounterSelected: Drawable? = optionalDrawable("hoi4_gfx/unit_counter_selected.png")
    val officialUnitInfantry: Drawable? = optionalDrawable("hoi4_gfx/unit_infantry_icon.png")
    val officialDiploPanel: Drawable? = optionalDrawable("hoi4_gfx/diplo_panel.png")
    val officialArmyGroupBadge: Drawable? = optionalDrawable("hoi4_gfx/army_group_badge.png")
    val officialArmyGroupBadgeSelected: Drawable? = optionalDrawable("hoi4_gfx/army_group_badge_selected.png")
    val officialArmyCardBg: Drawable? = optionalTexture("hoi4_gfx/army_card_bg.png")?.let {
        NinePatchDrawable(NinePatch(it, 12, 12, 12, 12))
    }
    val officialGenericHeader: Drawable? = optionalTexture("hoi4_gfx/generic_header.png")?.let {
        NinePatchDrawable(NinePatch(it, 14, 14, 14, 14))
    }
    val officialBottomBarDrawable: Drawable? = optionalTexture("hoi4_gfx/bottom_bar.png")?.let {
        NinePatchDrawable(NinePatch(it, 16, 16, 16, 16))
    }
    val officialSpeedPanelDrawable: Drawable? = optionalDrawable("hoi4_gfx/speed_panel.png")
    val officialSpeedPlayDrawable: Drawable? = optionalDrawable("hoi4_gfx/speed_play.png")
    val officialSpeedPauseDrawable: Drawable? = optionalDrawable("hoi4_gfx/speed_pause.png")
    val officialSpeedPipDrawable: Drawable? = optionalDrawable("hoi4_gfx/speed_pip.png")
    val officialMenuAvailable: Boolean =
        officialMenuTop != null && officialMenuPanel != null &&
            officialSelectDateBg != null && officialSelectDate1936 != null

    // ---- 国旗
    private val flagTextures = HashMap<String, Texture>()

    init {
        val tags = listOf(
            "GER", "FRA", "ENG", "SOV", "ITA", "POL", "SPA", "POR", "IRE", "NET", "BEL", "DEN",
            "NOR", "SWE", "FIN", "CZE", "AUT", "HUN", "YUG", "ROM", "BUL", "GRE", "TUR", "BAL",
            "SWI", "ALB"
        )
        for (tag in tags) {
            try {
                flagTextures[tag] = loadTexture("flags/$tag.png")
            } catch (e: Exception) {
                // 缺少某面旗帜时使用纯色代替
            }
        }
    }

    fun flagDrawable(tag: String): Drawable? =
        flagTextures[tag]?.let { TextureRegionDrawable(TextureRegion(it)) }

    fun drawable(color: Color): Drawable =
        TextureRegionDrawable(TextureRegion(whiteTexture)).tint(color)

    fun labelStyle(font: BitmapFont, color: Color = text): Label.LabelStyle =
        Label.LabelStyle(font, color)

    private fun makeButtonStyle(font: BitmapFont): TextButton.TextButtonStyle {
        val style = TextButton.TextButtonStyle()
        style.font = font
        style.fontColor = buttonText
        style.checkedFontColor = Color(1f, 0.92f, 0.70f, 1f)
        style.disabledFontColor = muted
        style.up = buttonUp
        style.over = buttonOver
        style.down = buttonDown
        style.checked = buttonChecked
        style.disabled = buttonDisabled
        return style
    }

    val normalButton: TextButton.TextButtonStyle = makeButtonStyle(fonts.small)
    val tinyButton: TextButton.TextButtonStyle = makeButtonStyle(fonts.tiny)

    val textFieldStyle: TextField.TextFieldStyle = TextField.TextFieldStyle().apply {
        font = fonts.tiny
        fontColor = text
        cursor = drawable(accent)
        selection = drawable(Color(accent.r, accent.g, accent.b, 0.35f))
        background = drawable(Color(0.035f, 0.045f, 0.055f, 0.96f))
        messageFont = fonts.tiny
        messageFontColor = muted
    }

    fun dispose() {
        for (t in textures) t.dispose()
        textures.clear()
        whiteTexture.dispose()
    }
}
