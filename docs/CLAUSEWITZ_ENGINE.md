# 原版路径解析引擎（开发中）

目标：把正版《钢铁雄心4》的官方目录树原样放进本地数据根目录，由引擎直接读取：

```text
map/
events/
common/
history/
interface/
localisation/
gfx/
```

## 当前进度

- 已接入并分析的数据：
  - `map/`、`history/states/`、`common/countries/`、`common/country_tags/`、`localisation/`
  - `common/` 完整目录（ideas、national_focus、decisions、characters、scripted_effects、scripted_triggers、on_actions、technologies 等）
  - `history/` 完整目录
  - `interface/` 界面布局与 sprite 定义
- 已实现的地图查看器：
  - 读取官方 `provinces.bmp`、`definition.csv`、`history/states`、国家颜色与本地化
  - 生成世界政治地图，支持拖动、缩放、点击查看省份/州/国家/胜利点
- 已实现 Clausewitz 脚本解析器（Kotlin）：
  - 文件：`app/src/main/java/com/honggezinezi/hoi4/game/Clausewitz.kt`
  - 支持 `key = value`、`key = { ... }`、裸 token 列表、比较符（`>` `<` `>=` `<=`）、注释、BOM、引号字符串
  - 测试：解析 `common/national_focus/germany.txt` 得到 1 个国策树、首个国策树 438 个国策；解析 `common/ideas/GER.txt` 与 `history/states/1-France.txt` 成功
- 已开始接入官方 UI 贴图：
  - `tools/import_hoi4_gfx.py` 从 `gfx/interface/` 挑出顶栏背景与 PP/人力/工厂/装备/建设/紧张度图标，
    转成 `assets/hoi4_gfx/*.png`（本地忽略目录）
  - 有这些贴图时，顶栏自动切换为官方顶栏背景和图标数值布局；没有时回退到自绘 UI
- 已实现基础触发器/效果解释器：
  - 文件：`app/src/main/java/com/honggezinezi/hoi4/game/ClausewitzRuntime.kt`
  - 作用域：国家、州、ROOT / FROM、脚本化触发器/效果
  - 触发器：AND/OR/NOT、if/limit、tag、旗标、focus、idea、战争、state owner/controller、变量比较等
  - 效果：政治点、稳定度、战争支持、人力、经验、旗标、idea、变量、事件队列、core、转州、战争目标、吞并等
  - 已加载官方全部 `scripted_effects`（1,570 个）与 `scripted_triggers`（956 个）
  - 用官方 956 个脚本化触发器跑过无异常；目前仍有约 118 种触发器键未实现，会记录到 `unsupported`
  - 自检界面会直接执行一段合成 trigger/effect 脚本并显示结果

## 下一步

1. **数据根目录层**：按官方路径加载，支持本体 + DLC 的覆盖顺序；在本地忽略目录放官方文件
2. **继续完善解释器**：
   - Trigger 解释器：作用域（ROOT / FROM / PREV / 国家 / 州 / 省）、比较、变量、flag、focus/idea/战争/外交判断
   - Effect 解释器：政治点、稳定度、战争支持、工厂、装备、人力、关系、旗标、战争、吞并、core、idea 等
   - `on_actions`、事件触发、国策/决议执行
3. **实体模型**：把官方国家、州、省份、character、idea、technology 映射到新的引擎数据模型
4. **UI**：基于 `interface/*.gui` 与 `*.gfx` 重建界面，按需裁剪 `gfx/interface` 贴图

## 贴图裁剪（interface 引用统计）

`interface/` 中 `.gfx` 引用的贴图共 14,975 张，其中：

| 分类 | 数量 |
| --- | ---: |
| `gfx/interface` 顶层 | 531 |
| `gfx/interface/topbar` | 30 |
| `gfx/interface/counters` | 47 |
| `gfx/interface/focusview` | 71 |
| `gfx/interface/decisionview` | 60 |
| `gfx/interface/mapicons` | 63 |
| `gfx/interface/ideas` | 3,487 |
| `gfx/interface/goals` | 3,113 |
| `gfx/interface/technologies` | 1,321 |
| `gfx/interface/decisions` | 611 |
| `gfx/leaders` | 1,045 |
| `gfx/event_pictures` | 957 |

首批只需要核心 UI 组：顶层 + `topbar` + `counters` + `focusview` + `decisionview` + `mapicons`（约 800 张），
后续再按需加 `ideas`、`goals`、`decisions`、`technologies` 图标。

## 官方世界内容层（已接入数据层）

- `tools/build_official_world.py` 从 `map/definition.csv`、`history/states`、`common/countries`、`common/country_tags`、`history/countries` 和中文 `localisation` 生成：
  - `hoi4_world/countries.tsv.gz`：364 个国家标签、中文名、颜色、首都州、州数/核心数
  - `hoi4_world/states.tsv.gz`：1,081 个州、中文名、所有者、核心、类别、地形、胜利点、省份列表
  - `hoi4_world/provinces.tsv.gz`：13,413 个省份、所属州、所有者、地形、类型、胜利点
- `OfficialWorld.kt` 在 Kotlin 中加载上述数据，并提供 `toScriptWorld()`：
  - 把全部国家和州灌入触发器/效果运行时
  - 自检可执行 `GER = { owns_state = 64 }` 验证国家-州-触发器联动
- `OfficialResourcesScreen` 会显示官方世界数据统计与联动自检结果
- `OfficialMapScreen` 顶部显示 13,413 省 / 1,081 州 / 90 个有领土国家 / 364 个国家标签，并在省份信息中显示州核心与类别

当前边界：官方世界已经进入数据层和查看器，但主战役玩法（经济、军队、AI、存档）仍使用 Android 友好 Mod；把官方州级玩法接入主循环是下一步。

## 官方世界可玩模式（第一版）

- `tools/build_state_adjacency.py` 从官方省份地图像素和 `map/adjacencies.csv` 生成州邻接表：
  - 1,081 个州，2,400 条州邻接，其中 1,003 个州有相邻州
  - 跨海/海峡连接来自官方 `adjacencies.csv`
- `OfficialCampaign.kt`：官方世界最小可玩内核
  - 玩家可选择 90 个有领土国家中的任意一个
  - 日期推进（1936 起，按天）
  - 全部 1,081 州：所有者、初始驻军、征兵、相邻州移动、进攻、攻占
  - 轻量 AI：随机对相邻州发动进攻
  - 政治点与人力：每日增长，征兵消耗
  - 尚未接入：经济/工厂/装备、事件与国策、补给、外交宣战条件、官方完整 UI
- `OfficialCampaignScreen.kt`：可玩世界界面
  - 官方世界地图拖动/缩放/复位
  - 国家选择面板，可切换全部 90 个国家
  - 点击州选中，选中己方州后可征兵或进军
  - 顶栏显示国家、日期、政治点、人力、师数与速度
- 主菜单新增「官方世界」入口（检测到 `hoi4_world` 数据时显示）

这意味着官方世界已经从“预览”进入“能开局、能推进时间、能征兵、能移动/进攻”的第一版可玩阶段。
