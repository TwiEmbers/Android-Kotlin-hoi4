package com.honggezinezi.hoi4.game

/**
 * 存档 DTO。字段都用 @JvmField 公开，交给 libGDX Json 直接序列化。
 * 集合统一用数组，避免反序列化时丢失元素类型。
 */
class SaveData {
    @JvmField var version = 13
    /** 地图标识；旧地图存档没有该字段时拒绝读取，避免省份错位。 */
    @JvmField var mapId = ""
    @JvmField var year = 1936
    @JvmField var month = 1
    @JvmField var day = 1
    @JvmField var hour = 0
    @JvmField var speed = 0
    @JvmField var tension = 20
    @JvmField var nextDivisionId = 1000
    @JvmField var provinces: Array<ProvinceSave> = emptyArray()
    @JvmField var countries: Array<CountrySave> = emptyArray()
    @JvmField var divisions: Array<DivisionSave> = emptyArray()
    @JvmField var battles: Array<BattleSave> = emptyArray()
    @JvmField var wars: Array<WarSave> = emptyArray()
    @JvmField var firedEvents: Array<String> = emptyArray()
    @JvmField var pendingEventId = ""
    @JvmField var relations: Array<RelationSave> = emptyArray()
}

class ProvinceSave {
    @JvmField var id = 0
    @JvmField var owner = ""
    @JvmField var controller = ""
    @JvmField var resistance = -1f
}

class CountrySave {
    @JvmField var tag = ""
    @JvmField var politicalPower = 0f
    @JvmField var manpower = 0
    @JvmField var civFactories = 0
    @JvmField var milFactories = 0
    @JvmField var equipment = 0
    @JvmField var construction = 0f
    @JvmField var aiWarCooldown = 0
    @JvmField var aiOrderCooldown = 0
    @JvmField var alive = true
    @JvmField var trainingQueue: Array<TrainingSave> = emptyArray()
    @JvmField var currentFocus = ""
    @JvmField var focusProgressDays = 0
    @JvmField var completedFocuses: Array<String> = emptyArray()
    @JvmField var researchQueue: Array<ResearchSave> = emptyArray()
    @JvmField var completedTechs: Array<String> = emptyArray()
    @JvmField var researchSpeed = 1f
    @JvmField var factoryOutput = 1f
    @JvmField var constructionSpeed = 1f
    @JvmField var infantryAttackBonus = 0f
    @JvmField var infantryDefenseBonus = 0f
    @JvmField var armorAttackBonus = 0f
    @JvmField var armorDefenseBonus = 0f
    // -1 表示旧存档没有该字段，读取时保留初始值
    @JvmField var fighters = -1
    @JvmField var bombers = -1
    @JvmField var warships = -1
    // "?" 表示旧存档没有阵营字段，读取时保留初始阵营
    @JvmField var faction = "?"
    @JvmField var armies: Array<ArmySave> = emptyArray()
    // 哨兵值：旧存档没有这些字段时保留 WorldData 里的初始政治状态
    @JvmField var ideology = ""
    @JvmField var supportDemocratic = -1f
    @JvmField var supportFascist = -1f
    @JvmField var supportCommunist = -1f
    @JvmField var supportNeutral = -1f
    @JvmField var stability = -1f
    @JvmField var warSupport = -1f
    @JvmField var conscriptionLaw = -1
    @JvmField var economyLaw = -1
    @JvmField var nextElectionYear = -1
    @JvmField var tradeDeals: Array<TradeSave> = emptyArray()
    @JvmField var warGoals: Array<String> = emptyArray()
    @JvmField var airDeployments: Array<AirSave> = emptyArray()
    @JvmField var navyDeployments: Array<NavySave> = emptyArray()
    @JvmField var guarantees: Array<String> = emptyArray()
    @JvmField var intelOn: Array<IntelSave> = emptyArray()
}

class IntelSave {
    @JvmField var target = ""
    @JvmField var value = 0f
}

class AirSave {
    @JvmField var region = 0
    @JvmField var fighters = 0
    @JvmField var bombers = 0
    @JvmField var mission = ""
}

class NavySave {
    @JvmField var zone = 0
    @JvmField var ships = 0
    @JvmField var mission = ""
}

class TradeSave {
    @JvmField var resource = ""
    @JvmField var partner = ""
    @JvmField var amount = 3
}

class ArmySave {
    @JvmField var id = 0
    @JvmField var name = ""
    @JvmField var autoAttack = false
    @JvmField var plan = ""
    @JvmField var generalName = ""
    @JvmField var generalLevel = 0
    @JvmField var generalXp = 0f
    @JvmField var generalAttack = 0
    @JvmField var generalDefense = 0
    @JvmField var generalPlanning = 0
    @JvmField var generalLogistics = 0
    @JvmField var generalTraits: Array<String> = emptyArray()
}

class RelationSave {
    @JvmField var a = ""
    @JvmField var b = ""
    @JvmField var value = 0
}

class ResearchSave {
    @JvmField var techId = ""
    @JvmField var daysLeft = 0
}

class TrainingSave {
    @JvmField var type = "INF"
    @JvmField var templateId = ""
    @JvmField var hoursLeft = 0
}

class DivisionSave {
    @JvmField var id = 0
    @JvmField var owner = ""
    @JvmField var type = "INF"
    @JvmField var province = 0
    @JvmField var strength = 100f
    @JvmField var org = 100f
    @JvmField var progress = 0f
    @JvmField var battleTarget = -1
    @JvmField var armyId = 0
    @JvmField var templateId = ""
    /** 逗号分隔的路径省份 id */
    @JvmField var path = ""
}

class BattleSave {
    @JvmField var targetProvince = 0
    @JvmField var attackerOwner = ""
    @JvmField var hours = 0
}

class WarSave {
    @JvmField var a = ""
    @JvmField var b = ""
    @JvmField var days = 0
}
