package com.honggezinezi.hoi4.game

object WorldData {
    const val PLAYER_TAG = "GER"

    private fun edgeKey(a: Int, b: Int): Long =
        if (a < b) a.toLong() * 1000L + b else b.toLong() * 1000L + a

    private val seaEdgeKeys: Set<Long> =
        MapGeometry.seaEdges.map { edgeKey(it.first, it.second) }.toSet()

    fun isSeaEdge(a: Int, b: Int): Boolean = seaEdgeKeys.contains(edgeKey(a, b))

    private val medSeaProvinces = setOf(
        "马赛", "阿尔及尔", "罗马", "巴塞罗那", "开罗", "雅典", "那不勒斯", "的黎波里"
    )
    private val balticSeaProvinces = setOf(
        "哥本哈根", "哥德堡", "斯德哥尔摩", "塔林", "赫尔辛基"
    )

    /** 海域：0 北海与大西洋，1 波罗的海，2 地中海 */
    fun navalZoneOfEdge(a: Int, b: Int): Int {
        val pa = MapGeometry.provinces.getOrNull(a)?.name ?: ""
        val pb = MapGeometry.provinces.getOrNull(b)?.name ?: ""
        if (pa in medSeaProvinces || pb in medSeaProvinces) return 2
        if (pa in balticSeaProvinces || pb in balticSeaProvinces) return 1
        return 0
    }

    private data class CountrySeed(
        val tag: String,
        val name: String,
        val color: String,
        val capitalName: String,
        val pp: Float = 30f,
        val manpower: Int = 250_000,
        val civ: Int = 3,
        val mil: Int = 1,
        val equipment: Int = 100,
        val construction: Float = 20f,
        val fighters: Int = 0,
        val bombers: Int = 0,
        val warships: Int = 0
    )

    private val countrySeeds = listOf(
        CountrySeed("GER", "德国", "6b7a63", "柏林", 80f, 1_200_000, 14, 8, 600, 60f, 3, 2, 2),
        CountrySeed("FRA", "法国", "4f6fb0", "巴黎", 65f, 800_000, 9, 5, 350, 40f, 2, 1, 3),
        CountrySeed("ENG", "英国", "b05a5a", "伦敦", 80f, 900_000, 12, 6, 500, 50f, 3, 1, 5),
        CountrySeed("SOV", "苏联", "a34a4a", "莫斯科", 60f, 2_000_000, 16, 10, 800, 80f, 3, 2, 2),
        CountrySeed("ITA", "意大利", "5f9e6a", "罗马", 50f, 700_000, 8, 4, 300, 30f, 2, 1, 3),
        CountrySeed("POL", "波兰", "c7a35a", "华沙", 45f, 600_000, 5, 3, 180, 20f, 1, 0, 1),
        CountrySeed("SPA", "西班牙", "c98a4b", "马德里", 40f, 400_000, 4, 2, 120, 15f, 1, 0, 1),
        CountrySeed("POR", "葡萄牙", "6f8f5f", "里斯本", warships = 1),
        CountrySeed("IRE", "爱尔兰", "6fa080", "都柏林", warships = 1),
        CountrySeed("NET", "荷兰", "d08a3a", "阿姆斯特丹", fighters = 1, warships = 1),
        CountrySeed("BEL", "比利时", "c9a44a", "布鲁塞尔", fighters = 1),
        CountrySeed("DEN", "丹麦", "b56a7a", "哥本哈根", warships = 1),
        CountrySeed("NOR", "挪威", "7a8fb5", "奥斯陆", warships = 1),
        CountrySeed("SWE", "瑞典", "5f8fa0", "斯德哥尔摩", fighters = 1, warships = 2),
        CountrySeed("FIN", "芬兰", "9fb0a0", "赫尔辛基", warships = 1),
        CountrySeed("CZE", "捷克斯洛伐克", "9a8f6f", "布拉格", fighters = 1),
        CountrySeed("AUT", "奥地利", "b0a0b0", "维也纳"),
        CountrySeed("HUN", "匈牙利", "8a6f5f", "布达佩斯"),
        CountrySeed("YUG", "南斯拉夫", "6f7fa0", "贝尔格莱德", fighters = 1, warships = 1),
        CountrySeed("ROM", "罗马尼亚", "a0a060", "布加勒斯特", warships = 1),
        CountrySeed("BUL", "保加利亚", "7f9f6f", "索非亚", warships = 1),
        CountrySeed("GRE", "希腊", "6fa0c0", "雅典", warships = 2),
        CountrySeed("TUR", "土耳其", "a06f6f", "安卡拉", warships = 2),
        CountrySeed("BAL", "波罗的海", "7a7a9a", "里加", warships = 1),
        CountrySeed("SWI", "瑞士", "b06f6f", "伯尔尼", fighters = 1),
        CountrySeed("ALB", "阿尔巴尼亚", "8a3b3b", "地拉那", warships = 1)
    )

    // tag, 省份名, 类型 -> 初始数量
    private val unitSeeds = listOf(
        Triple("GER", "柏林", UnitType.INF) to 3,
        Triple("GER", "柏林", UnitType.ARMOR) to 1,
        Triple("GER", "莱茵兰", UnitType.INF) to 2,
        Triple("FRA", "巴黎", UnitType.INF) to 2,
        Triple("FRA", "里昂", UnitType.INF) to 1,
        Triple("FRA", "马赛", UnitType.INF) to 1,
        Triple("FRA", "阿尔及尔", UnitType.INF) to 1,
        Triple("ENG", "伦敦", UnitType.INF) to 3,
        Triple("ENG", "爱丁堡", UnitType.INF) to 1,
        Triple("ENG", "开罗", UnitType.INF) to 1,
        Triple("SOV", "莫斯科", UnitType.INF) to 4,
        Triple("SOV", "莫斯科", UnitType.ARMOR) to 2,
        Triple("SOV", "明斯克", UnitType.INF) to 2,
        Triple("SOV", "基辅", UnitType.INF) to 2,
        Triple("SOV", "列宁格勒", UnitType.INF) to 1,
        Triple("SOV", "顿河畔罗斯托夫", UnitType.INF) to 1,
        Triple("ITA", "罗马", UnitType.INF) to 2,
        Triple("ITA", "米兰", UnitType.INF) to 1,
        Triple("ITA", "那不勒斯", UnitType.INF) to 1,
        Triple("ITA", "的黎波里", UnitType.INF) to 1,
        Triple("POL", "华沙", UnitType.INF) to 3,
        Triple("SPA", "马德里", UnitType.INF) to 2,
        Triple("POR", "里斯本", UnitType.INF) to 1,
        Triple("IRE", "都柏林", UnitType.INF) to 1,
        Triple("NET", "阿姆斯特丹", UnitType.INF) to 1,
        Triple("BEL", "布鲁塞尔", UnitType.INF) to 1,
        Triple("DEN", "哥本哈根", UnitType.INF) to 1,
        Triple("NOR", "奥斯陆", UnitType.INF) to 1,
        Triple("SWE", "斯德哥尔摩", UnitType.INF) to 1,
        Triple("FIN", "赫尔辛基", UnitType.INF) to 1,
        Triple("CZE", "布拉格", UnitType.INF) to 1,
        Triple("AUT", "维也纳", UnitType.INF) to 1,
        Triple("HUN", "布达佩斯", UnitType.INF) to 1,
        Triple("YUG", "贝尔格莱德", UnitType.INF) to 1,
        Triple("ROM", "布加勒斯特", UnitType.INF) to 1,
        Triple("BUL", "索非亚", UnitType.INF) to 1,
        Triple("GRE", "雅典", UnitType.INF) to 1,
        Triple("TUR", "安卡拉", UnitType.INF) to 1,
        Triple("BAL", "里加", UnitType.INF) to 1,
        Triple("SWI", "伯尔尼", UnitType.INF) to 1,
        Triple("ALB", "地拉那", UnitType.INF) to 1
    )

    private data class PoliticalSeed(
        val ideology: String,
        val democratic: Float,
        val fascist: Float,
        val communist: Float,
        val neutral: Float,
        val stability: Float,
        val warSupport: Float
    )

    private val politicalSeeds = mapOf(
        "GER" to PoliticalSeed("fascist", 10f, 55f, 10f, 25f, 55f, 65f),
        "FRA" to PoliticalSeed("democratic", 55f, 10f, 20f, 15f, 45f, 35f),
        "ENG" to PoliticalSeed("democratic", 60f, 10f, 15f, 15f, 60f, 40f),
        "SOV" to PoliticalSeed("communist", 5f, 5f, 75f, 15f, 40f, 65f),
        "ITA" to PoliticalSeed("fascist", 15f, 60f, 10f, 15f, 55f, 60f),
        "POL" to PoliticalSeed("democratic", 45f, 15f, 15f, 25f, 50f, 50f),
        "SPA" to PoliticalSeed("democratic", 40f, 25f, 20f, 15f, 35f, 45f),
        "POR" to PoliticalSeed("neutral", 15f, 35f, 10f, 40f, 50f, 35f),
        "IRE" to PoliticalSeed("democratic", 60f, 10f, 10f, 20f, 55f, 30f),
        "NET" to PoliticalSeed("democratic", 60f, 10f, 10f, 20f, 60f, 35f),
        "BEL" to PoliticalSeed("democratic", 60f, 10f, 15f, 15f, 55f, 35f),
        "DEN" to PoliticalSeed("democratic", 60f, 10f, 10f, 20f, 60f, 30f),
        "NOR" to PoliticalSeed("democratic", 60f, 10f, 10f, 20f, 60f, 30f),
        "SWE" to PoliticalSeed("democratic", 60f, 10f, 10f, 20f, 60f, 30f),
        "FIN" to PoliticalSeed("democratic", 55f, 15f, 15f, 15f, 55f, 45f),
        "CZE" to PoliticalSeed("democratic", 50f, 15f, 15f, 20f, 50f, 40f),
        "AUT" to PoliticalSeed("neutral", 20f, 30f, 15f, 35f, 45f, 35f),
        "HUN" to PoliticalSeed("neutral", 15f, 40f, 10f, 35f, 45f, 40f),
        "YUG" to PoliticalSeed("democratic", 40f, 15f, 15f, 30f, 40f, 45f),
        "ROM" to PoliticalSeed("neutral", 20f, 30f, 10f, 40f, 40f, 45f),
        "BUL" to PoliticalSeed("neutral", 20f, 25f, 10f, 45f, 45f, 40f),
        "GRE" to PoliticalSeed("democratic", 50f, 15f, 15f, 20f, 45f, 40f),
        "TUR" to PoliticalSeed("democratic", 40f, 15f, 10f, 35f, 50f, 50f),
        "BAL" to PoliticalSeed("democratic", 45f, 15f, 15f, 25f, 45f, 35f),
        "SWI" to PoliticalSeed("democratic", 65f, 10f, 10f, 15f, 65f, 30f),
        "ALB" to PoliticalSeed("neutral", 20f, 30f, 5f, 45f, 35f, 35f)
    )

    // 省份战略资源产出（简化版：直接归到省份控制者）
    private val resourceSeeds = mapOf(
        "莱茵兰" to mapOf("steel" to 5),
        "柏林" to mapOf("steel" to 2, "tungsten" to 1),
        "波兹南" to mapOf("steel" to 1),
        "克拉科夫" to mapOf("steel" to 2),
        "里昂" to mapOf("steel" to 2, "aluminum" to 1, "tungsten" to 1),
        "巴黎" to mapOf("steel" to 1, "rubber" to 2, "aluminum" to 1),
        "马德里" to mapOf("steel" to 2, "aluminum" to 2, "tungsten" to 1),
        "巴塞罗那" to mapOf("steel" to 1),
        "爱丁堡" to mapOf("steel" to 2),
        "伦敦" to mapOf("steel" to 1, "rubber" to 3),
        "顿河畔罗斯托夫" to mapOf("steel" to 2, "oil" to 4, "chromium" to 2),
        "基辅" to mapOf("steel" to 2, "chromium" to 1),
        "米兰" to mapOf("steel" to 1, "tungsten" to 1),
        "维也纳" to mapOf("steel" to 1, "tungsten" to 1),
        "布拉格" to mapOf("steel" to 2),
        "布鲁塞尔" to mapOf("steel" to 1, "rubber" to 1),
        "明斯克" to mapOf("steel" to 1, "tungsten" to 1),
        "斯德哥尔摩" to mapOf("steel" to 2),
        "哥德堡" to mapOf("steel" to 1, "aluminum" to 1, "chromium" to 1),
        "伯尔尼" to mapOf("steel" to 1),
        "布加勒斯特" to mapOf("oil" to 6, "aluminum" to 1),
        "克卢日" to mapOf("oil" to 1),
        "安卡拉" to mapOf("oil" to 1, "tungsten" to 1, "chromium" to 2),
        "伊斯坦布尔" to mapOf("chromium" to 1),
        "的黎波里" to mapOf("oil" to 2),
        "阿尔及尔" to mapOf("oil" to 1, "rubber" to 1),
        "开罗" to mapOf("oil" to 1, "rubber" to 1),
        "阿姆斯特丹" to mapOf("rubber" to 2),
        "布达佩斯" to mapOf("aluminum" to 2),
        "罗马" to mapOf("aluminum" to 1),
        "奥斯陆" to mapOf("aluminum" to 1),
        "贝尔格莱德" to mapOf("aluminum" to 1, "chromium" to 1),
        "里斯本" to mapOf("tungsten" to 4),
        "莫斯科" to mapOf("tungsten" to 1),
        "雅典" to mapOf("chromium" to 1),
        "地拉那" to mapOf("chromium" to 1)
    )

    private fun nameToId(): Map<String, Int> =
        MapGeometry.provinces.associate { it.name to it.id }

    fun createProvinces(): List<Province> {
        val list = MapGeometry.provinces.map { p ->
            Province(
                p.id, p.name, p.owner, p.owner, Terrain.valueOf(p.terrain), p.vp, p.polygons,
                resourceSeeds[p.name] ?: emptyMap()
            )
        }
        for ((a, b) in MapGeometry.adjacency) {
            if (a in list.indices && b in list.indices) {
                list[a].neighbors.add(b)
                list[b].neighbors.add(a)
            }
        }
        for ((a, b) in MapGeometry.seaEdges) {
            if (a in list.indices && b in list.indices) {
                list[a].neighbors.add(b)
                list[b].neighbors.add(a)
            }
        }
        return list
    }

    fun createCountries(): LinkedHashMap<String, Country> {
        val ids = nameToId()
        val map = LinkedHashMap<String, Country>()
        for (s in countrySeeds) {
            map[s.tag] = Country(
                s.tag, s.name, colorHex(s.color), ids[s.capitalName] ?: 0,
                s.pp, s.manpower, s.civ, s.mil, s.equipment, s.construction,
                s.fighters, s.bombers, s.warships
            )
        }
        // 初始阵营：德国领导轴心国，英法领导同盟国，苏联领导共产国际
        map["GER"]?.faction = "axis"
        map["ENG"]?.faction = "allies"
        map["FRA"]?.faction = "allies"
        map["SOV"]?.faction = "comintern"
        for (c in map.values) {
            val p = politicalSeeds[c.tag] ?: continue
            c.ideology = p.ideology
            c.supportDemocratic = p.democratic
            c.supportFascist = p.fascist
            c.supportCommunist = p.communist
            c.supportNeutral = p.neutral
            c.stability = p.stability
            c.warSupport = p.warSupport
            // 民主国家从 1937 年开始，每 4 年举行一次选举
            c.nextElectionYear = if (p.ideology == "democratic") 1937 else 0
        }
        return map
    }

    fun createDivisions(): List<Division> {
        val ids = nameToId()
        val out = mutableListOf<Division>()
        var id = 1
        for ((seed, count) in unitSeeds) {
            val provinceId = ids[seed.second] ?: continue
            repeat(count) {
                out.add(Division(id++, seed.first, seed.third, provinceId))
            }
        }
        return out
    }

    fun provinceCount() = MapGeometry.provinces.size
}
