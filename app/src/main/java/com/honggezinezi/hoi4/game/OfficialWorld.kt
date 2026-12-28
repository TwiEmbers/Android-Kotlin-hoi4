package com.honggezinezi.hoi4.game

import com.badlogic.gdx.Gdx
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class OfficialCountry(
    val tag: String,
    val name: String,
    val color: Int,
    val capitalState: Int,
    val stateCount: Int,
    val coreCount: Int
)

data class OfficialState(
    val id: Int,
    val name: String,
    val owner: String,
    val cores: List<String>,
    val category: String,
    val terrain: String,
    val vp: Int,
    val provinces: List<Int>
)

data class OfficialProvince(
    val id: Int,
    val stateId: Int,
    val owner: String,
    val ownerName: String,
    val stateName: String,
    val terrain: String,
    val type: String,
    val vp: Int
)

/** 全部官方国家/州/省份的数据层，供官方模式、解释器和地图使用。 */
class OfficialWorld(
    val countries: Map<String, OfficialCountry>,
    val states: Map<Int, OfficialState>,
    val provinces: Map<Int, OfficialProvince>,
    val adjacency: Map<Int, List<Int>> = emptyMap(),
    val centers: Map<Int, FloatArray> = emptyMap()
) {
    val owners: List<String> = states.values.map { it.owner }.filter { it.isNotEmpty() }.distinct()

    fun countryName(tag: String): String = countries[tag]?.name ?: if (tag.isEmpty()) "无主" else tag

    /** 把官方国家/州数据灌入触发器/效果运行时，国家与州可被真实脚本引用。 */
    fun toScriptWorld(): ScriptWorld {
        val world = ScriptWorld()
        for (c in countries.values) {
            val sc = world.country(c.tag)
            sc.isMajor = c.stateCount >= 20
        }
        for (s in states.values) {
            val st = world.state(s.id)
            st.owner = s.owner
            st.controller = s.owner
            st.vp = s.vp
            st.cores.addAll(s.cores)
            if (s.owner.isNotEmpty()) world.country(s.owner)
        }
        return world
    }

    companion object {
        private fun open(name: String): BufferedReader {
            val gz = Gdx.files.internal("hoi4_world/$name.tsv.gz")
            if (gz.exists()) {
                return GZIPInputStream(gz.read()).bufferedReader(Charsets.UTF_8)
            }
            val plain = Gdx.files.internal("hoi4_world/$name.tsv")
            if (plain.exists()) {
                return InputStreamReader(plain.read(), Charsets.UTF_8).buffered()
            }
            throw IllegalStateException("缺少官方世界数据: $name")
        }

        private fun rows(name: String, action: (List<String>) -> Unit) {
            open(name).use { reader ->
                reader.readLine()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    action(line.split("\t"))
                }
            }
        }

        fun load(): OfficialWorld {
            val countries = LinkedHashMap<String, OfficialCountry>()
            rows("countries") { p ->
                if (p.size < 8) return@rows
                val r = p[2].toIntOrNull() ?: 90
                val g = p[3].toIntOrNull() ?: 90
                val b = p[4].toIntOrNull() ?: 90
                countries[p[0]] = OfficialCountry(
                    p[0], p[1], (r shl 16) or (g shl 8) or b,
                    p[5].toIntOrNull() ?: 0,
                    p[6].toIntOrNull() ?: 0,
                    p[7].toIntOrNull() ?: 0
                )
            }
            val states = LinkedHashMap<Int, OfficialState>()
            rows("states") { p ->
                if (p.size < 8) return@rows
                val id = p[0].toIntOrNull() ?: return@rows
                states[id] = OfficialState(
                    id, p[1], p[2],
                    if (p[3].isEmpty()) emptyList() else p[3].split(","),
                    p[4], p[5], p[6].toIntOrNull() ?: 0,
                    if (p[7].isEmpty()) emptyList()
                    else p[7].split(" ").mapNotNull { it.toIntOrNull() }
                )
            }
            val provinces = LinkedHashMap<Int, OfficialProvince>()
            rows("provinces") { p ->
                if (p.size < 8) return@rows
                val id = p[0].toIntOrNull() ?: return@rows
                provinces[id] = OfficialProvince(
                    id, p[1].toIntOrNull() ?: 0, p[2], p[3], p[4],
                    p[5], p[6], p[7].toIntOrNull() ?: 0
                )
            }
            val adjacency = HashMap<Int, List<Int>>()
            rows("state_adjacency") { p ->
                if (p.size < 2) return@rows
                val sid = p[0].toIntOrNull() ?: return@rows
                adjacency[sid] = if (p[1].isEmpty()) emptyList()
                else p[1].split(",").mapNotNull { it.toIntOrNull() }
            }
            val centers = HashMap<Int, FloatArray>()
            rows("state_centers") { p ->
                if (p.size < 3) return@rows
                val sid = p[0].toIntOrNull() ?: return@rows
                val u = p[1].toFloatOrNull() ?: return@rows
                val v = p[2].toFloatOrNull() ?: return@rows
                centers[sid] = floatArrayOf(u, v)
            }
            return OfficialWorld(countries, states, provinces, adjacency, centers)
        }
    }
}
