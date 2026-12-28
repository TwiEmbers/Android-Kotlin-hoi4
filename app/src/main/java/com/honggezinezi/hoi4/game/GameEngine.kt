package com.honggezinezi.hoi4.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.Json
import java.util.ArrayDeque
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random

class GameEngine(val playerTag: String = WorldData.PLAYER_TAG) {
    companion object {
        const val SAVE_PATH = "saves/quick.json"
    }

    val provinces: List<Province> = WorldData.createProvinces()
    val countries: LinkedHashMap<String, Country> = WorldData.createCountries()
    val divisions: MutableList<Division> = WorldData.createDivisions().toMutableList()
    val battles = mutableListOf<Battle>()
    private val wars = mutableSetOf<String>()
    private val warDays = HashMap<String, Int>()
    private val relations = HashMap<String, Int>()
    private val firedEvents = mutableSetOf<String>()
    val logs = ArrayDeque<String>()
    var pendingEvent: EventDef? = null
    /** 玩家打赢后待处理的和平会议：战败国 tag */
    var pendingPeaceTag: String? = null

    var year = 1936
    var month = 1
    var day = 1
    var hour = 0

    /** 0 = paused, 1..5 = speed */
    var speed = 0
    var tension = 20
    var gameOver = false
    private var nextDivisionId = 1000
    private var timeAccumulator = 0f

    private val hoursPerSecond = floatArrayOf(0f, 3f, 6f, 10f, 16f, 24f)
    private val daysInMonth = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    val player: Country get() = countries[playerTag]!!

    init {
        for (c in countries.values) {
            c.aiWarCooldown = 30 + Random.nextInt(80)
            c.aiOrderCooldown = Random.nextInt(10)
            c.aiInviteCooldown = 40 + Random.nextInt(80)
        }
        initRelations()
        initAirNavyDeployments()
        updateSupply()
        log("1936年1月1日，欧洲战云密布。")
    }

    fun log(message: String) {
        logs.addLast(message)
        while (logs.size > 60) logs.removeFirst()
    }

    private fun playerMsg(message: String) {
        log(message)
    }

    // ---------------------------------------------------------------- save / load

    fun hasSave(): Boolean = Gdx.files.local(SAVE_PATH).exists()

    fun saveGame(): Boolean {
        return try {
            val data = SaveData()
            data.mapId = "natural_earth_150"
            data.year = year
            data.month = month
            data.day = day
            data.hour = hour
            data.speed = speed
            data.tension = tension
            data.nextDivisionId = nextDivisionId
            data.provinces = provinces.map { p ->
                ProvinceSave().apply {
                    id = p.id
                    owner = p.owner
                    controller = p.controller
                    resistance = p.resistance
                }
            }.toTypedArray()
            data.countries = countries.values.map { c ->
                CountrySave().apply {
                    tag = c.tag
                    politicalPower = c.politicalPower
                    manpower = c.manpower
                    civFactories = c.civFactories
                    milFactories = c.milFactories
                    equipment = c.equipment
                    construction = c.construction
                    aiWarCooldown = c.aiWarCooldown
                    aiOrderCooldown = c.aiOrderCooldown
                    alive = c.alive
                    currentFocus = c.currentFocus ?: ""
                    focusProgressDays = c.focusProgressDays
                    completedFocuses = c.completedFocuses.toTypedArray()
                    researchQueue = c.researchQueue.map { r ->
                        ResearchSave().apply {
                            techId = r.techId
                            daysLeft = r.daysLeft
                        }
                    }.toTypedArray()
                    completedTechs = c.completedTechs.toTypedArray()
                    researchSpeed = c.researchSpeed
                    factoryOutput = c.factoryOutput
                    constructionSpeed = c.constructionSpeed
                    infantryAttackBonus = c.infantryAttackBonus
                    infantryDefenseBonus = c.infantryDefenseBonus
                    armorAttackBonus = c.armorAttackBonus
                    armorDefenseBonus = c.armorDefenseBonus
                    fighters = c.fighters
                    bombers = c.bombers
                    warships = c.warships
                    faction = c.faction ?: ""
                    ideology = c.ideology
                    supportDemocratic = c.supportDemocratic
                    supportFascist = c.supportFascist
                    supportCommunist = c.supportCommunist
                    supportNeutral = c.supportNeutral
                    stability = c.stability
                    warSupport = c.warSupport
                    conscriptionLaw = c.conscriptionLaw
                    economyLaw = c.economyLaw
                    nextElectionYear = c.nextElectionYear
                    tradeDeals = c.tradeDeals.map { deal ->
                        TradeSave().apply {
                            resource = deal.resource
                            partner = deal.partner
                            amount = deal.amount
                        }
                    }.toTypedArray()
                    warGoals = c.warGoals.toTypedArray()
                    airDeployments = c.airDeployed.map { (region, dep) ->
                        AirSave().apply {
                            this.region = region
                            fighters = dep[0]
                            bombers = dep[1]
                            mission = c.airMissions[region] ?: "superiority"
                        }
                    }.toTypedArray()
                    navyDeployments = c.navyDeployed.map { (zone, ships) ->
                        NavySave().apply {
                            this.zone = zone
                            this.ships = ships
                            mission = c.navalMissions[zone] ?: "patrol"
                        }
                    }.toTypedArray()
                    guarantees = c.guarantees.toTypedArray()
                    intelOn = c.intelOn.map { (target, value) ->
                        IntelSave().apply {
                            this.target = target
                            this.value = value
                        }
                    }.toTypedArray()
                    armies = c.armies.map { a ->
                        ArmySave().apply {
                            id = a.id
                            name = a.name
                            autoAttack = a.autoAttack
                            plan = a.plan
                            generalName = a.generalName
                            generalLevel = a.generalLevel
                            generalXp = a.generalXp
                            generalAttack = a.generalAttack
                            generalDefense = a.generalDefense
                            generalPlanning = a.generalPlanning
                            generalLogistics = a.generalLogistics
                            generalTraits = a.generalTraits.toTypedArray()
                        }
                    }.toTypedArray()
                    trainingQueue = c.trainingQueue.map { t ->
                        TrainingSave().apply {
                            type = t.type.name
                            templateId = t.templateId
                            hoursLeft = t.hoursLeft
                        }
                    }.toTypedArray()
                }
            }.toTypedArray()
            data.divisions = divisions.filter { it.isAlive }.map { d ->
                DivisionSave().apply {
                    id = d.id
                    owner = d.owner
                    type = d.type.name
                    province = d.province
                    strength = d.strength
                    org = d.org
                    progress = d.progress
                    battleTarget = d.battleTarget
                    armyId = d.armyId
                    templateId = d.templateId
                    path = d.path.joinToString(",")
                }
            }.toTypedArray()
            data.battles = battles.map { b ->
                BattleSave().apply {
                    targetProvince = b.targetProvince
                    attackerOwner = b.attackerOwner
                    hours = b.hours
                }
            }.toTypedArray()
            data.wars = wars.map { key ->
                val parts = key.split("|")
                WarSave().apply {
                    a = parts.getOrElse(0) { "" }
                    b = parts.getOrElse(1) { "" }
                    days = warDays[key] ?: 0
                }
            }.toTypedArray()
            data.firedEvents = firedEvents.toTypedArray()
            data.pendingEventId = pendingEvent?.id ?: ""
            data.relations = relations.map { (key, value) ->
                val parts = key.split("|")
                RelationSave().apply {
                    a = parts.getOrElse(0) { "" }
                    b = parts.getOrElse(1) { "" }
                    this.value = value
                }
            }.toTypedArray()

            val file = Gdx.files.local(SAVE_PATH)
            file.parent().mkdirs()
            file.writeString(Json().toJson(data), false, "UTF-8")
            log("进度已保存。")
            true
        } catch (e: Exception) {
            log("保存失败：${e.message ?: "未知错误"}")
            false
        }
    }

    fun loadGame(): Boolean {
        return try {
            val file = Gdx.files.local(SAVE_PATH)
            if (!file.exists()) {
                log("没有可读取的存档。")
                return false
            }
            val data = Json().fromJson(SaveData::class.java, file.readString("UTF-8"))
            if (data.version !in 1..13) {
                log("存档版本不兼容，无法读取。")
                return false
            }
            if (data.mapId != "natural_earth_150") {
                log("旧地图存档不兼容，请开始新的战役。")
                return false
            }
            year = data.year
            month = data.month.coerceIn(1, 12)
            day = data.day.coerceIn(1, 31)
            hour = data.hour.coerceIn(0, 23)
            speed = data.speed.coerceIn(0, 5)
            tension = data.tension.coerceIn(0, 100)
            timeAccumulator = 0f

            for (ps in data.provinces) {
                val p = provinces.getOrNull(ps.id) ?: continue
                if (ps.owner.isNotBlank() && countries.containsKey(ps.owner)) p.owner = ps.owner
                if (countries.containsKey(ps.controller)) p.controller = ps.controller
                p.resistance = if (ps.resistance >= 0f) ps.resistance.coerceIn(0f, 100f) else 0f
            }
            for (cs in data.countries) {
                val c = countries[cs.tag] ?: continue
                c.politicalPower = cs.politicalPower
                c.manpower = cs.manpower
                c.civFactories = cs.civFactories
                c.milFactories = cs.milFactories
                c.equipment = cs.equipment
                c.construction = cs.construction
                c.aiWarCooldown = cs.aiWarCooldown
                c.aiOrderCooldown = cs.aiOrderCooldown
                c.alive = cs.alive
                c.currentFocus = cs.currentFocus.ifBlank { null }
                c.focusProgressDays = cs.focusProgressDays
                c.completedFocuses.clear()
                c.completedFocuses.addAll(cs.completedFocuses)
                c.researchQueue.clear()
                for (r in cs.researchQueue) {
                    if (Content.tech(r.techId) == null) continue
                    c.researchQueue.add(ResearchItem(r.techId, r.daysLeft.coerceAtLeast(0)))
                }
                c.completedTechs.clear()
                c.completedTechs.addAll(cs.completedTechs)
                c.researchSpeed = cs.researchSpeed
                c.factoryOutput = cs.factoryOutput
                c.constructionSpeed = cs.constructionSpeed
                c.infantryAttackBonus = cs.infantryAttackBonus
                c.infantryDefenseBonus = cs.infantryDefenseBonus
                c.armorAttackBonus = cs.armorAttackBonus
                c.armorDefenseBonus = cs.armorDefenseBonus
                if (cs.fighters >= 0) c.fighters = cs.fighters
                if (cs.bombers >= 0) c.bombers = cs.bombers
                if (cs.warships >= 0) c.warships = cs.warships
                if (cs.faction != "?") c.faction = cs.faction.ifBlank { null }
                if (cs.ideology.isNotBlank()) c.ideology = cs.ideology
                if (cs.supportDemocratic >= 0f) c.supportDemocratic = cs.supportDemocratic
                if (cs.supportFascist >= 0f) c.supportFascist = cs.supportFascist
                if (cs.supportCommunist >= 0f) c.supportCommunist = cs.supportCommunist
                if (cs.supportNeutral >= 0f) c.supportNeutral = cs.supportNeutral
                if (cs.stability >= 0f) c.stability = cs.stability.coerceIn(0f, 100f)
                if (cs.warSupport >= 0f) c.warSupport = cs.warSupport.coerceIn(0f, 100f)
                if (cs.conscriptionLaw >= 0) c.conscriptionLaw = cs.conscriptionLaw.coerceIn(0, 3)
                if (cs.economyLaw >= 0) c.economyLaw = cs.economyLaw.coerceIn(0, 3)
                if (cs.nextElectionYear >= 0) c.nextElectionYear = cs.nextElectionYear
                c.tradeDeals.clear()
                for (deal in cs.tradeDeals) {
                    if (deal.resource !in Content.resourceIds) continue
                    if (!countries.containsKey(deal.partner) || deal.partner == c.tag) continue
                    c.tradeDeals.add(TradeDeal(deal.resource, deal.partner, deal.amount.coerceAtLeast(1)))
                }
                c.warGoals.clear()
                for (goal in cs.warGoals) {
                    if (countries.containsKey(goal) && goal != c.tag) c.warGoals.add(goal)
                }
                c.airDeployed.clear()
                c.airMissions.clear()
                for (a in cs.airDeployments) {
                    if (a.region !in Content.airRegionNames.indices) continue
                    c.airDeployed[a.region] = intArrayOf(a.fighters.coerceAtLeast(0), a.bombers.coerceAtLeast(0))
                    c.airMissions[a.region] = a.mission.ifBlank { "superiority" }
                }
                c.navyDeployed.clear()
                c.navalMissions.clear()
                for (n in cs.navyDeployments) {
                    if (n.zone !in Content.navalZoneNames.indices) continue
                    c.navyDeployed[n.zone] = n.ships.coerceAtLeast(0)
                    c.navalMissions[n.zone] = n.mission.ifBlank { "patrol" }
                }
                c.guarantees.clear()
                for (g in cs.guarantees) {
                    if (countries.containsKey(g) && g != c.tag) c.guarantees.add(g)
                }
                c.intelOn.clear()
                for (i in cs.intelOn) {
                    if (countries.containsKey(i.target) && i.target != c.tag) {
                        c.intelOn[i.target] = i.value.coerceIn(0f, 100f)
                    }
                }
                c.armies.clear()
                for (a in cs.armies) {
                    if (a.id !in 1..8) continue
                    val army = Army(a.id, a.name.ifBlank { "第${a.id}集团军" }, a.autoAttack)
                    if (a.plan.isNotBlank()) army.plan = a.plan
                    army.generalName = a.generalName
                    army.generalLevel = a.generalLevel
                    army.generalXp = a.generalXp
                    army.generalAttack = a.generalAttack
                    army.generalDefense = a.generalDefense
                    army.generalPlanning = a.generalPlanning
                    army.generalLogistics = a.generalLogistics
                    army.generalTraits.clear()
                    army.generalTraits.addAll(a.generalTraits)
                    c.armies.add(army)
                }
                for (army in c.armies) {
                    if (army.generalLevel <= 0) ensureGeneral(c.tag, army)
                }
                c.trainingQueue.clear()
                for (t in cs.trainingQueue) {
                    val type = try {
                        UnitType.valueOf(t.type)
                    } catch (e: Exception) {
                        UnitType.INF
                    }
                    val templateId = t.templateId.ifBlank {
                        if (type == UnitType.INF) "inf_basic" else "armor"
                    }
                    c.trainingQueue.add(
                        TrainingItem(type, templateId, t.hoursLeft.coerceAtLeast(0))
                    )
                }
            }

            divisions.clear()
            for (ds in data.divisions) {
                if (!countries.containsKey(ds.owner)) continue
                if (ds.province !in provinces.indices) continue
                val type = try {
                    UnitType.valueOf(ds.type)
                } catch (e: Exception) {
                    UnitType.INF
                }
                val templateId = ds.templateId.ifBlank {
                    if (type == UnitType.INF) "inf_basic" else "armor"
                }
                val d = Division(ds.id, ds.owner, type, ds.province, templateId)
                d.strength = ds.strength.coerceIn(0f, 100f)
                d.org = ds.org.coerceIn(0f, 100f)
                d.progress = ds.progress.coerceIn(0f, 1f)
                d.battleTarget = if (ds.battleTarget in provinces.indices) ds.battleTarget else -1
                d.armyId = ds.armyId
                if (ds.path.isNotBlank()) {
                    for (part in ds.path.split(",")) {
                        val id = part.trim().toIntOrNull() ?: continue
                        if (id in provinces.indices) d.path.add(id)
                    }
                }
                divisions.add(d)
            }
            var maxId = 0
            for (d in divisions) if (d.id > maxId) maxId = d.id
            nextDivisionId = max(data.nextDivisionId, maxId + 1)

            battles.clear()
            for (bs in data.battles) {
                if (bs.targetProvince !in provinces.indices) continue
                if (!countries.containsKey(bs.attackerOwner)) continue
                battles.add(Battle(bs.targetProvince, bs.attackerOwner).apply { hours = bs.hours })
            }
            wars.clear()
            warDays.clear()
            for (ws in data.wars) {
                if (ws.a == ws.b) continue
                if (!countries.containsKey(ws.a) || !countries.containsKey(ws.b)) continue
                val key = warKey(ws.a, ws.b)
                wars.add(key)
                warDays[key] = ws.days.coerceAtLeast(0)
            }
            firedEvents.clear()
            firedEvents.addAll(data.firedEvents)
            pendingEvent = Content.event(data.pendingEventId)
            if (pendingEvent != null) speed = 0
            if (data.relations.isNotEmpty()) {
                relations.clear()
                for (rs in data.relations) {
                    if (!countries.containsKey(rs.a) || !countries.containsKey(rs.b)) continue
                    relations[relationKey(rs.a, rs.b)] = rs.value.coerceIn(-100, 100)
                }
            }
            // 兼容旧存档与新增省份：清理已灭亡国家的残留战争、部队和无主省份。
            wars.removeAll { key -> key.split("|").any { countries[it]?.alive != true } }
            warDays.keys.retainAll(wars)
            divisions.removeAll { countries[it.owner]?.alive != true }
            for (p in provinces) {
                if (countries[p.controller]?.alive != true) p.controller = p.owner
                if (countries[p.owner]?.alive != true) {
                    val newOwner = countries[p.controller]?.takeIf { it.alive }?.tag
                        ?: p.neighbors.map { provinces[it].controller }
                            .firstOrNull { countries[it]?.alive == true }
                    if (newOwner != null) {
                        p.owner = newOwner
                        p.controller = newOwner
                    }
                }
            }
            gameOver = !player.alive
            if (gameOver) speed = 0
            initAirNavyDeployments()
            updateSupply()
            log("已读取存档。")
            true
        } catch (e: Exception) {
            log("读取存档失败：${e.message ?: "未知错误"}")
            false
        }
    }

    fun dateText(): String = "${year}年${month}月${day}日"

    private fun warKey(a: String, b: String): String = if (a < b) "$a|$b" else "$b|$a"

    private fun relationKey(a: String, b: String): String = warKey(a, b)

    fun atWar(a: String, b: String): Boolean = a != b && wars.contains(warKey(a, b))

    fun isAtWarWithPlayer(tag: String): Boolean = atWar(playerTag, tag)

    fun declareWar(a: String, b: String): Boolean {
        if (a == b || atWar(a, b)) return false
        if (!countries.containsKey(a) || !countries.containsKey(b)) return false
        if (countries[a]?.alive != true || countries[b]?.alive != true) return false
        removeTradesBetween(a, b)
        val key = warKey(a, b)
        wars.add(key)
        warDays[key] = 0
        relations[relationKey(a, b)] = -100
        tension = (tension + 8).coerceAtMost(100)
        for (g in countries.values.toList()) {
            if (g.alive && g.tag != a && g.tag != b && b in g.guarantees && !atWar(g.tag, a)) {
                if (countries[g.tag]?.alive == true) {
                    declareWarWithAllies(g.tag, a)
                    if (g.tag == playerTag || a == playerTag || b == playerTag) {
                        log(
                            "${g.name}因保障${countries[b]?.name ?: b}的独立，" +
                                "对${countries[a]?.name ?: a}宣战！"
                        )
                    }
                }
            }
        }
        return true
    }

    // ---------------------------------------------------------------- diplomacy & factions

    private fun initRelations() {
        fun seed(a: String, b: String, value: Int) {
            relations[relationKey(a, b)] = value.coerceIn(-100, 100)
        }
        // 历史宿敌与友好关系
        seed("GER", "POL", -50)
        seed("GER", "FRA", -40)
        seed("GER", "ENG", -30)
        seed("GER", "SOV", -30)
        seed("GER", "CZE", -30)
        seed("GER", "AUT", 15)
        seed("GER", "HUN", 10)
        seed("GER", "ITA", 30)
        seed("FRA", "ITA", -20)
        seed("FRA", "ENG", 40)
        seed("FRA", "POL", 25)
        seed("ENG", "POL", 25)
        seed("ENG", "POR", 20)
        seed("SOV", "POL", -40)
        seed("SOV", "FIN", -30)
        seed("SOV", "BAL", -30)
        seed("SOV", "TUR", -20)
        seed("ITA", "GRE", -20)
        seed("ITA", "YUG", -20)
        seed("HUN", "ROM", -30)
        seed("BUL", "YUG", -20)
        seed("BUL", "GRE", -15)
        seed("GRE", "TUR", -30)
        seed("DEN", "GER", -5)
        seed("NOR", "GER", -15)
    }

    fun relation(a: String, b: String): Int {
        if (a == b) return 100
        return relations[relationKey(a, b)] ?: 0
    }

    private fun addRelation(a: String, b: String, delta: Int) {
        if (a == b) return
        val key = relationKey(a, b)
        relations[key] = ((relations[key] ?: 0) + delta).coerceIn(-100, 100)
    }

    fun factionName(factionId: String?): String = when (factionId) {
        "axis" -> "轴心国"
        "allies" -> "同盟国"
        "comintern" -> "共产国际"
        else -> "无阵营"
    }

    fun factionLeader(factionId: String): String? = when (factionId) {
        "axis" -> "GER"
        "allies" -> "ENG"
        "comintern" -> "SOV"
        else -> null
    }

    fun factionMembersOf(tag: String): List<String> {
        val fid = countries[tag]?.faction ?: return emptyList()
        return countries.values
            .filter { it.alive && it.faction == fid && it.tag != tag }
            .map { it.tag }
    }

    /**
     * 宣战后自动拉入双方阵营成员参战（集体防御），并调整关系。
     */
    private fun declareWarWithAllies(a: String, b: String): Boolean {
        if (!declareWar(a, b)) return false
        val sideA = (listOf(a) + factionMembersOf(a)).filter { countries[it]?.alive == true }
        val sideB = (listOf(b) + factionMembersOf(b)).filter { countries[it]?.alive == true }
        for (x in sideA) countries[x]?.let { it.warSupport = minOf(100f, it.warSupport + 5f) }
        for (y in sideB) countries[y]?.let { it.warSupport = minOf(100f, it.warSupport + 8f) }
        for (x in sideA) {
            for (y in sideB) {
                if (x == y) continue
                if (countries[x]?.alive != true || countries[y]?.alive != true) continue
                declareWar(x, y)
                addRelation(x, y, -50)
            }
        }
        if (playerTag in sideA) {
            for (y in sideB) {
                if (y == b || y == playerTag) continue
                log("${countries[y]?.name ?: y}加入战争，向${player.name}宣战！")
            }
        }
        if (playerTag in sideB) {
            for (x in sideA) {
                if (x == a || x == playerTag) continue
                log("${countries[x]?.name ?: x}加入战争，向${player.name}宣战！")
            }
        }
        return true
    }

    fun playerImproveRelations(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (!target.alive || targetTag == playerTag) {
            playerMsg("无法改善与该国的关系。")
            return false
        }
        if (player.politicalPower < 15f) {
            playerMsg("政治点数不足，改善关系需要15政治点。")
            return false
        }
        if (relation(playerTag, targetTag) >= 100) {
            playerMsg("与${target.name}的关系已达上限。")
            return false
        }
        player.politicalPower -= 15f
        addRelation(playerTag, targetTag, 15)
        playerMsg("与${target.name}的关系提升至${relation(playerTag, targetTag)}。")
        return true
    }

    fun playerInviteToFaction(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (targetTag == playerTag || !target.alive) return false
        if (target.faction != null) {
            playerMsg("${target.name}已加入${factionName(target.faction)}。")
            return false
        }
        if (atWar(playerTag, targetTag)) {
            playerMsg("与${target.name}处于战争状态，无法邀请。")
            return false
        }
        val fid = player.faction ?: "axis"
        val rel = relation(playerTag, targetTag)
        if (rel < 20) {
            playerMsg("${target.name}拒绝加入：关系不足（当前${rel}，需要20），可先改善关系。")
            return false
        }
        if (player.politicalPower < 30f) {
            playerMsg("政治点数不足，邀请入阵营需要30政治点。")
            return false
        }
        player.politicalPower -= 30f
        target.faction = fid
        addRelation(playerTag, targetTag, 15)
        playerMsg("${target.name}加入${factionName(fid)}！")
        return true
    }

    /** 国家灭亡时：成员退出阵营；阵营领袖灭亡则阵营瓦解。 */
    private fun removeFromFactionOnDeath(c: Country) {
        val fid = c.faction ?: return
        c.faction = null
        if (factionLeader(fid) == c.tag) {
            for (other in countries.values) {
                if (other.tag != c.tag && other.alive && other.faction == fid) other.faction = null
            }
            if (c.tag != playerTag) log("${factionName(fid)}阵营瓦解。")
        }
    }

    // ---------------------------------------------------------------- commands

    fun trainDivision(tag: String, type: UnitType): Boolean {
        return trainDivisionByTemplate(tag, if (type == UnitType.INF) "inf_basic" else "armor")
    }

    fun trainDivisionByTemplate(tag: String, templateId: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        val template = Content.template(templateId) ?: return false
        val type = template.category
        if (c.trainingQueue.size >= 4) {
            if (tag == playerTag) playerMsg("训练队列已满，最多同时训练4个师。")
            return false
        }
        if (c.manpower < template.manpower) {
            if (tag == playerTag) playerMsg("人力不足，无法训练${template.name}。")
            return false
        }
        if (c.equipment < template.equipment) {
            if (tag == playerTag) playerMsg("装备不足，无法训练${template.name}。")
            return false
        }
        c.manpower -= template.manpower
        c.equipment -= template.equipment
        val days = ceil(
            template.trainDays * (1.1f - 0.2f * c.warSupport / 100f) *
                (1f - 0.05f * c.conscriptionLaw)
        ).toInt().coerceAtLeast(1)
        c.trainingQueue.add(TrainingItem(type, templateId, days * 24))
        if (tag == playerTag) playerMsg("开始训练${template.name}，预计${days}天完成。")
        return true
    }

    fun buildFactory(tag: String, military: Boolean): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        val cost = 150f
        if (c.construction < cost) {
            if (tag == playerTag) playerMsg("建设点不足，需要${cost.toInt()}建设点。")
            return false
        }
        c.construction -= cost
        if (military) c.milFactories++ else c.civFactories++
        if (tag == playerTag) playerMsg("新${if (military) "军用" else "民用"}工厂落成。")
        return true
    }

    fun buildAircraft(tag: String, fighter: Boolean): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        val cost = if (fighter) 80 else 120
        if (c.equipment < cost) {
            if (tag == playerTag) {
                playerMsg("装备不足，生产${if (fighter) "战斗机" else "轰炸机"}需要${cost}装备。")
            }
            return false
        }
        c.equipment -= cost
        if (fighter) c.fighters++ else c.bombers++
        val region = primaryAirRegion(c)
        val deployed = c.airDeployed.getOrPut(region) { intArrayOf(0, 0) }
        if (fighter) deployed[0]++ else deployed[1]++
        c.airMissions.putIfAbsent(region, "superiority")
        if (tag == playerTag) {
            playerMsg("${if (fighter) "战斗机" else "轰炸机"}中队服役（共${if (fighter) c.fighters else c.bombers}）。")
        }
        return true
    }

    fun buildWarship(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.construction < 100f || c.equipment < 80) {
            if (tag == playerTag) playerMsg("建造战舰需要100建设点和80装备。")
            return false
        }
        c.construction -= 100f
        c.equipment -= 80
        c.warships++
        val zone = primaryNavalZone(c)
        c.navyDeployed[zone] = (c.navyDeployed[zone] ?: 0) + 1
        c.navalMissions.putIfAbsent(zone, "patrol")
        if (tag == playerTag) playerMsg("新战舰下水，舰队规模达到${c.warships}。")
        return true
    }

    // ---------------------------------------------------------------- air & navy regions

    private fun initAirNavyDeployments() {
        val regionIndices = Content.airRegionNames.indices.toSet()
        val zoneIndices = Content.navalZoneNames.indices.toSet()
        for (c in countries.values) {
            c.airDeployed.keys.retainAll(regionIndices)
            c.airMissions.keys.retainAll(regionIndices)
            c.navyDeployed.keys.retainAll(zoneIndices)
            c.navalMissions.keys.retainAll(zoneIndices)
            val airTotal = c.airDeployed.values.sumOf { it[0] + it[1] }
            if (airTotal == 0 && (c.fighters > 0 || c.bombers > 0)) {
                val region = provinces[c.capitalProvinceId]?.airRegion ?: 0
                c.airDeployed[region] = intArrayOf(c.fighters, c.bombers)
            }
            for (region in c.airDeployed.keys) {
                c.airMissions.putIfAbsent(region, "superiority")
            }
            if (c.navyDeployed.values.sum() == 0 && c.warships > 0) {
                val zone = Content.initialNavalZone(c.tag)
                c.navyDeployed[zone] = c.warships
            }
            for (zone in c.navyDeployed.keys) {
                c.navalMissions.putIfAbsent(zone, "patrol")
            }
        }
    }

    private fun primaryAirRegion(c: Country): Int {
        val existing = c.airDeployed.entries.firstOrNull { it.value[0] + it.value[1] > 0 }?.key
        if (existing != null) return existing
        return provinces[c.capitalProvinceId]?.airRegion ?: 0
    }

    private fun primaryNavalZone(c: Country): Int {
        val existing = c.navyDeployed.entries.firstOrNull { it.value > 0 }?.key
        return existing ?: Content.initialNavalZone(c.tag)
    }

    fun airDeployedOf(c: Country, region: Int): IntArray =
        c.airDeployed[region]?.copyOf() ?: intArrayOf(0, 0)

    fun airMissionOf(c: Country, region: Int): String =
        c.airMissions[region] ?: "superiority"

    fun navalMissionOf(c: Country, zone: Int): String =
        c.navalMissions[zone] ?: "patrol"

    fun hostileAirInRegion(tag: String, region: Int): IntArray {
        var fighters = 0
        var bombers = 0
        for (other in countries.values) {
            if (!other.alive || other.tag == tag || !atWar(tag, other.tag)) continue
            val dep = other.airDeployed[region] ?: continue
            fighters += dep[0]
            bombers += dep[1]
        }
        return intArrayOf(fighters, bombers)
    }

    fun hostileNavalInZone(tag: String, zone: Int): Int {
        var total = 0
        for (other in countries.values) {
            if (!other.alive || other.tag == tag || !atWar(tag, other.tag)) continue
            total += other.navyDeployed[zone] ?: 0
        }
        return total
    }

    fun deployAllAir(tag: String, region: Int): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (region !in Content.airRegionNames.indices) return false
        if (c.fighters + c.bombers <= 0) {
            if (tag == playerTag) playerMsg("没有可部署的飞机，请先在军工分页生产。")
            return false
        }
        c.airDeployed.clear()
        c.airDeployed[region] = intArrayOf(c.fighters, c.bombers)
        c.airMissions.putIfAbsent(region, "superiority")
        if (tag == playerTag) {
            playerMsg("空军全部部署至${Content.airRegionNames[region]}，任务：${Content.airMissionName(c.airMissions[region])}。")
        }
        return true
    }

    fun cycleAirMission(tag: String, region: Int): String? {
        val c = countries[tag] ?: return null
        if (region !in Content.airRegionNames.indices) return null
        val next = Content.nextAirMission(c.airMissions[region] ?: "superiority")
        c.airMissions[region] = next
        if (tag == playerTag) {
            playerMsg("${Content.airRegionNames[region]}空军任务：${Content.airMissionName(next)}。")
        }
        return next
    }

    fun deployAllNavy(tag: String, zone: Int): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (zone !in Content.navalZoneNames.indices) return false
        if (c.warships <= 0) {
            if (tag == playerTag) playerMsg("没有战舰，请先在军工分页建造舰队。")
            return false
        }
        c.navyDeployed.clear()
        c.navyDeployed[zone] = c.warships
        c.navalMissions.putIfAbsent(zone, "patrol")
        if (tag == playerTag) {
            playerMsg("舰队全部部署至${Content.navalZoneNames[zone]}，任务：${Content.navalMissionName(c.navalMissions[zone])}。")
        }
        return true
    }

    fun cycleNavalMission(tag: String, zone: Int): String? {
        val c = countries[tag] ?: return null
        if (zone !in Content.navalZoneNames.indices) return null
        val next = Content.nextNavalMission(c.navalMissions[zone] ?: "patrol")
        c.navalMissions[zone] = next
        if (tag == playerTag) {
            playerMsg("${Content.navalZoneNames[zone]}舰队任务：${Content.navalMissionName(next)}。")
        }
        return next
    }

    // ---------------------------------------------------------------- politics & laws

    private fun partySupport(c: Country, ideology: String): Float = when (ideology) {
        "democratic" -> c.supportDemocratic
        "fascist" -> c.supportFascist
        "communist" -> c.supportCommunist
        else -> c.supportNeutral
    }

    private fun setPartySupport(c: Country, ideology: String, value: Float) {
        val v = value.coerceIn(0f, 100f)
        when (ideology) {
            "democratic" -> c.supportDemocratic = v
            "fascist" -> c.supportFascist = v
            "communist" -> c.supportCommunist = v
            else -> c.supportNeutral = v
        }
    }

    fun rulingPartySupport(c: Country): Float = partySupport(c, c.ideology)

    fun supportOf(c: Country, ideology: String): Float = partySupport(c, ideology)

    /** 调整某党支持率，并把变化量按比例从其他政党中扣除/补充，保持总和 100。 */
    private fun adjustPartySupport(c: Country, ideology: String, delta: Float) {
        val old = partySupport(c, ideology)
        val newValue = (old + delta).coerceIn(0f, 100f)
        val actual = newValue - old
        if (actual == 0f) return
        val others = Content.ideologies.map { it.first }.filter { it != ideology }
        var othersTotal = 0f
        for (o in others) othersTotal += partySupport(c, o)
        if (othersTotal > 0f) {
            for (o in others) {
                val share = partySupport(c, o) / othersTotal
                setPartySupport(c, o, max(0f, partySupport(c, o) - actual * share))
            }
        }
        setPartySupport(c, ideology, newValue)
    }

    fun decisionImproveStability(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.stability >= 100f) {
            if (tag == playerTag) playerMsg("稳定度已经达到上限。")
            return false
        }
        if (c.politicalPower < 45f) {
            if (tag == playerTag) playerMsg("政治点数不足，改善稳定度需要45政治点。")
            return false
        }
        c.politicalPower -= 45f
        c.stability = minOf(100f, c.stability + 8f)
        if (tag == playerTag) log("决议：改善稳定度，稳定度提升至${c.stability.toInt()}%。")
        return true
    }

    fun decisionWarPropaganda(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.warSupport >= 100f) {
            if (tag == playerTag) playerMsg("战争支持度已经达到上限。")
            return false
        }
        if (c.politicalPower < 30f) {
            if (tag == playerTag) playerMsg("政治点数不足，战争宣传需要30政治点。")
            return false
        }
        c.politicalPower -= 30f
        c.warSupport = minOf(100f, c.warSupport + 8f)
        if (tag == playerTag) log("决议：战争宣传，战争支持度提升至${c.warSupport.toInt()}%。")
        return true
    }

    fun promoteRulingParty(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.politicalPower < 25f) {
            if (tag == playerTag) playerMsg("政治点数不足，政治宣传需要25政治点。")
            return false
        }
        c.politicalPower -= 25f
        adjustPartySupport(c, c.ideology, 5f)
        if (tag == playerTag) {
            log("决议：政治宣传，${Content.ideologyName(c.ideology)}支持率升至${rulingPartySupport(c).toInt()}%。")
        }
        return true
    }

    fun upgradeConscriptionLaw(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.conscriptionLaw >= 3) {
            if (tag == playerTag) playerMsg("兵役法案已达最高等级。")
            return false
        }
        if (c.politicalPower < 40f) {
            if (tag == playerTag) playerMsg("政治点数不足，升级兵役法案需要40政治点。")
            return false
        }
        c.politicalPower -= 40f
        c.conscriptionLaw++
        c.stability = max(0f, c.stability - 3f)
        c.warSupport = minOf(100f, c.warSupport + 3f)
        if (tag == playerTag) {
            log("法案通过：${Content.conscriptionLaws[c.conscriptionLaw]}。")
        }
        return true
    }

    fun upgradeEconomyLaw(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.economyLaw >= 3) {
            if (tag == playerTag) playerMsg("经济法案已达最高等级。")
            return false
        }
        if (c.politicalPower < 50f) {
            if (tag == playerTag) playerMsg("政治点数不足，升级经济法案需要50政治点。")
            return false
        }
        c.politicalPower -= 50f
        c.economyLaw++
        c.stability = max(0f, c.stability - 4f)
        if (tag == playerTag) {
            log("法案通过：${Content.economyLaws[c.economyLaw]}。")
        }
        return true
    }

    /** 民主国家每 4 年举行一次选举，按支持率决定执政党。 */
    private fun tickElections() {
        if (month != 1 || day != 1) return
        for (c in countries.values) {
            if (!c.alive || c.nextElectionYear == 0) continue
            if (year < c.nextElectionYear) continue
            // 稳定度过低时执政党流失支持，稳定度高时获得小幅加成
            if (c.stability < 35f) adjustPartySupport(c, c.ideology, -5f)
            else if (c.stability > 65f) adjustPartySupport(c, c.ideology, 2f)
            val top = Content.ideologies.maxByOrNull { partySupport(c, it.first) }?.first ?: c.ideology
            if (top != c.ideology) {
                c.ideology = top
                c.stability = max(0f, c.stability - 8f)
                if (c.tag == playerTag) {
                    log("选举结果：${Content.ideologyName(top)}成为执政党。")
                }
            } else if (c.tag == playerTag) {
                log("选举完成：${Content.ideologyName(c.ideology)}继续执政。")
            }
            c.nextElectionYear = if (c.ideology == "democratic") c.nextElectionYear + 4 else 0
        }
    }

    // ---------------------------------------------------------------- resources & trade

    fun resourceProductionOf(c: Country, resource: String): Int {
        var total = 0
        for (p in provinces) {
            if (p.controller == c.tag) total += p.resources[resource] ?: 0
        }
        return total
    }

    fun resourceProduction(c: Country): Map<String, Int> =
        Content.resourceIds.associateWith { resourceProductionOf(c, it) }

    fun resourceDemand(c: Country): Map<String, Int> {
        val mil = c.milFactories
        val airNavy = c.fighters + c.bombers + c.warships
        return mapOf(
            "steel" to ceil(mil * 0.6f).toInt(),
            "oil" to ceil((mil + airNavy) * 0.2f).toInt(),
            "rubber" to ceil(mil * 0.2f + airNavy * 0.15f).toInt(),
            "aluminum" to ceil(mil * 0.3f).toInt(),
            "tungsten" to ceil(mil * 0.15f).toInt(),
            "chromium" to ceil(mil * 0.1f).toInt()
        )
    }

    fun resourceDemandOf(c: Country, resource: String): Int =
        resourceDemand(c)[resource] ?: 0

    fun resourceImports(c: Country, resource: String): Int {
        var total = 0
        for (d in c.tradeDeals) if (d.resource == resource) total += d.amount
        return total
    }

    fun resourceExports(c: Country, resource: String): Int {
        var total = 0
        for (other in countries.values) {
            for (d in other.tradeDeals) {
                if (d.partner == c.tag && d.resource == resource) total += d.amount
            }
        }
        return total
    }

    private fun tradeSurplus(c: Country, resource: String): Int =
        resourceProductionOf(c, resource) - resourceDemandOf(c, resource) - resourceExports(c, resource)

    fun tradeSurplusOf(tag: String, resource: String): Int {
        val c = countries[tag] ?: return 0
        return tradeSurplus(c, resource)
    }

    /** 资源满足率 0..1：生产 + 进口 对 需求的覆盖比例，直接影响工厂产出。 */
    fun resourceCoverage(c: Country): Float {
        val demand = resourceDemand(c)
        var total = 0f
        var met = 0f
        for (resource in Content.resourceIds) {
            val need = demand[resource] ?: 0
            if (need <= 0) continue
            total += need
            val available = resourceProductionOf(c, resource) + resourceImports(c, resource)
            met += minOf(need, available).toFloat()
        }
        return if (total <= 0f) 1f else met / total
    }

    fun tradeImport(tag: String, resource: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (resource !in Content.resourceIds) return false
        if (c.politicalPower < 10f) {
            if (tag == playerTag) playerMsg("政治点数不足，签订贸易协定需要10政治点。")
            return false
        }
        if (c.tradeDeals.size >= c.civFactories) {
            if (tag == playerTag) playerMsg("民用工厂不足，无法再占用工厂进行贸易。")
            return false
        }
        val partner = countries.values
            .filter {
                it.alive && it.tag != tag && !atWar(tag, it.tag) &&
                    relation(tag, it.tag) >= -20 && tradeSurplus(it, resource) >= 1
            }
            .maxByOrNull { tradeSurplus(it, resource) }
        if (partner == null) {
            if (tag == playerTag) {
                playerMsg("没有愿意出口${Content.resourceNames[resource] ?: resource}的国家（需关系≥-20且未交战）。")
            }
            return false
        }
        val amount = minOf(3, tradeSurplus(partner, resource))
        c.politicalPower -= 10f
        c.tradeDeals.add(TradeDeal(resource, partner.tag, amount))
        addRelation(tag, partner.tag, 2)
        if (tag == playerTag) {
            log("贸易协定：从${partner.name}进口${Content.resourceNames[resource] ?: resource}${amount}（占用1民工）。")
        }
        return true
    }

    fun cancelLastTrade(tag: String): Boolean {
        val c = countries[tag] ?: return false
        if (c.tradeDeals.isEmpty()) {
            if (tag == playerTag) playerMsg("当前没有贸易协定。")
            return false
        }
        val deal = c.tradeDeals.removeAt(c.tradeDeals.size - 1)
        if (tag == playerTag) {
            log("已取消一笔${Content.resourceNames[deal.resource] ?: deal.resource}贸易（释放1民工）。")
        }
        return true
    }

    // ---------------------------------------------------------------- armies / battle plans

    fun createArmy(tag: String): Int? {
        val c = countries[tag] ?: return null
        if (!c.alive) return null
        if (c.armies.size >= 8) {
            if (tag == playerTag) playerMsg("最多只能编成8个集团军。")
            return null
        }
        val id = (1..8).firstOrNull { id -> c.armies.none { it.id == id } } ?: return null
        val army = Army(id, "第${id}集团军")
        c.armies.add(army)
        ensureGeneral(tag, army)
        if (tag == playerTag) playerMsg("${army.name}成立，任命${army.generalName}为将领。")
        return id
    }

    fun assignProvinceToArmy(tag: String, armyId: Int, provinceId: Int): Int {
        val c = countries[tag] ?: return 0
        if (!c.alive) return 0
        if (armyId == 0) {
            if (tag == playerTag) playerMsg("请先在编队分页启用一个集团军。")
            return 0
        }
        val army = c.armies.firstOrNull { it.id == armyId } ?: return 0
        val own = divisions.filter {
            it.owner == tag && it.province == provinceId && it.isAlive
        }
        if (own.isEmpty()) {
            if (tag == playerTag) playerMsg("选中的省份没有己方部队。")
            return 0
        }
        for (d in own) d.armyId = armyId
        if (tag == playerTag) playerMsg("已将${own.size}个师编入${army.name}。")
        return own.size
    }

    fun toggleArmyAutoAttack(tag: String, armyId: Int): Boolean {
        val c = countries[tag] ?: return false
        val army = c.armies.firstOrNull { it.id == armyId } ?: return false
        army.autoAttack = !army.autoAttack
        if (tag == playerTag) {
            playerMsg("${army.name} 自动进攻：${if (army.autoAttack) "开启" else "关闭"}。")
        }
        return army.autoAttack
    }

    fun cycleArmyPlan(tag: String, armyId: Int): String? {
        val c = countries[tag] ?: return null
        val army = c.armies.firstOrNull { it.id == armyId } ?: return null
        army.plan = when (army.plan) {
            "garrison" -> "offensive"
            "offensive" -> "spearhead"
            else -> "garrison"
        }
        if (tag == playerTag) {
            playerMsg("${army.name} 作战计划：${Content.planName(army.plan)}。")
        }
        return army.plan
    }

    fun trainArmyGeneral(tag: String, armyId: Int): Boolean {
        val c = countries[tag] ?: return false
        val army = c.armies.firstOrNull { it.id == armyId } ?: return false
        if (c.politicalPower < 25f) {
            if (tag == playerTag) playerMsg("政治点数不足，将领授勋需要25政治点。")
            return false
        }
        c.politicalPower -= 25f
        if (army.generalLevel <= 0) ensureGeneral(tag, army)
        army.generalXp += 60f
        processGeneralLevelUps(tag, army)
        if (tag == playerTag) {
            playerMsg("将领授勋：${army.generalName} Lv${army.generalLevel}，经验${army.generalXp.toInt()}。")
        }
        return true
    }

    private fun ensureGeneral(tag: String, army: Army) {
        if (army.generalLevel > 0) return
        val c = countries[tag] ?: return
        val used = c.armies.filter { it !== army }.map { it.generalName }.toSet()
        var name = Content.generalNameFor(tag, army.id)
        if (name in used) name = "$name·${army.id}"
        army.generalName = name
        val seed = tag.sumOf { it.code } + army.id * 17
        army.generalAttack = 1 + seed % 4
        army.generalDefense = 1 + (seed / 5) % 4
        army.generalPlanning = 1 + (seed / 7) % 4
        army.generalLogistics = 1 + (seed / 11) % 4
        army.generalLevel = 1
        army.generalXp = 0f
        army.generalTraits.clear()
        army.generalTraits.add(Content.generalTraits[seed % Content.generalTraits.size].id)
    }

    private fun processGeneralLevelUps(tag: String, army: Army) {
        while (army.generalLevel > 0 && army.generalLevel < 5 && army.generalXp >= army.generalLevel * 100f) {
            army.generalXp -= army.generalLevel * 100f
            army.generalLevel++
            val available = Content.generalTraits.filter { it.id !in army.generalTraits }
            val trait = available.randomOrNull()
            if (trait != null) {
                army.generalTraits.add(trait.id)
                if (tag == playerTag) {
                    log("${army.generalName}晋升 Lv${army.generalLevel}，获得特质：${trait.name}。")
                }
            }
        }
    }

    private fun grantArmyXp(tag: String, divisions: List<Division>, amount: Float) {
        val c = countries[tag] ?: return
        val ids = divisions.filter { it.armyId != 0 }.map { it.armyId }.toSet()
        for (id in ids) {
            val army = c.armies.firstOrNull { it.id == id } ?: continue
            if (army.generalLevel <= 0) continue
            army.generalXp += amount
            processGeneralLevelUps(tag, army)
        }
    }

    private fun armyOf(d: Division): Army? {
        if (d.armyId == 0) return null
        val army = countries[d.owner]?.armies?.firstOrNull { it.id == d.armyId } ?: return null
        return if (army.generalLevel > 0) army else null
    }

    private fun generalAttackBonus(d: Division): Float {
        val army = armyOf(d) ?: return 0f
        var bonus = army.generalAttack * 0.03f
        val planAttack = army.plan == "offensive" || army.plan == "spearhead"
        if (planAttack) bonus += army.generalPlanning * 0.03f
        for (tid in army.generalTraits) {
            val t = Content.traitById(tid) ?: continue
            bonus += t.attack
            if (d.type == UnitType.INF) bonus += t.infantryAttack else bonus += t.armorAttack
            if (planAttack) bonus += t.planning
        }
        if (army.plan == "spearhead") bonus += 0.10f
        return bonus
    }

    private fun generalDefenseBonus(d: Division): Float {
        val army = armyOf(d) ?: return 0f
        var bonus = army.generalDefense * 0.03f
        for (tid in army.generalTraits) {
            val t = Content.traitById(tid) ?: continue
            bonus += t.defense
        }
        if (army.plan == "garrison") bonus += 0.15f
        return bonus
    }

    private fun generalSpeedBonus(d: Division): Float {
        val army = armyOf(d) ?: return 0f
        var bonus = 0f
        for (tid in army.generalTraits) {
            val t = Content.traitById(tid) ?: continue
            bonus += t.speed
        }
        if (army.plan == "spearhead") bonus += 0.15f
        return bonus
    }

    private fun generalOrgRecoveryBonus(d: Division): Float {
        val army = armyOf(d) ?: return 0f
        var bonus = army.generalLogistics * 0.2f
        for (tid in army.generalTraits) {
            val t = Content.traitById(tid) ?: continue
            bonus += t.orgRecovery
        }
        return bonus
    }

    fun playerDeclareWar(targetTag: String): Boolean {
        if (targetTag == playerTag) return false
        if (countries[targetTag]?.alive != true) return false
        if (atWar(playerTag, targetTag)) {
            playerMsg("已经与${countries[targetTag]?.name ?: targetTag}处于战争状态。")
            return false
        }
        val hasGoal = player.warGoals.contains(targetTag)
        val cost = if (hasGoal) 0f else 50f
        if (player.politicalPower < cost) {
            playerMsg(
                "政治点数不足，宣战需要${cost.toInt()}政治点" +
                    if (!hasGoal) "，也可以先花25政治点正当化战争目标。" else "。"
            )
            return false
        }
        if (hasGoal) {
            player.warGoals.remove(targetTag)
            playerMsg("依据战争目标，${player.name}向${countries[targetTag]?.name ?: targetTag}宣战！")
        } else {
            player.politicalPower -= 50f
            playerMsg("${player.name}向${countries[targetTag]?.name ?: targetTag}宣战！")
        }
        declareWarWithAllies(playerTag, targetTag)
        return true
    }

    fun playerJustifyWarGoal(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (!target.alive || targetTag == playerTag) {
            playerMsg("无法对该国正当化战争目标。")
            return false
        }
        if (atWar(playerTag, targetTag)) {
            playerMsg("已经与该国处于战争状态。")
            return false
        }
        if (targetTag in player.warGoals) {
            playerMsg("已经拥有对${target.name}的战争目标。")
            return false
        }
        if (player.politicalPower < 25f) {
            playerMsg("政治点数不足，正当化战争目标需要25政治点。")
            return false
        }
        player.politicalPower -= 25f
        player.warGoals.add(targetTag)
        tension = (tension + 5).coerceAtMost(100)
        addRelation(playerTag, targetTag, -20)
        playerMsg("已正当化对${target.name}的战争目标（花费25政治点），现在可以直接宣战。")
        return true
    }

    fun isCountryAtWar(tag: String): Boolean =
        wars.any { it.split("|").contains(tag) }

    fun intelLevel(tag: String, target: String): Float =
        countries[tag]?.intelOn?.get(target) ?: 0f

    private fun intelCombatBonus(ownerTag: String, targetTag: String): Float {
        val lv = intelLevel(ownerTag, targetTag)
        var bonus = 0f
        if (lv >= 50f) bonus += 0.05f
        if (lv >= 90f) bonus += 0.05f
        return bonus
    }

    fun playerGuarantee(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (!target.alive || targetTag == playerTag) {
            playerMsg("无法保障该国独立。")
            return false
        }
        if (atWar(playerTag, targetTag)) {
            playerMsg("正在与该国交战，无法保障其独立。")
            return false
        }
        if (targetTag in player.guarantees) {
            playerMsg("已经在保障${target.name}的独立。")
            return false
        }
        if (player.politicalPower < 25f) {
            playerMsg("政治点数不足，保障独立需要25政治点。")
            return false
        }
        player.politicalPower -= 25f
        player.guarantees.add(targetTag)
        addRelation(playerTag, targetTag, 10)
        tension = (tension + 3).coerceAtMost(100)
        playerMsg("已保障${target.name}的独立：该国被攻击时你将自动参战。")
        return true
    }

    fun playerSendVolunteers(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (!target.alive || targetTag == playerTag) return false
        if (atWar(playerTag, targetTag)) {
            playerMsg("不能向交战国派遣志愿军。")
            return false
        }
        if (!isCountryAtWar(targetTag)) {
            playerMsg("只有正在交战的国家才能接受志愿军。")
            return false
        }
        if (player.politicalPower < 20f) {
            playerMsg("政治点数不足，派遣志愿军需要20政治点。")
            return false
        }
        if (player.manpower < 1000 || player.equipment < 100) {
            playerMsg("人力或装备不足，派遣志愿军需要1000人力和100装备。")
            return false
        }
        player.politicalPower -= 20f
        player.manpower -= 1000
        player.equipment -= 100
        spawnDivision(targetTag, UnitType.INF)
        addRelation(playerTag, targetTag, 15)
        playerMsg("志愿军：${player.name}向${target.name}派出1个步兵师（消耗1000人力、100装备）。")
        return true
    }

    fun playerLendLease(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (!target.alive || targetTag == playerTag) return false
        if (atWar(playerTag, targetTag)) {
            playerMsg("不能向交战国提供租借援助。")
            return false
        }
        if (player.politicalPower < 15f) {
            playerMsg("政治点数不足，租借援助需要15政治点。")
            return false
        }
        if (player.equipment < 100) {
            playerMsg("装备不足，至少需要100装备才能提供租借援助。")
            return false
        }
        player.politicalPower -= 15f
        player.equipment -= 100
        target.equipment += 100
        addRelation(playerTag, targetTag, 10)
        playerMsg("租借法案：向${target.name}输送100装备。")
        return true
    }

    fun playerIntelOperation(targetTag: String): Boolean {
        val target = countries[targetTag] ?: return false
        if (!target.alive || targetTag == playerTag) return false
        if (player.politicalPower < 20f) {
            playerMsg("政治点数不足，情报渗透需要20政治点。")
            return false
        }
        val current = player.intelOn[targetTag] ?: 0f
        if (current >= 100f) {
            playerMsg("对${target.name}的情报网络已满100%。")
            return false
        }
        player.politicalPower -= 20f
        val next = (current + 25f).coerceAtMost(100f)
        player.intelOn[targetTag] = next
        playerMsg("情报渗透：对${target.name}的情报网络提升至${next.toInt()}%。")
        return true
    }

    /** 停战：双方按停战时的实际控制线划分领土，并结束战争。 */
    fun playerMakePeace(targetTag: String): Boolean {
        if (!atWar(playerTag, targetTag)) {
            playerMsg("当前没有与${countries[targetTag]?.name ?: targetTag}交战。")
            return false
        }
        if (player.politicalPower < 80f) {
            playerMsg("政治点数不足，停战需要80政治点。")
            return false
        }
        player.politicalPower -= 80f
        makePeace(playerTag, targetTag)
        playerMsg("与${countries[targetTag]?.name ?: targetTag}签订停战协定：双方按现有控制线划分领土。")
        return true
    }

    fun makePeace(a: String, b: String) {
        if (!atWar(a, b)) return
        val key = warKey(a, b)
        wars.remove(key)
        warDays.remove(key)
        relations[relationKey(a, b)] = -20
        // 当前被对方占领的省份，在停战后正式割让给占领方。
        for (p in provinces) {
            if (p.owner == a && p.controller == b) {
                p.owner = b
            } else if (p.owner == b && p.controller == a) {
                p.owner = a
            }
        }
        sanitizeOrders()
    }

    /** 领土 / 战争状态变化后，清理失效的行军路径、战斗目标和战斗。 */
    private fun sanitizeOrders() {
        for (d in divisions) {
            if (!d.isAlive) continue
            if (d.battleTarget != -1) {
                val t = provinces[d.battleTarget]
                if (t.controller == d.owner || !atWar(d.owner, t.controller)) {
                    d.battleTarget = -1
                    d.progress = 0f
                    d.path.clear()
                }
            }
            if (d.path.isNotEmpty()) {
                val blocked = d.path.indexOfFirst {
                    val c = provinces[it].controller
                    c != d.owner && !atWar(d.owner, c)
                }
                if (blocked == 0) {
                    d.path.clear()
                    d.progress = 0f
                } else if (blocked > 0) {
                    d.path.subList(blocked, d.path.size).clear()
                }
            }
        }
        battles.removeAll { b ->
            val t = provinces[b.targetProvince]
            t.controller == b.attackerOwner || !atWar(b.attackerOwner, t.controller)
        }
    }

    // ---------------------------------------------------------------- surrender

    private fun checkSurrenders() {
        if (gameOver) return
        for (c in countries.values) {
            if (!c.alive) continue
            val core = provinces.filter { it.owner == c.tag }
            if (core.isEmpty()) {
                surrenderCountry(c)
                if (gameOver) return
                continue
            }
            if (provinces[c.capitalProvinceId].controller == c.tag) continue
            var total = 0
            var held = 0
            for (p in core) {
                total += p.victoryPoints
                if (p.controller == c.tag) held += p.victoryPoints
            }
            if (total <= 0) continue
            val lostShare = 1f - held.toFloat() / total
            val threshold = 0.6f + 0.2f * (c.warSupport / 100f)
            if (lostShare >= threshold || held == 0) surrenderCountry(c)
            if (gameOver) return
        }
    }

    private fun surrenderCountry(c: Country) {
        if (!c.alive) return
        val tag = c.tag
        val capital = provinces[c.capitalProvinceId]
        var victor: String? = null
        if (capital.controller != tag && atWar(tag, capital.controller)) {
            victor = capital.controller
        } else {
            val score = HashMap<String, Int>()
            for (p in provinces) {
                if (p.owner == tag && p.controller != tag && atWar(tag, p.controller)) {
                    score[p.controller] = (score[p.controller] ?: 0) + p.victoryPoints
                }
            }
            victor = score.maxByOrNull { it.value }?.key
        }

        // 玩家打赢时先不开分赃大会，交给和平会议选择吞并或傀儡
        val playerVictory = tag != playerTag && victor == playerTag && player.alive
        if (playerVictory && pendingPeaceTag == null) {
            c.alive = false
            removeFromFactionOnDeath(c)
            c.tradeDeals.clear()
            removeTradesWith(tag)
            c.trainingQueue.clear()
            divisions.removeAll { it.owner == tag }
            removeWarsWith(tag)
            sanitizeOrders()
            pendingPeaceTag = tag
            speed = 0
            log("${c.name}已投降，和平会议即将召开。")
            return
        }

        // 被敌国控制的省份归控制者；其余仍由自己控制的省份归战胜国。
        for (p in provinces) {
            if (p.owner != tag) continue
            val ctrl = p.controller
            if (ctrl != tag && countries[ctrl]?.alive == true) {
                p.owner = ctrl
            } else if (victor != null) {
                p.owner = victor
                p.controller = victor
            }
            p.resistance = 0f
            p.resistanceAlerted = false
        }
        c.alive = false
        removeFromFactionOnDeath(c)
        c.tradeDeals.clear()
        removeTradesWith(tag)
        c.trainingQueue.clear()
        divisions.removeAll { it.owner == tag }
        removeWarsWith(tag)
        sanitizeOrders()

        if (tag == playerTag) {
            gameOver = true
            speed = 0
            log("${c.name}已投降，战争结束。")
        } else {
            val victorName = victor?.let { countries[it]?.name } ?: "战胜国"
            log("${c.name}已投降，其领土被${victorName}吞并。")
            tension = (tension + 5).coerceAtMost(100)
        }
    }

    /**
     * 和平会议：option 0 = 吞并，option 1 = 扶植傀儡国。
     */
    fun resolvePeace(option: Int): Boolean {
        val tag = pendingPeaceTag ?: return false
        val c = countries[tag] ?: run {
            pendingPeaceTag = null
            return false
        }
        pendingPeaceTag = null
        if (option == 1) {
            c.alive = true
            for (p in provinces) {
                if (p.owner == tag) {
                    p.controller = tag
                    p.resistance = 0f
                    p.resistanceAlerted = false
                }
            }
            c.faction = player.faction ?: "axis"
            c.ideology = player.ideology
            addRelation(playerTag, tag, 80)
            relocateForeignDivisionsFrom(tag)
            sanitizeOrders()
            playerMsg("和平会议：${c.name}成为傀儡国，加入${factionName(c.faction)}。")
        } else {
            for (p in provinces) {
                if (p.owner != tag) continue
                val ctrl = p.controller
                if (ctrl != tag && countries[ctrl]?.alive == true) {
                    p.owner = ctrl
                } else {
                    p.owner = playerTag
                    p.controller = playerTag
                }
                p.resistance = 0f
                p.resistanceAlerted = false
            }
            c.alive = false
            removeFromFactionOnDeath(c)
            c.tradeDeals.clear()
            removeTradesWith(tag)
            sanitizeOrders()
            playerMsg("和平会议：${player.name}吞并了${c.name}。")
            tension = (tension + 5).coerceAtMost(100)
        }
        return true
    }

    private fun relocateForeignDivisionsFrom(tag: String) {
        for (d in divisions) {
            if (d.owner == tag || !d.isAlive) continue
            val p = provinces.getOrNull(d.province) ?: continue
            if (p.owner != tag) continue
            val owner = countries[d.owner] ?: continue
            val home = provinces.getOrNull(owner.capitalProvinceId) ?: continue
            if (home.controller == d.owner) {
                d.province = home.id
                d.path.clear()
                d.battleTarget = -1
                d.progress = 0f
            }
        }
    }

    // ---------------------------------------------------------------- focus / research / events

    private fun dateAtLeast(y: Int, m: Int, d: Int): Boolean =
        year > y || (year == y && (month > m || (month == m && day >= d)))

    fun startFocus(tag: String, id: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        if (c.currentFocus != null) {
            if (tag == playerTag) playerMsg("已有正在进行的国策。")
            return false
        }
        val def = Content.focus(id) ?: return false
        if (def.ownerTag != null && def.ownerTag != tag) {
            if (tag == playerTag) playerMsg("这是${countries[def.ownerTag]?.name ?: def.ownerTag}专属的历史国策。")
            return false
        }
        if (id in c.completedFocuses) {
            if (tag == playerTag) playerMsg("该国策已经完成。")
            return false
        }
        if (def.prereq != null && def.prereq !in c.completedFocuses) {
            if (tag == playerTag) {
                playerMsg("需要先完成国策：${Content.focus(def.prereq)?.name ?: def.prereq}")
            }
            return false
        }
        c.currentFocus = id
        c.focusProgressDays = 0
        if (tag == playerTag) playerMsg("开始国策：${def.name}（${def.days}天）")
        return true
    }

    private fun tickFocuses() {
        for (c in countries.values) {
            if (!c.alive) continue
            val id = c.currentFocus ?: continue
            val def = Content.focus(id)
            if (def == null) {
                c.currentFocus = null
                continue
            }
            c.focusProgressDays++
            if (c.focusProgressDays >= def.days) {
                c.completedFocuses.add(id)
                c.currentFocus = null
                c.focusProgressDays = 0
                applyFocusEffect(c, id)
                if (c.tag == playerTag) log("国策完成：${def.name}")
            }
        }
    }

    private fun applyFocusEffect(c: Country, id: String) {
        when (id) {
            "four_year_plan" -> {
                c.milFactories += 2
                c.construction += 50f
            }
            "rearmament" -> {
                c.milFactories += 2
                c.equipment += 200
            }
            "infrastructure" -> c.civFactories += 2
            "industrial_integration" -> {
                c.civFactories += 1
                c.milFactories += 1
            }
            "military_industry" -> {
                c.milFactories += 2
                c.equipment += 300
            }
            "conscription" -> c.manpower += 50_000
            "armor_doctrine" -> {
                c.armorAttackBonus += 0.15f
                c.armorDefenseBonus += 0.10f
            }
            "total_mobilization" -> {
                c.manpower += 100_000
                c.constructionSpeed += 0.10f
            }
            "rhineland_focus" -> {
                c.politicalPower += 20f
                c.warSupport = (c.warSupport + 5f).coerceAtMost(100f)
                tension = (tension + 5).coerceAtMost(100)
            }
            "anschluss_focus" -> {
                val aut = countries["AUT"]
                if (aut != null && aut.alive && !atWar(c.tag, "AUT")) {
                    annexCountry(c.tag, aut)
                    if (c.tag == playerTag) log("德奥合并完成：${aut.name}并入${c.name}。")
                    tension = (tension + 5).coerceAtMost(100)
                } else {
                    c.politicalPower += 25f
                }
            }
            "sudetenland_focus" -> {
                val cze = countries["CZE"]
                if (cze != null && cze.alive && !atWar(c.tag, "CZE")) {
                    val target = provinces.firstOrNull { it.name == "布拉迪斯拉发" }
                    if (target != null && target.owner == "CZE") {
                        target.owner = c.tag
                        target.controller = c.tag
                        target.resistance = 0f
                    }
                    addRelation(c.tag, "CZE", -40)
                    tension = (tension + 10).coerceAtMost(100)
                } else {
                    c.politicalPower += 25f
                }
            }
            "danzig_focus" -> {
                val pol = countries["POL"]
                if (pol != null && pol.alive && !atWar(c.tag, "POL")) {
                    c.warGoals.add("POL")
                    c.warSupport = (c.warSupport + 5f).coerceAtMost(100f)
                    tension = (tension + 5).coerceAtMost(100)
                    if (c.tag == playerTag) log("已获得对波兰的战争目标，可直接宣战。")
                } else {
                    c.politicalPower += 20f
                }
            }
        }
    }

    fun startResearch(tag: String, techId: String): Boolean {
        val c = countries[tag] ?: return false
        if (!c.alive) return false
        val def = Content.tech(techId) ?: return false
        if (techId in c.completedTechs) {
            if (tag == playerTag) playerMsg("该科技已经研究完成。")
            return false
        }
        if (c.researchQueue.any { it.techId == techId }) {
            if (tag == playerTag) playerMsg("该科技正在研究中。")
            return false
        }
        if (c.researchQueue.size >= 2) {
            if (tag == playerTag) playerMsg("科研槽已满（最多同时研究2项）。")
            return false
        }
        if (def.prereq != null && def.prereq !in c.completedTechs) {
            if (tag == playerTag) {
                playerMsg("需要先研究：${Content.tech(def.prereq)?.name ?: def.prereq}")
            }
            return false
        }
        val days = ceil(def.days / c.researchSpeed).toInt().coerceAtLeast(1)
        c.researchQueue.add(ResearchItem(techId, days))
        if (tag == playerTag) playerMsg("开始研究：${def.name}（${days}天）")
        return true
    }

    private fun tickResearch() {
        for (c in countries.values) {
            if (!c.alive) continue
            val it = c.researchQueue.iterator()
            while (it.hasNext()) {
                val item = it.next()
                item.daysLeft--
                if (item.daysLeft <= 0) {
                    it.remove()
                    c.completedTechs.add(item.techId)
                    applyTechEffect(c, item.techId)
                    if (c.tag == playerTag) {
                        log("科研完成：${Content.tech(item.techId)?.name ?: item.techId}")
                    }
                }
            }
        }
    }

    private fun applyTechEffect(c: Country, id: String) {
        when (id) {
            "wep1" -> c.infantryAttackBonus += 0.15f
            "wep2" -> {
                c.infantryAttackBonus += 0.15f
                c.infantryDefenseBonus += 0.10f
            }
            "arm1" -> c.armorAttackBonus += 0.20f
            "arm2" -> {
                c.armorAttackBonus += 0.20f
                c.armorDefenseBonus += 0.15f
            }
            "ind1", "ind2" -> c.factoryOutput += 0.15f
            "con1" -> c.constructionSpeed += 0.15f
            "res1" -> c.researchSpeed += 0.15f
            "doc1" -> c.infantryDefenseBonus += 0.10f
        }
    }

    fun currentFocusProgress(c: Country): Int =
        c.currentFocus?.let { Content.focus(it)?.days }?.let { c.focusProgressDays.coerceAtMost(it) } ?: 0

    fun resolveEvent(option: Int) {
        val ev = pendingEvent ?: return
        if (option !in ev.options.indices) return
        pendingEvent = null
        applyEventEffect(ev.id, option)
        log("事件「${ev.title}」：选择「${ev.options[option].label}」")
    }

    private fun applyEventEffect(id: String, option: Int) {
        val c = player
        when (id) {
            "rhineland" -> if (option == 0) {
                c.politicalPower += 30f
                tension = (tension + 5).coerceAtMost(100)
            } else {
                c.politicalPower += 10f
            }
            "spain_civil_war" -> if (option == 0) {
                spawnDivision(playerTag, UnitType.INF)
                tension = (tension + 5).coerceAtMost(100)
            } else {
                c.politicalPower += 15f
            }
            "anschluss" -> {
                val aut = countries["AUT"]
                if (option == 0 && aut != null && aut.alive && !atWar(playerTag, "AUT")) {
                    annexCountry(playerTag, aut)
                    tension = (tension + 5).coerceAtMost(100)
                } else {
                    c.politicalPower += 25f
                }
            }
            "strike" -> if (option == 0) {
                if (c.politicalPower >= 30f) c.politicalPower -= 30f else c.equipment = max(0, c.equipment - 100)
            } else {
                c.politicalPower += 10f
                c.manpower = max(0, c.manpower - 3000)
            }
            "boom" -> when (option) {
                0 -> c.equipment += 150
                1 -> c.construction += 60f
                else -> c.politicalPower += 25f
            }
            "munich" -> if (option == 0) {
                val cze = countries["CZE"]
                if (cze != null && cze.alive && !atWar(playerTag, "CZE")) {
                    val target = provinces.firstOrNull { it.name == "布拉迪斯拉发" }
                    if (target != null && target.owner == "CZE") {
                        target.owner = playerTag
                        target.controller = playerTag
                    }
                    addRelation(playerTag, "CZE", -40)
                    tension = (tension + 10).coerceAtMost(100)
                }
            } else {
                c.politicalPower += 30f
                c.stability = (c.stability + 5f).coerceAtMost(100f)
            }
            "molotov" -> if (option == 0) {
                addRelation(playerTag, "SOV", 60)
                tension = (tension + 5).coerceAtMost(100)
            } else {
                addRelation(playerTag, "SOV", -30)
                tension = (tension + 10).coerceAtMost(100)
            }
            "polish_guarantee" -> {
                val pol = countries["POL"]
                if (pol != null && pol.alive) {
                    for (g in listOf("ENG", "FRA")) {
                        val gc = countries[g]
                        if (gc != null && gc.alive && !atWar(g, "POL")) gc.guarantees.add("POL")
                    }
                    log("英法宣布保障波兰独立。")
                }
                if (option == 0) {
                    tension = (tension + 5).coerceAtMost(100)
                } else {
                    c.warSupport = (c.warSupport + 3f).coerceAtMost(100f)
                }
            }
            "danzig" -> when (option) {
                0 -> {
                    val pol = countries["POL"]
                    if (pol != null && pol.alive && !atWar(playerTag, "POL")) {
                        declareWarWithAllies(playerTag, "POL")
                        tension = (tension + 15).coerceAtMost(100)
                        log("但泽或战争！${player.name}向波兰宣战。")
                    }
                    c.warSupport = (c.warSupport + 10f).coerceAtMost(100f)
                }
                1 -> {
                    c.politicalPower += 30f
                    c.stability = (c.stability + 5f).coerceAtMost(100f)
                }
                else -> c.warSupport = (c.warSupport + 10f).coerceAtMost(100f)
            }
            "winterwar" -> if (option == 0) {
                val fin = countries["FIN"]
                if (fin != null && fin.alive) {
                    spawnDivision("FIN", UnitType.INF)
                    addRelation(playerTag, "FIN", 30)
                }
                addRelation(playerTag, "SOV", -20)
                tension = (tension + 5).coerceAtMost(100)
            } else {
                c.politicalPower += 10f
            }
            "barbarossa" -> if (option == 0) {
                val sov = countries["SOV"]
                if (sov != null && sov.alive && !atWar(playerTag, "SOV")) {
                    declareWarWithAllies(playerTag, "SOV")
                    tension = (tension + 15).coerceAtMost(100)
                    log("巴巴罗萨行动开始！${player.name}向苏联宣战。")
                }
                c.warSupport = (c.warSupport + 10f).coerceAtMost(100f)
            } else {
                c.politicalPower += 20f
                c.stability = (c.stability + 5f).coerceAtMost(100f)
            }
            "pearl_harbor" -> if (option == 0) {
                c.warSupport = (c.warSupport + 5f).coerceAtMost(100f)
                c.stability = (c.stability - 3f).coerceAtLeast(0f)
                tension = (tension + 20).coerceAtMost(100)
            } else {
                c.stability = (c.stability + 2f).coerceAtMost(100f)
                c.politicalPower += 5f
            }
        }
    }

    private fun checkEvents() {
        if (!player.alive || pendingEvent != null || pendingPeaceTag != null) return
        for (id in listOf(
            "rhineland", "spain_civil_war", "anschluss", "munich", "polish_guarantee", "molotov",
            "danzig", "winterwar", "barbarossa", "pearl_harbor"
        )) {
            if (id in firedEvents) continue
            val ok = when (id) {
                "rhineland" -> playerTag == "GER" && dateAtLeast(1936, 3, 7)
                "spain_civil_war" -> dateAtLeast(1936, 7, 18)
                "anschluss" -> playerTag == "GER" && dateAtLeast(1938, 3, 12) &&
                    countries["AUT"]?.alive == true && !atWar(playerTag, "AUT")
                "munich" -> playerTag == "GER" && dateAtLeast(1938, 9, 30) &&
                    countries["CZE"]?.alive == true && !atWar(playerTag, "CZE")
                "polish_guarantee" -> playerTag == "GER" && dateAtLeast(1939, 3, 31) &&
                    countries["POL"]?.alive == true && !atWar(playerTag, "POL")
                "molotov" -> playerTag == "GER" && dateAtLeast(1939, 8, 23) &&
                    countries["SOV"]?.alive == true && !atWar(playerTag, "SOV")
                "danzig" -> playerTag == "GER" && dateAtLeast(1939, 8, 30) &&
                    countries["POL"]?.alive == true && !atWar(playerTag, "POL")
                "winterwar" -> dateAtLeast(1939, 11, 30) &&
                    countries["SOV"]?.alive == true && countries["FIN"]?.alive == true &&
                    !atWar("SOV", "FIN")
                "barbarossa" -> playerTag == "GER" && dateAtLeast(1941, 6, 22) &&
                    countries["SOV"]?.alive == true && !atWar(playerTag, "SOV")
                "pearl_harbor" -> dateAtLeast(1941, 12, 7)
                else -> false
            }
            if (ok) {
                firedEvents.add(id)
                if (id == "winterwar") {
                    val sov = countries["SOV"]
                    val fin = countries["FIN"]
                    if (sov != null && fin != null && sov.alive && fin.alive && !atWar("SOV", "FIN")) {
                        declareWarWithAllies("SOV", "FIN")
                        log("冬季战争爆发：苏联向芬兰宣战！")
                    }
                }
                pendingEvent = Content.event(id)
                speed = 0
                log("新事件：${pendingEvent?.title}")
                return
            }
        }
        if (Random.nextFloat() < 0.012f) {
            val id = if (Random.nextBoolean()) "strike" else "boom"
            pendingEvent = Content.event(id)
            speed = 0
            log("新事件：${pendingEvent?.title}")
        }
    }

    private fun annexCountry(victor: String, target: Country) {
        val tag = target.tag
        for (p in provinces) {
            if (p.owner == tag) {
                p.owner = victor
                p.controller = victor
                p.resistance = 0f
                p.resistanceAlerted = false
            }
        }
        target.alive = false
        removeFromFactionOnDeath(target)
        target.tradeDeals.clear()
        removeTradesWith(tag)
        target.trainingQueue.clear()
        divisions.removeAll { it.owner == tag }
        removeWarsWith(tag)
        sanitizeOrders()
        log("${target.name}被${countries[victor]?.name ?: victor}和平吞并。")
    }

    private fun removeWarsWith(tag: String) {
        val warIt = wars.iterator()
        while (warIt.hasNext()) {
            val key = warIt.next()
            if (key.split("|").contains(tag)) {
                warIt.remove()
                warDays.remove(key)
            }
        }
    }

    private fun removeTradesBetween(a: String, b: String) {
        countries[a]?.tradeDeals?.removeAll { it.partner == b }
        countries[b]?.tradeDeals?.removeAll { it.partner == a }
    }

    private fun removeTradesWith(tag: String) {
        for (c in countries.values) {
            c.tradeDeals.removeAll { it.partner == tag }
            c.guarantees.remove(tag)
            c.intelOn.remove(tag)
        }
        countries[tag]?.guarantees?.clear()
    }

    // ---------------------------------------------------------------- movement

    /** 检查 tag 的陆军是否可以从 from 越过相邻边进入 to（含海上登陆限制）。 */
    private fun canTraverse(tag: String, from: Int, to: Int): Boolean {
        val controller = provinces[to].controller
        if (controller != tag && !atWar(tag, controller)) return false
        if (WorldData.isSeaEdge(from, to)) {
            val me = countries[tag] ?: return false
            val zone = WorldData.navalZoneOfEdge(from, to)
            val myShips = me.navyDeployed[zone] ?: 0
            if (myShips < 1) return false
            var hostileShips = 0
            for (other in countries.values) {
                if (other.alive && other.tag != tag && atWar(tag, other.tag)) {
                    hostileShips += other.navyDeployed[zone] ?: 0
                }
            }
            if (hostileShips >= myShips) return false
        }
        return true
    }

    fun findPath(tag: String, fromId: Int, toId: Int): List<Int>? {
        if (fromId == toId) return listOf(fromId)
        val to = provinces[toId]
        if (to.controller != tag && !atWar(tag, to.controller)) return null
        val n = provinces.size
        val prev = IntArray(n) { -1 }
        val visited = BooleanArray(n)
        val queue = ArrayDeque<Int>()
        visited[fromId] = true
        queue.add(fromId)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == toId) break
            for (nb in provinces[cur].neighbors) {
                if (visited[nb]) continue
                val c = provinces[nb].controller
                if (!canTraverse(tag, cur, nb)) continue
                visited[nb] = true
                prev[nb] = cur
                queue.add(nb)
            }
        }
        if (!visited[toId]) return null
        val path = mutableListOf<Int>()
        var cur = toId
        while (cur != -1) {
            path.add(cur)
            if (cur == fromId) break
            cur = prev[cur]
        }
        path.reverse()
        return if (path.firstOrNull() == fromId) path else null
    }

    fun orderMove(tag: String, fromId: Int, toId: Int): Boolean {
        return orderMoveFiltered(tag, fromId, toId, 0)
    }

    fun orderArmyMove(tag: String, armyId: Int, fromId: Int, toId: Int): Boolean {
        return orderMoveFiltered(tag, fromId, toId, armyId)
    }

    private fun orderMoveFiltered(tag: String, fromId: Int, toId: Int, armyId: Int): Boolean {
        if (fromId == toId) return false
        val movers = divisions.filter {
            it.owner == tag && it.province == fromId && it.battleTarget == -1 && it.isAlive &&
                (armyId == 0 || it.armyId == armyId)
        }
        if (movers.isEmpty()) return false
        val path = findPath(tag, fromId, toId) ?: return false
        if (path.size < 2) return false
        val next = path[1]
        if (!canTraverse(tag, fromId, next)) return false
        for (d in movers) {
            d.path.clear()
            d.path.addAll(path.drop(1))
            d.progress = 0f
            d.battleTarget = -1
        }
        if (atWar(tag, provinces[next].controller) && hasDefenders(tag, next)) {
            for (d in movers) d.battleTarget = next
            ensureBattle(next, tag)
        }
        if (tag == playerTag && path.zipWithNext().any { WorldData.isSeaEdge(it.first, it.second) }) {
            playerMsg("登陆行动：部队正乘船驶向${provinces[toId].name}。")
        }
        return true
    }

    private fun hasDefenders(attackerOwner: String, provinceId: Int): Boolean {
        return divisions.any {
            it.isAlive && it.province == provinceId && atWar(attackerOwner, it.owner)
        }
    }

    private fun ensureBattle(provinceId: Int, attackerOwner: String) {
        if (battles.none { it.targetProvince == provinceId && it.attackerOwner == attackerOwner }) {
            battles.add(Battle(provinceId, attackerOwner))
        }
    }

    private fun capture(provinceId: Int, newOwner: String) {
        val p = provinces[provinceId]
        if (p.controller == newOwner) return
        p.controller = newOwner
        if (p.owner == newOwner) {
            p.resistance = 0f
            p.resistanceAlerted = false
        } else {
            p.resistance = max(p.resistance, 20f)
        }
        val oldName = countries[p.owner]?.name ?: p.owner
        val newName = countries[newOwner]?.name ?: newOwner
        // Only report captures that involve the player or a capital, to keep the log readable.
        val isCapital = countries.values.any { it.capitalProvinceId == provinceId && it.tag == p.owner }
        if (newOwner == playerTag || p.owner == playerTag || isCapital) {
            log("${newName}占领了${p.name}${if (isCapital) "（${oldName}首都）" else ""}。")
        }
    }

    // ---------------------------------------------------------------- ticking

    fun update(delta: Float) {
        if (speed <= 0) {
            timeAccumulator = 0f
            return
        }
        timeAccumulator += delta * hoursPerSecond[speed.coerceIn(0, 5)]
        var guard = 0
        while (timeAccumulator >= 1f && guard < 200) {
            timeAccumulator -= 1f
            tickHour()
            guard++
        }
        if (guard >= 200) timeAccumulator = 0f
    }

    private fun tickHour() {
        hour++
        if (hour >= 24) {
            hour = 0
            day++
            val dim = daysInMonth[month - 1] + if (month == 2 && isLeapYear(year)) 1 else 0
            if (day > dim) {
                day = 1
                month++
                if (month > 12) {
                    month = 1
                    year++
                }
            }
            dailyUpdate()
        }
        tickTraining()
        for (d in divisions) tickDivision(d)
        tickBattles()
        divisions.removeAll { !it.isAlive }
    }

    private fun isLeapYear(y: Int): Boolean = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0

    private fun tickTraining() {
        for (c in countries.values) {
            val it = c.trainingQueue.iterator()
            while (it.hasNext()) {
                val item = it.next()
                item.hoursLeft--
                if (item.hoursLeft <= 0) {
                    it.remove()
                    spawnDivision(c.tag, item.type, item.templateId)
                }
            }
        }
    }

    private fun spawnDivision(
        tag: String,
        type: UnitType,
        templateId: String = if (type == UnitType.INF) "inf_basic" else "armor"
    ) {
        val c = countries[tag] ?: return
        if (!c.alive) return
        val template = Content.template(templateId) ?: Content.template(
            if (type == UnitType.INF) "inf_basic" else "armor"
        ) ?: return
        val home = provinces[c.capitalProvinceId]
        val location = when {
            home.controller == tag -> home
            else -> provinces.firstOrNull { it.controller == tag }
        }
        if (location == null) {
            if (tag == playerTag) playerMsg("${template.name}训练完成但没有可用省份部署。")
            return
        }
        val d = Division(nextDivisionId++, tag, type, location.id, template.id)
        divisions.add(d)
        if (tag == playerTag) playerMsg("${template.name}训练完成，部署于${location.name}。")
    }

    private fun tickDivision(div: Division) {
        if (!div.isAlive) return
        if (div.battleTarget != -1) return
        if (div.path.isEmpty()) {
            div.progress = 0f
            return
        }
        val nextId = div.path.first()
        val next = provinces[nextId]
        val from = provinces[div.province]
        if (atWar(div.owner, next.controller) && hasDefenders(div.owner, nextId)) {
            div.battleTarget = nextId
            div.progress = 0f
            ensureBattle(nextId, div.owner)
            return
        }
        val dist = max(
            20f,
            hypot((next.cx - from.cx).toDouble(), (next.cy - from.cy).toDouble()).toFloat()
        )
        val seaStep = WorldData.isSeaEdge(div.province, nextId)
        val speed = div.template.speed *
            (0.45f + 0.55f * div.org / 100f) *
            (0.5f + 0.5f * div.strength / 100f) *
            (if (seaStep) 0.55f else 1f) *
            (1f + generalSpeedBonus(div))
        div.progress += speed / dist / 24f
        if (div.progress < 1f) return
        div.progress = 0f
        if (atWar(div.owner, next.controller)) {
            if (hasDefenders(div.owner, nextId)) {
                div.battleTarget = nextId
                ensureBattle(nextId, div.owner)
            } else {
                capture(nextId, div.owner)
                div.province = nextId
                div.path.removeAt(0)
            }
        } else if (next.controller == div.owner) {
            div.province = nextId
            div.path.removeAt(0)
        } else {
            div.path.clear()
        }
    }

    private fun tickBattles() {
        val battleIt = battles.iterator()
        while (battleIt.hasNext()) {
            val b = battleIt.next()
            val target = provinces[b.targetProvince]
            val attackers = divisions.filter {
                it.isAlive && it.battleTarget == b.targetProvince && it.owner == b.attackerOwner
            }
            val defenders = divisions.filter {
                it.isAlive && it.province == b.targetProvince && atWar(b.attackerOwner, it.owner)
            }
            if (attackers.isEmpty()) {
                battleIt.remove()
                continue
            }
            if (defenders.isEmpty()) {
                advanceAttackers(attackers, b)
                capture(b.targetProvince, b.attackerOwner)
                grantArmyXp(b.attackerOwner, attackers, 10f)
                battleIt.remove()
                continue
            }
            // 战斗宽度：只有放得进地形宽度上限的师能同时交战，超出的是预备队
            val widthCap = target.terrain.frontWidth
            val engagedAttackers = Content.selectEngaged(attackers, widthCap)
            val engagedDefenders = Content.selectEngaged(defenders, widthCap)
            val reserveDefenders = defenders.filter { d -> engagedDefenders.none { it === d } }

            var atkPower = 0f
            for (d in engagedAttackers) {
                val ac = countries[d.owner]
                val bonus = if (d.type == UnitType.INF) {
                    1f + (ac?.infantryAttackBonus ?: 0f)
                } else {
                    1f + (ac?.armorAttackBonus ?: 0f)
                } + generalAttackBonus(d) + intelCombatBonus(d.owner, target.controller)
                val sp = provinces[d.province]
                val supplyMod = when {
                    sp.controller != d.owner || !sp.supplied -> 0.6f
                    sp.supplyUsed > sp.supplyCapacity -> 0.85f
                    else -> 1f
                }
                atkPower += d.strength / 100f * d.template.attack * bonus *
                    (0.4f + 0.6f * d.org / 100f) * supplyMod
            }
            var defPower = 0f
            for (d in engagedDefenders) {
                val dc = countries[d.owner]
                val bonus = if (d.type == UnitType.INF) {
                    1f + (dc?.infantryDefenseBonus ?: 0f)
                } else {
                    1f + (dc?.armorDefenseBonus ?: 0f)
                } + generalDefenseBonus(d) + intelCombatBonus(d.owner, b.attackerOwner)
                val supplyMod = when {
                    target.controller != d.owner || !target.supplied -> 0.6f
                    target.supplyUsed > target.supplyCapacity -> 0.85f
                    else -> 1f
                }
                defPower += d.strength / 100f * d.template.defense * bonus * target.terrain.defense *
                    (0.4f + 0.6f * d.org / 100f) * supplyMod
            }
            // 空军：制空权影响轰炸机对地支援效率，最高提供 25% 火力加成。
            val airRegion = target.airRegion
            val attackerAir = countries[b.attackerOwner]
            val defenderAir = countries[target.controller]
            val aDep = attackerAir?.airDeployed?.get(airRegion)
            val dDep = defenderAir?.airDeployed?.get(airRegion)
            val aFighters = aDep?.get(0) ?: 0
            val aBombers = if (attackerAir?.airMissions?.get(airRegion) == "cas") aDep?.get(1) ?: 0 else 0
            val dFighters = dDep?.get(0) ?: 0
            val dBombers = if (defenderAir?.airMissions?.get(airRegion) == "cas") dDep?.get(1) ?: 0 else 0
            val airDenominator = (aFighters + dFighters + 1).toFloat()
            val aSuperiority = aFighters / airDenominator
            val dSuperiority = dFighters / airDenominator
            atkPower *= 1f + 0.25f * (aBombers.coerceAtMost(4) / 4f) * aSuperiority
            defPower *= 1f + 0.25f * (dBombers.coerceAtMost(4) / 4f) * dSuperiority
            distributeOrgDamage(engagedDefenders, atkPower * 0.85f)
            distributeOrgDamage(engagedAttackers, defPower * 0.65f)
            b.hours++

            var defOrg = 0f
            for (d in engagedDefenders) defOrg += d.org
            var atkOrg = 0f
            for (d in engagedAttackers) atkOrg += d.org

            if (defOrg <= 0.01f) {
                for (d in engagedDefenders) routeDivision(d)
                if (reserveDefenders.isEmpty()) {
                    advanceAttackers(attackers, b)
                    capture(b.targetProvince, b.attackerOwner)
                    grantArmyXp(b.attackerOwner, attackers, 25f)
                    if (b.attackerOwner == playerTag || target.owner == playerTag) {
                        log("${target.name}守军被击溃，${countries[b.attackerOwner]?.name ?: b.attackerOwner}占领该地。")
                    }
                    battleIt.remove()
                }
                // 如果还有预备队守军，战斗继续，下个 tick 由预备队顶上来
            } else if (atkOrg <= 0.01f) {
                for ((owner, list) in engagedDefenders.groupBy { it.owner }) {
                    grantArmyXp(owner, list, 20f)
                }
                for (d in attackers) {
                    d.battleTarget = -1
                    d.path.clear()
                    d.progress = 0f
                    d.org = max(0f, d.org)
                }
                if (b.attackerOwner == playerTag || target.controller == playerTag) {
                    log("对${target.name}的进攻受挫，部队被迫停止进攻。")
                }
                battleIt.remove()
            }
        }
    }

    private fun distributeOrgDamage(list: List<Division>, totalDamage: Float) {
        var orgSum = 0f
        for (d in list) orgSum += d.org
        if (orgSum <= 0f) return
        for (d in list) {
            val share = totalDamage * (d.org / orgSum)
            d.org = max(0f, d.org - share)
            d.strength = max(0f, d.strength - share * 0.12f)
        }
    }

    private fun advanceAttackers(attackers: List<Division>, b: Battle) {
        for (d in attackers) {
            if (!d.isAlive) continue
            d.province = b.targetProvince
            d.battleTarget = -1
            d.progress = 0f
            if (d.path.firstOrNull() == b.targetProvince) d.path.removeAt(0)
        }
    }

    private fun routeDivision(d: Division) {
        d.battleTarget = -1
        d.path.clear()
        d.progress = 0f
        d.org = max(0f, d.org)
        if (!d.isAlive) return
        val current = provinces[d.province]
        val friendly = current.neighbors.filter { provinces[it].controller == d.owner }
        if (friendly.isNotEmpty()) {
            d.province = friendly.random()
            d.org = max(d.org, 10f)
        } else {
            d.strength = 0f
            d.org = 0f
        }
    }

    // ---------------------------------------------------------------- economy & AI

    private fun dailyUpdate() {
        for (c in countries.values) {
            val stabilityFactor = 0.75f + 0.25f * (c.stability / 100f)
            val economyOutput = 1f + 0.15f * c.economyLaw
            val effectiveCiv = max(0, c.civFactories - c.tradeDeals.size)
            val resourceFactor = 0.65f + 0.35f * resourceCoverage(c)
            c.politicalPower = (c.politicalPower + 0.5f + c.stability / 100f).coerceAtMost(500f)
            c.construction += effectiveCiv * 6f * c.constructionSpeed * (1f + 0.10f * c.economyLaw)
            c.equipment += (
                c.milFactories * 5 * c.factoryOutput * stabilityFactor * economyOutput * resourceFactor
                ).toInt()
            c.manpower += (
                effectiveCiv * 500f * (1f + 0.3f * c.conscriptionLaw) *
                    (0.8f + 0.4f * c.warSupport / 100f)
                ).toInt()
        }
        applyAirStrategicBombing()
        applyNavalRaids()
        tickFocuses()
        tickResearch()
        tickElections()
        val keys = warDays.keys.toList()
        for (k in keys) warDays[k] = (warDays[k] ?: 0) + 1
        aiDaily()
        checkSurrenders()
        aiPeace()
        playerAutoOrders()
        updateSupply()
        tickResistance()
        applySupplyEffects()
        checkEvents()
    }

    /** 占领区抵抗：驻军镇压、情报网络提高镇压效率，抵抗高时破坏占领者经济。 */
    private fun tickResistance() {
        for (p in provinces) {
            if (p.owner == p.controller) {
                p.resistance = 0f
                p.resistanceAlerted = false
                continue
            }
            val owner = countries[p.owner]
            if (owner == null || !owner.alive) {
                p.resistance = max(0f, p.resistance - 1f)
                continue
            }
            val controller = countries[p.controller] ?: continue
            val growth = 0.5f + 0.5f * owner.warSupport / 100f
            var suppress = 0f
            for (d in divisions) {
                if (d.isAlive && d.province == p.id && d.owner == p.controller) suppress += 0.3f
            }
            suppress *= 1f + intelLevel(p.controller, p.owner) / 200f
            p.resistance = (p.resistance + growth - suppress).coerceIn(0f, 100f)
            if (p.resistance >= 60f) {
                controller.construction = max(0f, controller.construction - 3f)
                controller.equipment = max(0, controller.equipment - 2)
                if (!p.resistanceAlerted) {
                    p.resistanceAlerted = true
                    if (p.owner == playerTag || p.controller == playerTag) {
                        log("${p.name}抵抗度突破60%，当地游击队开始破坏建设与装备。")
                    }
                }
            } else if (p.resistance < 50f && p.resistanceAlerted && p.resistance > 0f) {
                // 只有明显回落时才允许再次提醒
                if (p.resistance < 40f) p.resistanceAlerted = false
            } else if (p.resistance <= 0.01f) {
                p.resistanceAlerted = false
            }
        }
    }

    /** 战略轰炸：任务为战略轰炸的轰炸机每日打击区域内敌国的装备、建设与稳定度。 */
    private fun applyAirStrategicBombing() {
        for (c in countries.values) {
            if (!c.alive) continue
            for ((region, dep) in c.airDeployed) {
                if (c.airMissions[region] != "strategic") continue
                val bombers = dep[1]
                if (bombers <= 0) continue
                val enemies = countries.values.filter { e ->
                    e.alive && atWar(c.tag, e.tag) &&
                        provinces.any { it.airRegion == region && it.controller == e.tag }
                }
                if (enemies.isEmpty()) continue
                for (e in enemies) {
                    e.equipment = max(0, e.equipment - bombers * 2)
                    e.construction = max(0f, e.construction - bombers * 3f)
                    e.stability = (e.stability - 0.2f).coerceAtLeast(0f)
                }
            }
        }
    }

    /** 破交：执行破交任务的舰队每日攻击敌国运输；对方同海域护航可抵消部分伤害。 */
    private fun applyNavalRaids() {
        for (zone in Content.navalZoneNames.indices) {
            for (raider in countries.values) {
                if (!raider.alive) continue
                if (raider.navalMissions[zone] != "raid") continue
                val ships = raider.navyDeployed[zone] ?: 0
                if (ships <= 0) continue
                for (target in countries.values) {
                    if (!target.alive || target.tag == raider.tag || !atWar(raider.tag, target.tag)) continue
                    val escorts = if (target.navalMissions[zone] == "escort") {
                        target.navyDeployed[zone] ?: 0
                    } else {
                        0
                    }
                    val damage = max(0, ships - escorts)
                    if (damage <= 0) continue
                    target.equipment = max(0, target.equipment - damage * 2)
                    target.construction = max(0f, target.construction - damage * 3f)
                }
            }
        }
    }

    /** 玩家集团军的“自动进攻”战斗计划：每日自动向相邻敌军最弱处推进。 */
    private fun playerAutoOrders() {
        if (!player.alive) return
        for (army in player.armies) {
            if (army.plan == "garrison") continue
            for (pid in provinces.filter { it.controller == playerTag }.map { it.id }) {
                val idle = divisions.filter {
                    it.owner == playerTag && it.armyId == army.id && it.province == pid &&
                        it.battleTarget == -1 && it.path.isEmpty() && it.isAlive
                }
                if (idle.isEmpty()) continue
                if (battles.any { it.targetProvince == pid && it.attackerOwner != playerTag }) continue
                val enemyNeighbors = provinces[pid].neighbors.filter { atWar(playerTag, provinces[it].controller) }
                if (enemyNeighbors.isEmpty()) continue
                val target = enemyNeighbors.minByOrNull { n ->
                    divisions.count { it.province == n && atWar(playerTag, it.owner) }
                } ?: continue
                val defenders = divisions.count { it.province == target && atWar(playerTag, it.owner) }
                val needed = if (army.plan == "spearhead") defenders else defenders + 1
                if (defenders == 0 || idle.size >= needed) {
                    orderMoveFiltered(playerTag, pid, target, army.id)
                }
            }
        }
    }

    /**
     * 补给网络：
     * - 补给源：本国首都 + 本国控制的胜利点 >= 10 的省份
     * - 沿陆路或己方控制的跨海连接在己方控制省份之间连通（海外领地靠海运补给）
     * - 每省补给容量 = 3 + 胜利点/4 + 平原加成
     */
    private fun updateSupply() {
        for (p in provinces) {
            p.supplied = false
            p.supplyUsed = 0
            p.supplyCapacity = 3 + p.victoryPoints / 4 + (if (p.terrain == Terrain.PLAINS) 1 else 0)
        }
        for (c in countries.values) {
            if (!c.alive) continue
            val visited = BooleanArray(provinces.size)
            val queue = ArrayDeque<Int>()
            for (p in provinces) {
                if (p.controller != c.tag) continue
                if (p.id == c.capitalProvinceId || p.victoryPoints >= 10) {
                    if (!visited[p.id]) {
                        visited[p.id] = true
                        queue.add(p.id)
                    }
                }
            }
            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                for (nb in provinces[cur].neighbors) {
                    if (visited[nb]) continue
                    if (provinces[nb].controller != c.tag) continue
                    visited[nb] = true
                    queue.add(nb)
                }
            }
            for (p in provinces) {
                if (visited[p.id]) p.supplied = true
            }
        }
        for (p in provinces) {
            var used = 0
            for (d in divisions) {
                if (d.isAlive && d.province == p.id && d.owner == p.controller) used++
            }
            p.supplyUsed = used
        }
    }

    private fun applySupplyEffects() {
        updateSupply()
        for (d in divisions) {
            if (!d.isAlive) continue
            val p = provinces[d.province]
            val own = p.controller == d.owner
            when {
                !own || !p.supplied -> {
                    // 断绝补给：组织度与兵力持续流失
                    d.org = max(0f, d.org - 6f)
                    d.strength = max(0f, d.strength - 1.5f)
                }
                p.supplyUsed > p.supplyCapacity -> {
                    // 超载：基本无法恢复
                    d.org = minOf(100f, d.org + 1f)
                }
                else -> {
                    d.org = minOf(100f, d.org + 6f + generalOrgRecoveryBonus(d))
                    d.strength = minOf(100f, d.strength + 0.5f)
                }
            }
        }
    }

    private fun aiPeace() {
        for (key in warDays.keys.toList()) {
            val parts = key.split("|")
            if (parts.size != 2) continue
            val a = parts[0]
            val b = parts[1]
            if (a == playerTag || b == playerTag) continue
            if (!atWar(a, b)) continue
            if ((warDays[key] ?: 0) >= 90 && Random.nextFloat() < 0.03f) {
                makePeace(a, b)
                log("${countries[a]?.name ?: a}与${countries[b]?.name ?: b}签订停战协定。")
            }
        }
    }

    private fun aiDaily() {
        for (c in countries.values) {
            if (c.tag == playerTag) continue
            if (!c.alive) continue
            if (c.currentFocus == null) {
                val f = Content.focuses.firstOrNull {
                    (it.ownerTag == null || it.ownerTag == c.tag) &&
                        it.id !in c.completedFocuses &&
                        (it.prereq == null || it.prereq in c.completedFocuses)
                }
                if (f != null) startFocus(c.tag, f.id)
            }
            if (c.researchQueue.size < 2) {
                val t = Content.techs.firstOrNull {
                    it.id !in c.completedTechs &&
                        c.researchQueue.none { q -> q.techId == it.id } &&
                        (it.prereq == null || it.prereq in c.completedTechs)
                }
                if (t != null) startResearch(c.tag, t.id)
            }
            if (Random.nextFloat() < 0.006f) {
                if (c.economyLaw < 2 && c.politicalPower >= 120f) {
                    upgradeEconomyLaw(c.tag)
                } else if (c.conscriptionLaw < 2 && c.politicalPower >= 90f) {
                    upgradeConscriptionLaw(c.tag)
                }
            }
            if (Random.nextFloat() < 0.02f && c.politicalPower >= 30f && c.tradeDeals.size < c.civFactories) {
                val demand = resourceDemand(c)
                val shortage = Content.resourceIds.filter { res ->
                    (resourceProductionOf(c, res) + resourceImports(c, res)) < (demand[res] ?: 0)
                }
                if (shortage.isNotEmpty()) tradeImport(c.tag, shortage.random())
            }
            val divisionCount = divisions.count { it.owner == c.tag }
            if (c.trainingQueue.size < 2 && divisionCount < 12 && Random.nextFloat() < 0.12f) {
                val type = if (c.tag == "SOV" && Random.nextFloat() < 0.25f) UnitType.ARMOR else UnitType.INF
                trainDivision(c.tag, type)
            }
            if (Random.nextFloat() < 0.04f) {
                when {
                    c.fighters < 4 && c.equipment >= 160 -> buildAircraft(c.tag, true)
                    c.warships < 4 && c.construction >= 180f && c.equipment >= 160 -> buildWarship(c.tag)
                    c.bombers < 3 && c.equipment >= 240 -> buildAircraft(c.tag, false)
                }
            }
            c.aiWarCooldown--
            if (c.aiWarCooldown <= 0) {
                c.aiWarCooldown = 25 + Random.nextInt(50)
                if (c.tag != "ENG" && c.tag != "IRE" && Random.nextFloat() < 0.18f) {
                    val candidates = provinces
                        .filter { it.controller == c.tag }
                        .flatMap { it.neighbors }
                        .map { provinces[it].controller }
                        .filter { t ->
                            t != c.tag && !atWar(c.tag, t) &&
                                countries[t]?.alive == true &&
                                relation(c.tag, t) <= -20 &&
                                (c.faction == null || countries[t]?.faction != c.faction)
                        }
                        .distinct()
                    if (candidates.isNotEmpty()) {
                        val target = candidates.random()
                        val theirDiv = divisions.count { it.owner == target }
                        if (divisionCount >= 3 && divisionCount >= theirDiv + 1) {
                            declareWarWithAllies(c.tag, target)
                            log("${c.name}向${countries[target]?.name ?: target}宣战！")
                        }
                    }
                }
            }
            c.aiInviteCooldown--
            if (c.aiInviteCooldown <= 0) {
                c.aiInviteCooldown = 60 + Random.nextInt(120)
                val fid = c.faction
                if (fid != null && factionLeader(fid) == c.tag && c.politicalPower >= 20f) {
                    val candidate = countries.values
                        .filter {
                            it.alive && it.tag != c.tag && it.tag != playerTag &&
                                it.faction == null && !atWar(c.tag, it.tag) &&
                                relation(c.tag, it.tag) >= 20
                        }
                        .randomOrNull()
                    if (candidate != null) {
                        c.politicalPower -= 20f
                        candidate.faction = fid
                        addRelation(c.tag, candidate.tag, 15)
                    }
                }
            }
            c.aiOrderCooldown--
            if (c.aiOrderCooldown <= 0) {
                c.aiOrderCooldown = 10 + Random.nextInt(12)
                aiOrders(c.tag)
            }
        }
    }

    private fun aiOrders(tag: String) {
        val controlled = provinces.filter { it.controller == tag }.map { it.id }.toSet()
        for (pid in controlled) {
            val idle = divisions.filter {
                it.owner == tag && it.province == pid && it.battleTarget == -1 && it.path.isEmpty() && it.isAlive
            }
            if (idle.isEmpty()) continue
            // Don't pull defenders out of a province that is currently being attacked.
            if (battles.any { it.targetProvince == pid && it.attackerOwner != tag }) continue
            val enemyNeighbors = provinces[pid].neighbors.filter { atWar(tag, provinces[it].controller) }
            if (enemyNeighbors.isEmpty()) continue
            val target = enemyNeighbors.minByOrNull { n ->
                divisions.count { it.province == n && atWar(tag, it.owner) }
            } ?: continue
            val defenders = divisions.count { it.province == target && atWar(tag, it.owner) }
            if (defenders == 0 || idle.size >= defenders + 1) {
                orderMove(tag, pid, target)
            }
        }
    }
}
