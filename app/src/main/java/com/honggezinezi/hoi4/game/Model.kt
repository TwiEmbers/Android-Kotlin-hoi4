package com.honggezinezi.hoi4.game

import com.badlogic.gdx.graphics.Color
import kotlin.math.abs

enum class Terrain(val label: String, val defense: Float, val frontWidth: Float) {
    PLAINS("平原", 1.0f, 80f),
    FOREST("森林", 1.15f, 70f),
    HILLS("丘陵", 1.3f, 60f),
    MOUNTAIN("山地", 1.5f, 50f),
    URBAN("城市", 1.35f, 90f),
    DESERT("沙漠", 1.1f, 80f)
}

enum class UnitType(
    val label: String,
    val short: String,
    val attack: Float,
    val defense: Float,
    val speed: Float,
    val manpower: Int,
    val equipment: Int,
    val trainDays: Int
) {
    INF("步兵师", "步", 1.0f, 1.1f, 55f, 1000, 100, 20),
    ARMOR("装甲师", "坦", 2.4f, 1.5f, 85f, 500, 200, 30)
}

class Province(
    val id: Int,
    val name: String,
    var owner: String,
    var controller: String,
    val terrain: Terrain,
    val victoryPoints: Int,
    val polygons: List<FloatArray>,
    val resources: Map<String, Int> = emptyMap()
) {
    val neighbors = mutableListOf<Int>()
    var supplied = true
    var supplyUsed = 0
    var supplyCapacity = 0
    /** 被占领省份的抵抗度 0..100 */
    var resistance = 0f
    var resistanceAlerted = false
    /** 最大的那块领土，用于计算标签/部队牌位置 */
    val polygon: FloatArray get() = polygons.first()
    val cx: Float
    val cy: Float
    val airRegion: Int

    init {
        val main = polygons.first()
        var a = 0f
        var mx = 0f
        var my = 0f
        var sx = 0f
        var sy = 0f
        var n = 0
        var j = main.size - 2
        var i = 0
        while (i < main.size) {
            val x1 = main[i]
            val y1 = main[i + 1]
            val x2 = main[j]
            val y2 = main[j + 1]
            val cross = x1 * y2 - x2 * y1
            a += cross
            mx += (x1 + x2) * cross
            my += (y1 + y2) * cross
            sx += x1
            sy += y1
            n++
            j = i
            i += 2
        }
        a *= 0.5f
        sx /= n
        sy /= n
        if (abs(a) > 0.001f) {
            val px = mx / (6f * a)
            val py = my / (6f * a)
            if (pointInPolygon(px, py, main)) {
                cx = px
                cy = py
            } else {
                cx = sx
                cy = sy
            }
        } else {
            cx = sx
            cy = sy
        }
        airRegion = Content.airRegionOf(cx, cy)
    }
}

fun pointInProvince(x: Float, y: Float, province: Province): Boolean =
    province.polygons.any { pointInPolygon(x, y, it) }

fun pointInPolygon(x: Float, y: Float, poly: FloatArray): Boolean {
    var inside = false
    var j = poly.size - 2
    var i = 0
    while (i < poly.size) {
        val xi = poly[i]
        val yi = poly[i + 1]
        val xj = poly[j]
        val yj = poly[j + 1]
        if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) {
            inside = !inside
        }
        j = i
        i += 2
    }
    return inside
}

class Country(
    val tag: String,
    val name: String,
    val color: Color,
    val capitalProvinceId: Int,
    var politicalPower: Float,
    var manpower: Int,
    var civFactories: Int,
    var milFactories: Int,
    var equipment: Int,
    var construction: Float,
    var fighters: Int = 0,
    var bombers: Int = 0,
    var warships: Int = 0
) {
    val trainingQueue = mutableListOf<TrainingItem>()
    var aiWarCooldown = 0
    var aiOrderCooldown = 0
    var aiInviteCooldown = 0
    var alive = true
    var faction: String? = null
    var currentFocus: String? = null
    var focusProgressDays = 0
    val completedFocuses = mutableSetOf<String>()
    val researchQueue = mutableListOf<ResearchItem>()
    val completedTechs = mutableSetOf<String>()
    var researchSpeed = 1f
    var factoryOutput = 1f
    var constructionSpeed = 1f
    var infantryAttackBonus = 0f
    var infantryDefenseBonus = 0f
    var armorAttackBonus = 0f
    var armorDefenseBonus = 0f
    val armies = mutableListOf<Army>()
    // 政治与内政
    var ideology = "neutral"
    var supportDemocratic = 25f
    var supportFascist = 25f
    var supportCommunist = 25f
    var supportNeutral = 25f
    var stability = 55f
    var warSupport = 50f
    var conscriptionLaw = 0
    var economyLaw = 0
    var nextElectionYear = 0
    val tradeDeals = mutableListOf<TradeDeal>()
    val warGoals = mutableSetOf<String>()
    /** 空域 -> [战斗机, 轰炸机] */
    val airDeployed = HashMap<Int, IntArray>()
    /** 空域 -> 空军任务 */
    val airMissions = HashMap<Int, String>()
    /** 海域 -> 战舰数量 */
    val navyDeployed = HashMap<Int, Int>()
    /** 海域 -> 海军任务 */
    val navalMissions = HashMap<Int, String>()
    /** 保障独立的对象 */
    val guarantees = mutableSetOf<String>()
    /** 对别国的情报网络 0..100 */
    val intelOn = HashMap<String, Float>()
}

class TrainingItem(val type: UnitType, val templateId: String, var hoursLeft: Int)

class ResearchItem(val techId: String, var daysLeft: Int)

class Army(val id: Int, val name: String, planInitial: Boolean = false) {
    var plan: String = if (planInitial) "offensive" else "garrison"
    var autoAttack: Boolean
        get() = plan != "garrison"
        set(value) {
            plan = if (value) "offensive" else "garrison"
        }
    var generalName = ""
    var generalLevel = 0
    var generalXp = 0f
    var generalAttack = 0
    var generalDefense = 0
    var generalPlanning = 0
    var generalLogistics = 0
    val generalTraits = mutableListOf<String>()
}

class TradeDeal(val resource: String, val partner: String, var amount: Int = 3)

class Division(
    val id: Int,
    val owner: String,
    val type: UnitType,
    var province: Int,
    val templateId: String = if (type == UnitType.INF) "inf_basic" else "armor"
) {
    val template: DivisionTemplate
        get() = Content.template(templateId) ?: Content.templates.first()
    val width: Float get() = template.width
    var strength = 100f
    var org = 100f
    val path = mutableListOf<Int>()
    var progress = 0f
    var battleTarget = -1
    var armyId = 0

    val isAlive: Boolean
        get() = strength > 0.5f
}

class Battle(val targetProvince: Int, val attackerOwner: String) {
    var hours = 0
}

fun colorHex(hex: String): Color = Color.valueOf(hex)
