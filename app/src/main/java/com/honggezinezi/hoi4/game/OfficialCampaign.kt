package com.honggezinezi.hoi4.game

import java.util.Random
import kotlin.math.max
import kotlin.math.min

class OfficialArmyGroup(val id: Int, val owner: String, val name: String) {
    val armyIds = mutableListOf<Int>()
}

class OfficialArmy(
    val id: Int,
    val owner: String,
    val name: String,
    val groupId: Int
) {
    val states = mutableSetOf<Int>()
}

/**
 * 官方世界的最小可玩战役内核：1,081 个州、全部国家、州级征兵/移动/战斗/AI/日期。
 * 这是官方世界玩法第一版，后续再接经济、事件和国策。
 */
class OfficialCampaign(
    val world: OfficialWorld,
    val playerTag: String,
    seed: Long = 1936L
) {
    private val random = Random(seed)
    val owners = HashMap<Int, String>()
    val armies = HashMap<Int, Int>()
    val politicalPower = HashMap<String, Int>()
    val manpower = HashMap<String, Int>()
    val wars = HashSet<String>()
    val armyGroups = HashMap<Int, OfficialArmyGroup>()
    val fieldArmies = HashMap<Int, OfficialArmy>()
    val stateArmy = HashMap<Int, Int>()
    private var nextGroupId = 1
    private var nextArmyId = 1

    var year = 1936
        private set
    var month = 1
        private set
    var day = 1
        private set
    var speed = 0
    var lastMessage = ""

    private val monthDays = intArrayOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    init {
        for (st in world.states.values) {
            if (st.owner.isEmpty()) {
                owners[st.id] = ""
                armies[st.id] = 0
            } else {
                owners[st.id] = st.owner
                val capital = world.countries[st.owner]?.capitalState == st.id
                armies[st.id] = 1 + if (capital) 2 else 0
            }
        }
        for (tag in world.owners) {
            politicalPower[tag] = 50
            manpower[tag] = world.states.values.count { it.owner == tag } * 10000
        }
        // 每国一个集团军群，按州数拆成 24 州一个集团军
        for (tag in world.owners) {
            val group = OfficialArmyGroup(nextGroupId++, tag, "第1集团军群")
            armyGroups[group.id] = group
            val owned = world.states.values.filter { it.owner == tag }.map { it.id }.sorted()
            owned.chunked(24).forEachIndexed { index, ids ->
                val army = OfficialArmy(nextArmyId++, tag, "第${index + 1}集团军", group.id)
                army.states.addAll(ids)
                fieldArmies[army.id] = army
                group.armyIds.add(army.id)
                for (sid in ids) stateArmy[sid] = army.id
            }
        }
    }

    fun dateLabel(): String = "${year}年${month}月${day}日"

    fun ownerOf(stateId: Int): String = owners[stateId] ?: ""

    fun armyOf(stateId: Int): Int = armies[stateId] ?: 0

    fun isPlayerOwned(stateId: Int): Boolean = ownerOf(stateId) == playerTag

    fun neighbors(stateId: Int): List<Int> = world.adjacency[stateId] ?: emptyList()

    fun ownedStateCount(tag: String): Int = owners.values.count { it == tag }

    fun totalDivisions(tag: String): Int =
        owners.entries.filter { it.value == tag }.sumOf { armies[it.key] ?: 0 }

    fun armyDivisions(armyId: Int): Int {
        val army = fieldArmies[armyId] ?: return 0
        return army.states.sumOf { sid -> if (ownerOf(sid) == army.owner) armyOf(sid) else 0 }
    }

    fun armyGroupDivisions(groupId: Int): Int {
        val group = armyGroups[groupId] ?: return 0
        return group.armyIds.sumOf { armyDivisions(it) }
    }

    private fun assignCapturedState(owner: String, stateId: Int, fromState: Int) {
        if (owner.isEmpty()) return
        val group = armyGroups.values.firstOrNull { it.owner == owner } ?: return
        val army = stateArmy[fromState]?.let { fieldArmies[it] }?.takeIf { it.owner == owner }
            ?: group.armyIds.firstOrNull()?.let { fieldArmies[it] }
            ?: return
        army.states.add(stateId)
        stateArmy[stateId] = army.id
    }

    /** 命令一个集团军向目标州进攻/移动：只有与目标相邻的部队执行。 */
    fun orderArmy(armyId: Int, target: Int): Int {
        val army = fieldArmies[armyId] ?: return 0
        if (army.owner != playerTag) return 0
        var acted = 0
        for (sid in army.states.toList()) {
            if (ownerOf(sid) != army.owner) continue
            if (armyOf(sid) <= 0) continue
            if (!neighbors(sid).contains(target)) continue
            if (moveOrAttack(sid, target)) acted++
        }
        return acted
    }

    fun orderArmyGroup(groupId: Int, target: Int): Int {
        val group = armyGroups[groupId] ?: return 0
        if (group.owner != playerTag) return 0
        var acted = 0
        for (aid in group.armyIds) acted += orderArmy(aid, target)
        return acted
    }

    fun stateName(stateId: Int): String = world.states[stateId]?.name ?: "州 #$stateId"

    private fun warKey(a: String, b: String) = if (a < b) "$a|$b" else "$b|$a"

    fun atWar(a: String, b: String): Boolean =
        a.isNotEmpty() && b.isNotEmpty() && a != b && wars.contains(warKey(a, b))

    fun declareWar(a: String, b: String) {
        if (a.isEmpty() || b.isEmpty() || a == b || atWar(a, b)) return
        wars.add(warKey(a, b))
        lastMessage = "${countryName(a)} 向 ${countryName(b)} 宣战"
    }

    fun countryName(tag: String): String =
        world.countries[tag]?.name ?: if (tag.isEmpty()) "无主" else tag

    fun recruit(stateId: Int): Boolean {
        if (!isPlayerOwned(stateId)) {
            lastMessage = "只能在本国州征兵"
            return false
        }
        val pp = politicalPower[playerTag] ?: 0
        val mp = manpower[playerTag] ?: 0
        if (pp < 10 || mp < 10000) {
            lastMessage = "政治点或人力不足"
            return false
        }
        politicalPower[playerTag] = pp - 10
        manpower[playerTag] = mp - 10000
        armies[stateId] = armyOf(stateId) + 1
        lastMessage = "${stateName(stateId)} 新编 1 个师"
        return true
    }

    fun moveOrAttack(from: Int, to: Int): Boolean {
        if (!isPlayerOwned(from)) {
            lastMessage = "请先选择本国州"
            return false
        }
        if (armyOf(from) <= 0) {
            lastMessage = "该州没有可调动的师"
            return false
        }
        if (!neighbors(from).contains(to)) {
            lastMessage = "目标州不相邻"
            return false
        }
        val targetOwner = ownerOf(to)
        if (targetOwner.isNotEmpty() && targetOwner != playerTag && !atWar(playerTag, targetOwner)) {
            lastMessage = "需要先向 ${countryName(targetOwner)} 宣战"
            return false
        }
        val msg = resolve(from, to, true)
        lastMessage = msg
        return true
    }

    private fun resolve(from: Int, to: Int, playerAction: Boolean): String {
        val attacker = ownerOf(from)
        if (attacker.isEmpty()) return "进攻方无主"
        val defender = ownerOf(to)
        val atk = armyOf(from)
        if (defender == attacker) {
            armies[to] = armyOf(to) + atk
            armies[from] = 0
            return "${countryName(attacker)} 调动 ${atk} 个师到 ${stateName(to)}"
        }
        val def = armyOf(to)
        if (defender.isEmpty() || def <= 0) {
            owners[to] = attacker
            armies[to] = max(1, atk - 1)
            armies[from] = 0
            assignCapturedState(attacker, to, from)
            return "${countryName(attacker)} 占领 ${stateName(to)}"
        }
        val atkPower = atk * (0.8f + random.nextFloat() * 0.5f)
        val defPower = def * (1.0f + random.nextFloat() * 0.4f) + 1.5f
        if (atkPower > defPower) {
            val survivors = max(1, (atk - def * 0.45f).toInt())
            owners[to] = attacker
            armies[to] = survivors
            armies[from] = 0
            assignCapturedState(attacker, to, from)
            return "${countryName(attacker)} 攻占 ${stateName(to)}（剩余 $survivors 个师）"
        }
        val newAtk = max(1, atk - max(1, (def * 0.35f).toInt()))
        val newDef = max(1, def - max(1, (atk * 0.25f).toInt()))
        armies[from] = newAtk
        armies[to] = newDef
        return "${countryName(attacker)} 进攻 ${stateName(to)} 受挫（攻 ${newAtk} / 守 ${newDef}）"
    }

    fun advanceDay() {
        day++
        val leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
        val maxDay = monthDays[month - 1] + if (month == 2 && leap) 1 else 0
        if (day > maxDay) {
            day = 1
            month++
            if (month > 12) {
                month = 1
                year++
            }
        }
        val pst = ownedStateCount(playerTag)
        politicalPower[playerTag] = min(200, (politicalPower[playerTag] ?: 0) + 1)
        manpower[playerTag] = (manpower[playerTag] ?: 0) + pst * 300

        // 轻量 AI：每天少量随机进攻，玩家也会被卷入。
        for (sid in owners.keys.toList()) {
            if (random.nextFloat() > 0.004f) continue
            val attacker = ownerOf(sid)
            if (attacker.isEmpty() || attacker == playerTag) continue
            if (armyOf(sid) <= 0) continue
            val ns = neighbors(sid)
            if (ns.isEmpty()) continue
            val target = ns[random.nextInt(ns.size)]
            val targetOwner = ownerOf(target)
            if (targetOwner == attacker) continue
            if (targetOwner.isNotEmpty() && !atWar(attacker, targetOwner)) {
                // AI 也会逐步宣战，形成动态战争
                if (random.nextFloat() < 0.25f) {
                    wars.add(warKey(attacker, targetOwner))
                    if (attacker == playerTag || targetOwner == playerTag) {
                        lastMessage = "${countryName(attacker)} 向 ${countryName(targetOwner)} 宣战"
                    }
                } else {
                    continue
                }
            }
            if (armyOf(target) > armyOf(sid) && random.nextFloat() < 0.7f) continue
            val msg = resolve(sid, target, false)
            if (attacker == playerTag || targetOwner == playerTag) lastMessage = msg
        }
    }
}
