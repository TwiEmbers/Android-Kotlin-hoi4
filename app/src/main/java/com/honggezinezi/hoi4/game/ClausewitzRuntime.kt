package com.honggezinezi.hoi4.game

import java.util.Random

/**
 * Clausewitz 触发器/效果解释器的轻量运行时。
 *
 * 这是官方脚本执行层的基础子集：国家/州作用域、AND/OR/NOT、if/limit、常用触发器、
 * 脚本化触发器/效果、变量、旗标、政治点/稳定度/战争支持度、事件队列等。
 * 未实现的 trigger/effect 会记录到 unsupported 集合，不会静默丢弃。
 */

class ScriptCountry(val tag: String) {
    var politicalPower = 0f
    var stability = 0.5f
    var warSupport = 0.5f
    var manpower = 0f
    var armyExperience = 0f
    var navyExperience = 0f
    var airExperience = 0f
    var isAi = true
    var isMajor = false
    var ideology = "neutral"
    var faction: String? = null
    var subjectOf: String? = null
    val flags = HashSet<String>()
    val variables = HashMap<String, Float>()
    val ideas = HashSet<String>()
    val completedFocuses = HashSet<String>()
    val wargoals = HashSet<String>()
}

class ScriptState(val id: Int) {
    var owner = ""
    var controller = ""
    var vp = 0
    val cores = HashSet<String>()
    val flags = HashSet<String>()
}

class QueuedScriptEvent(
    val id: String,
    val days: Int,
    val hours: Int,
    val countryTag: String
)

class ScriptWorld {
    val countries = LinkedHashMap<String, ScriptCountry>()
    val states = LinkedHashMap<Int, ScriptState>()
    val globalFlags = HashSet<String>()
    val globalVariables = HashMap<String, Float>()
    val wars = HashSet<String>()
    val eventQueue = ArrayDeque<QueuedScriptEvent>()

    fun country(tag: String): ScriptCountry =
        countries.getOrPut(tag) { ScriptCountry(tag) }

    fun state(id: Int): ScriptState =
        states.getOrPut(id) { ScriptState(id) }

    fun warKey(a: String, b: String) = if (a < b) "$a|$b" else "$b|$a"

    fun atWar(a: String, b: String): Boolean =
        a != b && wars.contains(warKey(a, b))

    fun declareWar(a: String, b: String) {
        if (a != b) wars.add(warKey(a, b))
    }
}

data class ScriptScope(
    val world: ScriptWorld,
    val country: ScriptCountry? = null,
    val state: ScriptState? = null,
    val root: ScriptCountry? = country,
    val from: ScriptCountry? = null
)

class ScriptLibrary {
    val effects = HashMap<String, CwBlock>()
    val triggers = HashMap<String, CwBlock>()

    fun addEffects(block: CwBlock) {
        for (e in block.entries) {
            val v = e.value
            if (v is CwBlock) effects[e.key] = v
        }
    }

    fun addTriggers(block: CwBlock) {
        for (e in block.entries) {
            val v = e.value
            if (v is CwBlock) triggers[e.key] = v
        }
    }
}

class TriggerEvaluator(
    private val library: ScriptLibrary,
    private val supportedDlcs: Set<String> = emptySet()
) {
    val unsupported = LinkedHashSet<String>()
    var unknownCount = 0
        private set
    private var depth = 0

    private fun atom(e: CwEntry): String? = (e.value as? CwAtom)?.text

    private fun block(e: CwEntry): CwBlock? = e.value as? CwBlock

    fun evaluate(block: CwBlock, scope: ScriptScope): Boolean {
        if (depth > 32) return false
        depth++
        var result = true
        try {
            for (e in block.entries) {
                if (!evalEntry(e, scope)) result = false
            }
        } finally {
            depth--
        }
        return result
    }

    private fun evalEntry(e: CwEntry, scope: ScriptScope): Boolean {
        val k = e.key
        val op = e.op
        if (op != null && op != "=") return compare(e, scope)
        val b = block(e)
        val a = atom(e)
        if (k == "AND" && b != null) return evaluate(b, scope)
        if (k == "OR" && b != null) return b.entries.any { evalEntry(it, scope) }
        if (k == "NOT" && b != null) return !evaluate(b, scope)
        if (k == "if" && b != null) {
            val limit = b.firstBlock("limit")
            if (limit != null && !evaluate(limit, scope)) return true
            return b.entries.filter { it.key != "limit" }.all { evalEntry(it, scope) }
        }
        if (k in library.triggers && (a == "yes" || b != null)) {
            val def = library.triggers[k] ?: return false
            return evaluate(def, scope)
        }
        if (k.matches(Regex("[A-Z0-9]{3}")) && b != null) {
            val c = scope.world.countries[k] ?: return false
            return evaluate(b, ScriptScope(scope.world, c, null, scope.root, scope.country))
        }
        if (k == "ROOT" && b != null) {
            val c = scope.root ?: return false
            return evaluate(b, ScriptScope(scope.world, c, null, scope.root))
        }
        if (k == "FROM" && b != null) {
            val c = scope.from ?: return false
            return evaluate(b, ScriptScope(scope.world, c, null, scope.root, scope.country))
        }
        if (k.matches(Regex("[0-9]+")) && b != null) {
            val s = scope.world.state(k.toInt())
            return evaluate(b, ScriptScope(scope.world, scope.world.countries[s.owner], s, scope.root))
        }
        val c = scope.country
        val s = scope.state
        return when (k) {
            "always" -> a == "yes"
            "has_dlc" -> a != null && supportedDlcs.contains(a)
            "tag" -> c?.tag == a
            "exists" -> if (s != null) a == "yes" else if (c != null) a == "yes" else a == "no"
            "is_ai" -> c?.isAi == (a == "yes")
            "is_major" -> c?.isMajor == (a == "yes")
            "is_in_faction" -> (c?.faction != null) == (a == "yes")
            "is_in_faction_with" -> c?.faction != null && c.faction == scope.world.countries[a]?.faction
            "has_country_flag" -> a != null && c != null && c.flags.contains(a)
            "has_state_flag" -> a != null && s != null && s.flags.contains(a)
            "has_global_flag" -> a != null && scope.world.globalFlags.contains(a)
            "has_completed_focus" -> a != null && c?.completedFocuses?.contains(a) == true
            "has_idea" -> a != null && c?.ideas?.contains(a) == true
            "has_war_with" -> a != null && c != null && scope.world.atWar(c.tag, a)
            "owns_state" -> {
                val sid = a?.toIntOrNull()
                if (sid == null) false
                else if (s != null) s.id == sid && s.owner == c?.tag
                else c != null && scope.world.state(sid).owner == c.tag
            }
            "controls_state" -> {
                val sid = a?.toIntOrNull()
                if (sid == null) false
                else if (s != null) s.id == sid && s.controller == c?.tag
                else c != null && scope.world.state(sid).controller == c.tag
            }
            "has_government" -> a != null && c?.ideology == a
            "is_subject" -> c?.subjectOf != null
            "is_subject_of" -> c?.subjectOf == a
            "check_variable" -> {
                if (b != null && c != null) {
                    val name = b.firstString("var")
                    val value = b.firstString("value")?.toFloatOrNull()
                    val actual = if (name != null) c.variables[name] ?: scope.world.globalVariables[name] ?: 0f else null
                    if (actual != null && value != null) actual == value else false
                } else false
            }
            "country_exists" -> a != null && scope.world.countries.containsKey(a)
            else -> {
                unknownCount++
                unsupported.add(k)
                false
            }
        }
    }

    private fun compare(e: CwEntry, scope: ScriptScope): Boolean {
        val left = attribute(e.key, scope)
        val right = (e.value as? CwAtom)?.text?.toFloatOrNull()
        if (left == null || right == null) {
            unknownCount++
            unsupported.add(e.key)
            return false
        }
        return when (e.op) {
            ">" -> left > right
            "<" -> left < right
            ">=" -> left >= right
            "<=" -> left <= right
            "!=" -> left != right
            "==", "=" -> left == right
            else -> false
        }
    }

    private fun attribute(name: String, scope: ScriptScope): Float? {
        val c = scope.country ?: return null
        val s = scope.state
        return when (name) {
            "political_power" -> c.politicalPower
            "stability" -> c.stability
            "war_support" -> c.warSupport
            "manpower" -> c.manpower
            "army_experience" -> c.armyExperience
            "navy_experience" -> c.navyExperience
            "air_experience" -> c.airExperience
            "victory_points" -> s?.vp?.toFloat()
            else -> c.variables[name]
        }
    }
}

class EffectExecutor(
    private val library: ScriptLibrary,
    private val triggers: TriggerEvaluator,
    private val random: Random = Random(1L)
) {
    val unsupported = LinkedHashSet<String>()
    var unknownCount = 0
        private set
    private var depth = 0

    private fun atom(e: CwEntry): String? = (e.value as? CwAtom)?.text
    private fun block(e: CwEntry): CwBlock? = e.value as? CwBlock

    fun execute(block: CwBlock, scope: ScriptScope) {
        executeEntries(block, scope)
    }

    private fun executeEntries(block: CwBlock, scope: ScriptScope) {
        if (depth > 32) return
        depth++
        var matched = false
        for (e in block.entries) {
            when (e.key) {
                "if", "else_if", "else" -> {
                    val b = block(e)
                    if (b == null) continue
                    if (e.key == "if" || e.key == "else_if") {
                        if (!matched) {
                            val limit = b.firstBlock("limit")
                            if (limit == null || triggers.evaluate(limit, scope)) {
                                matched = true
                                executeEntries(CwBlock(b.entries.filter { it.key != "limit" }), scope)
                            }
                        }
                    } else if (!matched) {
                        executeEntries(b, scope)
                    }
                }
                "hidden_effect" -> block(e)?.let { executeEntries(it, scope) }
                "random_list" -> block(e)?.let { executeRandomList(it, scope) }
                else -> {
                    matched = false
                    executeSingle(e, scope)
                }
            }
        }
        depth--
    }

    private fun executeIf(block: CwBlock, scope: ScriptScope): Boolean {
        val limit = block.firstBlock("limit")
        if (limit != null && !triggers.evaluate(limit, scope)) return false
        executeEntries(CwBlock(block.entries.filter { it.key != "limit" }), scope)
        return true
    }

    private fun executeRandomList(block: CwBlock, scope: ScriptScope) {
        val choices = block.entries.mapNotNull { e ->
            val w = e.key.toFloatOrNull() ?: return@mapNotNull null
            val b = e.value as? CwBlock ?: return@mapNotNull null
            w to b
        }
        if (choices.isEmpty()) return
        val total = choices.sumOf { it.first.toDouble() }.toFloat()
        var r = random.nextFloat() * total
        for ((w, b) in choices) {
            r -= w
            if (r <= 0f) {
                executeEntries(b, scope)
                return
            }
        }
        executeEntries(choices.last().second, scope)
    }

    private fun executeSingle(e: CwEntry, scope: ScriptScope) {
        val k = e.key
        val a = atom(e)
        val b = block(e)
        if (k.matches(Regex("[A-Z0-9]{3}")) && b != null) {
            val c = scope.world.country(k)
            executeEntries(b, ScriptScope(scope.world, c, null, scope.root, scope.country))
            return
        }
        if (k == "ROOT" && b != null) {
            val c = scope.root ?: return
            executeEntries(b, ScriptScope(scope.world, c, null, scope.root))
            return
        }
        if (k == "FROM" && b != null) {
            val c = scope.from ?: return
            executeEntries(b, ScriptScope(scope.world, c, null, scope.root, scope.country))
            return
        }
        if (k.matches(Regex("[0-9]+")) && b != null) {
            val s = scope.world.state(k.toInt())
            executeEntries(b, ScriptScope(scope.world, scope.world.countries[s.owner], s, scope.root))
            return
        }
        if (k in library.effects && (a == "yes" || b != null)) {
            library.effects[k]?.let { executeEntries(it, scope) }
            return
        }
        val c = scope.country
        val s = scope.state
        fun number(): Float = a?.toFloatOrNull() ?: 0f
        when (k) {
            "add_political_power" -> c?.let { it.politicalPower += number() }
            "add_stability" -> c?.let { it.stability = (it.stability + number()).coerceIn(0f, 1f) }
            "add_war_support" -> c?.let { it.warSupport = (it.warSupport + number()).coerceIn(0f, 1f) }
            "add_manpower" -> c?.let { it.manpower += number() }
            "army_experience" -> c?.let { it.armyExperience += number() }
            "navy_experience" -> c?.let { it.navyExperience += number() }
            "air_experience" -> c?.let { it.airExperience += number() }
            "set_country_flag" -> if (a != null) c?.flags?.add(a)
            "clr_country_flag" -> if (a != null) c?.flags?.remove(a)
            "set_state_flag" -> if (a != null) s?.flags?.add(a)
            "clr_state_flag" -> if (a != null) s?.flags?.remove(a)
            "set_global_flag" -> if (a != null) scope.world.globalFlags.add(a)
            "clr_global_flag" -> if (a != null) scope.world.globalFlags.remove(a)
            "add_ideas", "remove_ideas" -> {
                val ids = when {
                    a != null -> listOf(a)
                    b != null -> b.entries.map { it.key }
                    else -> emptyList()
                }
                if (k == "add_ideas") c?.ideas?.addAll(ids) else c?.ideas?.removeAll(ids.toSet())
            }
            "set_variable", "add_to_variable", "subtract_from_variable",
            "multiply_variable", "divide_variable" -> executeVariable(k, b, scope)
            "country_event", "news_event", "state_event" -> {
                val id = b?.firstString("id")
                if (id != null && c != null) {
                    val days = b.firstString("days")?.toIntOrNull() ?: 0
                    val hours = b.firstString("hours")?.toIntOrNull() ?: 0
                    scope.world.eventQueue.addLast(QueuedScriptEvent(id, days, hours, c.tag))
                }
            }
            "add_core_of" -> if (a != null) s?.cores?.add(a)
            "remove_core_of" -> if (a != null) s?.cores?.remove(a)
            "transfer_state" -> {
                val sid = a?.toIntOrNull()
                if (sid != null && c != null) {
                    val st = scope.world.state(sid)
                    st.owner = c.tag
                    st.controller = c.tag
                }
            }
            "create_wargoal" -> {
                val target = b?.firstString("target")
                if (target != null) c?.wargoals?.add(target)
            }
            "annex_country" -> {
                val target = a ?: return
                for (st in scope.world.states.values) {
                    if (st.owner == target) {
                        st.owner = c?.tag ?: ""
                        st.controller = c?.tag ?: ""
                    }
                }
            }
            "custom_effect_tooltip", "custom_trigger_tooltip", "trigger", "ai_chance" -> Unit
            else -> {
                unknownCount++
                unsupported.add(k)
            }
        }
    }

    private fun executeVariable(kind: String, b: CwBlock?, scope: ScriptScope) {
        if (b == null) return
        val name = b.firstString("var") ?: return
        val raw = b.firstString("value") ?: "0"
        val value = raw.toFloatOrNull() ?: scope.country?.variables?.get(raw) ?: 0f
        val c = scope.country
        val store = c?.variables ?: scope.world.globalVariables
        val cur = store[name] ?: scope.world.globalVariables[name] ?: 0f
        store[name] = when (kind) {
            "set_variable" -> value
            "add_to_variable" -> cur + value
            "subtract_from_variable" -> cur - value
            "multiply_variable" -> cur * value
            "divide_variable" -> if (value != 0f) cur / value else cur
            else -> cur
        }
    }
}
