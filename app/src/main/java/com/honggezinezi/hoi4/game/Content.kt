package com.honggezinezi.hoi4.game

data class FocusDef(
    val id: String,
    val name: String,
    val desc: String,
    val days: Int,
    val prereq: String?,
    val ownerTag: String? = null
)

data class TechDef(
    val id: String,
    val name: String,
    val desc: String,
    val days: Int,
    val prereq: String?
)

data class DivisionTemplate(
    val id: String,
    val name: String,
    val category: UnitType,
    val width: Float,
    val attack: Float,
    val defense: Float,
    val speed: Float,
    val manpower: Int,
    val equipment: Int,
    val trainDays: Int,
    val desc: String
)

data class GeneralTrait(
    val id: String,
    val name: String,
    val desc: String,
    val attack: Float = 0f,
    val defense: Float = 0f,
    val planning: Float = 0f,
    val infantryAttack: Float = 0f,
    val armorAttack: Float = 0f,
    val speed: Float = 0f,
    val orgRecovery: Float = 0f
)

data class EventOptionDef(
    val label: String,
    val effectText: String
)

data class EventDef(
    val id: String,
    val title: String,
    val body: String,
    val options: List<EventOptionDef>
)

object Content {
    val airRegionNames = listOf("北欧", "西欧", "中欧", "南欧与地中海", "东欧与近东")

    /** 按省份中心点划分 5 个空域：东欧、北欧、南欧/地中海、西欧、中欧 */
    fun airRegionOf(x: Float, y: Float): Int = when {
        x >= 680f -> 4
        y >= 480f -> 0
        y < 300f -> 3
        x < 330f -> 1
        else -> 2
    }

    val airMissionIds = listOf("superiority", "cas", "strategic")
    val airMissionNames = mapOf(
        "superiority" to "制空",
        "cas" to "近距支援",
        "strategic" to "战略轰炸"
    )

    fun airMissionName(id: String?): String = airMissionNames[id] ?: "制空"

    fun nextAirMission(id: String?): String {
        val idx = airMissionIds.indexOf(id)
        return airMissionIds[(idx + 1) % airMissionIds.size]
    }

    val navalZoneNames = listOf("北海与大西洋", "波罗的海", "地中海")

    val navalMissionIds = listOf("patrol", "escort", "raid")
    val navalMissionNames = mapOf(
        "patrol" to "巡逻",
        "escort" to "护航",
        "raid" to "破交"
    )

    fun navalMissionName(id: String?): String = navalMissionNames[id] ?: "巡逻"

    fun nextNavalMission(id: String?): String {
        val idx = navalMissionIds.indexOf(id)
        return navalMissionIds[(idx + 1) % navalMissionIds.size]
    }

    fun initialNavalZone(tag: String): Int = when (tag) {
        "SWE", "FIN", "BAL", "POL", "SOV" -> 1
        "ITA", "GRE", "TUR", "YUG", "ROM", "BUL", "ALB" -> 2
        else -> 0
    }

    val planNames = mapOf(
        "garrison" to "驻防",
        "offensive" to "进攻线",
        "spearhead" to "突进"
    )

    fun planName(id: String): String = planNames[id] ?: "驻防"

    val generalTraits = listOf(
        GeneralTrait("offensive", "进攻专家", "所有部队攻击+10%", attack = 0.10f),
        GeneralTrait("defensive", "防御专家", "所有部队防御+10%", defense = 0.10f),
        GeneralTrait("armor", "装甲先锋", "装甲师攻击+15%", armorAttack = 0.15f),
        GeneralTrait("infantry", "步兵专家", "步兵攻击+10%", infantryAttack = 0.10f),
        GeneralTrait("planner", "计划大师", "进攻计划额外攻击+10%", planning = 0.10f),
        GeneralTrait("logistics", "后勤专家", "每日组织度恢复+1", orgRecovery = 1f),
        GeneralTrait("fast", "快速部署", "移动速度+10%", speed = 0.10f)
    )

    fun traitById(id: String?): GeneralTrait? =
        if (id == null) null else generalTraits.firstOrNull { it.id == id }

    private val generalNames = mapOf(
        "GER" to listOf("曼施坦因", "古德里安", "隆美尔", "莫德尔", "伦德施泰特", "克鲁格", "保卢斯", "克莱斯特"),
        "FRA" to listOf("戴高乐", "甘末林", "贝当", "魏刚", "朱安", "勒克莱尔"),
        "ENG" to listOf("蒙哥马利", "亚历山大", "蒙巴顿", "布鲁克", "韦维尔", "奥金莱克"),
        "SOV" to listOf("朱可夫", "罗科索夫斯基", "科涅夫", "崔可夫", "华西列夫斯基", "马利诺夫斯基"),
        "ITA" to listOf("格拉齐亚尼", "梅塞", "巴多格里奥", "卡瓦莱罗", "古佐尼"),
        "POL" to listOf("雷兹-希米格维", "索斯恩科夫斯基", "安德斯", "库特谢巴"),
        "SPA" to listOf("佛朗哥", "罗霍", "巴伦西亚", "莫拉")
    )

    fun generalNameFor(tag: String, armyId: Int): String {
        val pool = generalNames[tag]
        if (pool != null && pool.isNotEmpty()) {
            return pool[(armyId - 1) % pool.size]
        }
        return "第${armyId}集团军将领"
    }

    val resourceIds = listOf("steel", "oil", "rubber", "aluminum", "tungsten", "chromium")
    val resourceNames = mapOf(
        "steel" to "钢铁",
        "oil" to "石油",
        "rubber" to "橡胶",
        "aluminum" to "铝",
        "tungsten" to "钨",
        "chromium" to "铬"
    )

    val templates = listOf(
        DivisionTemplate("inf_basic", "步兵师", UnitType.INF, 12f, 0.8f, 1.0f, 55f, 3000, 150, 30, "6个步兵营 · 宽度12"),
        DivisionTemplate("inf_72", "七步二炮", UnitType.INF, 20f, 1.8f, 1.1f, 50f, 5000, 350, 45, "7步兵营+2炮兵营 · 宽度20"),
        DivisionTemplate("armor", "装甲师", UnitType.ARMOR, 20f, 3.0f, 1.6f, 80f, 2500, 500, 50, "6装甲营+4步兵营 · 宽度20"),
        DivisionTemplate("inf_40", "四十宽主力师", UnitType.INF, 40f, 3.2f, 1.6f, 45f, 9000, 700, 65, "14步兵营+4炮兵营 · 宽度40")
    )

    fun template(id: String): DivisionTemplate? = templates.firstOrNull { it.id == id }

    /** 按战斗宽度上限选出能同时交战的部队，超出宽度的师作为预备队。 */
    fun selectEngaged(divisions: List<Division>, widthCap: Float): List<Division> {
        val out = ArrayList<Division>()
        var used = 0f
        for (d in divisions) {
            if (used + d.width <= widthCap + 0.001f) {
                out.add(d)
                used += d.width
            }
        }
        return out
    }

    val ideologies = listOf(
        "democratic" to "民主主义",
        "fascist" to "法西斯主义",
        "communist" to "共产主义",
        "neutral" to "中立主义"
    )

    val conscriptionLaws = listOf("志愿兵役制", "义务兵役制", "普遍征兵制", "全民动员")
    val economyLaws = listOf("民用经济", "部分动员", "战时经济", "总动员")

    fun ideologyName(id: String): String =
        ideologies.firstOrNull { it.first == id }?.second ?: "中立主义"

    val focuses = listOf(
        FocusDef("four_year_plan", "四年计划", "军用工厂+2，建设点+50", 120, null),
        FocusDef("rearmament", "重整军备", "军用工厂+2，装备+200", 120, "four_year_plan"),
        FocusDef("infrastructure", "基础设施建设", "民用工厂+2", 90, null),
        FocusDef("industrial_integration", "工业整合", "民用工厂+1，军用工厂+1", 120, "infrastructure"),
        FocusDef("military_industry", "军事工业扩张", "军用工厂+2，装备+300", 120, null),
        FocusDef("conscription", "征兵改革", "人力+5万", 90, null),
        FocusDef("armor_doctrine", "装甲部队学说", "装甲攻击+15%，装甲防御+10%", 150, "rearmament"),
        FocusDef("total_mobilization", "总动员", "人力+10万，建设速度+10%", 150, "conscription"),
        FocusDef("rhineland_focus", "重占莱茵兰", "德国历史国策：政治+20，战争支持+5", 70, null, "GER"),
        FocusDef("anschluss_focus", "德奥合并", "德国历史国策：吞并奥地利，紧张度+5；若奥地利已不存在则政治+25", 90, "rhineland_focus", "GER"),
        FocusDef("sudetenland_focus", "苏台德要求", "德国历史国策：夺取布拉迪斯拉发，紧张度+10；若捷克已不存在则政治+25", 90, "anschluss_focus", "GER"),
        FocusDef("danzig_focus", "但泽或战争", "德国历史国策：获得对波兰的战争目标，战争支持+5", 80, "sudetenland_focus", "GER")
    )

    val techs = listOf(
        TechDef("wep1", "步兵武器 I", "步兵攻击+15%", 45, null),
        TechDef("wep2", "步兵武器 II", "步兵攻击+15%，步兵防御+10%", 60, "wep1"),
        TechDef("arm1", "装甲技术 I", "装甲攻击+20%", 60, null),
        TechDef("arm2", "装甲技术 II", "装甲攻击+20%，装甲防御+15%", 90, "arm1"),
        TechDef("ind1", "工业技术 I", "工厂产出+15%", 60, null),
        TechDef("ind2", "工业技术 II", "工厂产出+15%", 90, "ind1"),
        TechDef("con1", "建设技术 I", "建设速度+15%", 45, null),
        TechDef("res1", "科研方法 I", "科研速度+15%", 60, null),
        TechDef("doc1", "陆军学说", "步兵防御+10%", 90, "wep1")
    )

    val events = listOf(
        EventDef(
            "rhineland",
            "进军莱茵兰",
            "1936年3月7日，德军开进莱茵兰非军事区。英法会如何反应？这是冒险，也是重新确立大国地位的机会。",
            listOf(
                EventOptionDef("重申主权", "政治点+30，紧张度+5"),
                EventOptionDef("保持克制", "政治点+10")
            )
        ),
        EventDef(
            "spain_civil_war",
            "西班牙内战",
            "西班牙内战爆发，欧洲各国都在观望。是否要派出一支志愿部队？",
            listOf(
                EventOptionDef("派遣志愿军", "获得1个步兵师，紧张度+5"),
                EventOptionDef("保持中立", "政治点+15")
            )
        ),
        EventDef(
            "anschluss",
            "德奥合并",
            "奥地利政局动荡，国内要求合并的呼声高涨。这是扩张版图的机会，也可能引发列强警惕。",
            listOf(
                EventOptionDef("和平合并奥地利", "吞并奥地利，紧张度+5"),
                EventOptionDef("尊重奥地利独立", "政治点+25")
            )
        ),
        EventDef(
            "strike",
            "工人罢工",
            "军工城市的工人走上街头，要求提高待遇。工厂停摆正在影响生产。",
            listOf(
                EventOptionDef("提高工资", "政治点-30（不足则损失100装备）"),
                EventOptionDef("武力镇压", "政治点+10，人力-3000")
            )
        ),
        EventDef(
            "boom",
            "工业投资热潮",
            "市场对军工与基建的需求旺盛，政府有一笔额外资金可以投入。",
            listOf(
                EventOptionDef("扩大军工生产", "装备+150"),
                EventOptionDef("兴建基础设施", "建设点+60"),
                EventOptionDef("充实国库", "政治点+25")
            )
        ),
        EventDef(
            "munich",
            "慕尼黑协定",
            "1938年9月，英法德意首脑在慕尼黑会晤。捷克斯洛伐克被要求交出苏台德地区，绥靖政策走到顶点。",
            listOf(
                EventOptionDef("强压捷克让步", "吞并布拉迪斯拉发，紧张度+10"),
                EventOptionDef("放弃领土要求", "政治点+30，稳定度+5")
            )
        ),
        EventDef(
            "polish_guarantee",
            "英法保障波兰独立",
            "1939年3月，德国吞并捷克斯洛伐克后，英法宣布保障波兰独立。一旦波兰遭到进攻，英法将被迫参战。",
            listOf(
                EventOptionDef("外交抗议", "英法保障波兰独立，紧张度+5"),
                EventOptionDef("不予理会", "英法保障波兰独立，战争支持+3")
            )
        ),
        EventDef(
            "molotov",
            "苏德互不侵犯条约",
            "1939年8月，苏联向德国递出橄榄枝。意识形态的死敌也能暂时握手，但这份条约能维持多久？",
            listOf(
                EventOptionDef("签署条约", "德苏关系+60，紧张度+5"),
                EventOptionDef("拒绝谈判", "德苏关系-30，紧张度+10")
            )
        ),
        EventDef(
            "danzig",
            "但泽危机",
            "1939年8月末，德国要求波兰交出但泽走廊，波兰拒绝让步。战争一触即发。",
            listOf(
                EventOptionDef("但泽或战争！", "立即向波兰宣战，战争支持+10，紧张度+15"),
                EventOptionDef("和平解决", "政治点+30，稳定度+5"),
                EventOptionDef("暂缓行动", "战争支持+10")
            )
        ),
        EventDef(
            "winterwar",
            "冬季战争",
            "1939年11月30日，苏联进攻芬兰。弱小的芬兰能挡住巨熊吗？各国都在观望。",
            listOf(
                EventOptionDef("秘密支援芬兰", "芬兰获得1个步兵师，德苏关系-20，紧张度+5"),
                EventOptionDef("保持中立", "政治点+10")
            )
        ),
        EventDef(
            "barbarossa",
            "巴巴罗萨行动",
            "1941年6月22日，德国集结重兵准备进攻苏联。东线的泥泞、严寒和纵深将考验任何侵略者。",
            listOf(
                EventOptionDef("发动巴巴罗萨", "立即向苏联宣战，战争支持+10，紧张度+15"),
                EventOptionDef("维持和平", "政治点+20，稳定度+5")
            )
        ),
        EventDef(
            "pearl_harbor",
            "珍珠港事件",
            "1941年12月7日，日本偷袭珍珠港，美国卷入战争，世界大战彻底全球化。",
            listOf(
                EventOptionDef("与美国进入战争状态", "战争支持+5，稳定度-3，紧张度+20"),
                EventOptionDef("避免与美国冲突", "稳定度+2，政治点+5")
            )
        )
    )

    fun focus(id: String): FocusDef? = focuses.firstOrNull { it.id == id }
    fun tech(id: String): TechDef? = techs.firstOrNull { it.id == id }
    fun event(id: String): EventDef? = events.firstOrNull { it.id == id }
}
