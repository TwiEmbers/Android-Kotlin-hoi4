<div align="center">

<img src="docs/banner.png" alt="钢铁雄心4 移动端精简版" width="100%">

# 钢铁雄心4 · 移动端精简版

**用 Kotlin + libGDX 写给安卓的大战略游戏：没玩过原版，也能看懂钢4黑话与常见讨论。**

![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![libGDX](https://img.shields.io/badge/libGDX-1.13.1-E44D26)
![Android](https://img.shields.io/badge/Android-5.0%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-9A7B2F)
![Status](https://img.shields.io/badge/status-playable-brightgreen)

</div>

---

## 这是什么

一个**非盈利、同人学习性质**的《钢铁雄心4》移动端精简版。它保留了原版玩家最常讨论的系统，并用一个可玩的简化引擎把术语、黑话和策略思路串起来：

- 政治、选举、稳定度、战争支持度、法案与决议
- 资源、贸易、装备生产、师模板与战斗宽度
- 将领、特质、作战计划、补给与包围
- 区域制空权、空军任务、海区舰队、护航/破交与跨海登陆
- 外交、战争目标、保障独立、志愿军、租借、情报与抵抗
- 历史事件链、国策树、和平会议与傀儡国
- 内置 65 条钢4术语图鉴与 6 页新手指南
- 可选的原版文本资料库导入工具（需自备正版游戏文件）

> 本项目与 Paradox Interactive 没有关联。仓库不包含《钢铁雄心4》的官方美术、文本或本地化文件，详见下方[版权声明](#版权与免责声明)。

## 预览

| 地图生成预览 | UI 贴图风格预览 |
| :---: | :---: |
| <img src="docs/map_preview.png" width="100%"> | <img src="docs/ui_textures.png" width="100%"> |
| 150 个省份、26 个国家，基于 Natural Earth 的真实国界，次级区域更密、省界带平滑扰动 | 面板、按钮、顶栏、徽章、兵牌全部为程序化原创贴图 |

## 已实现的系统

| 模块 | 内容 |
| --- | --- |
| 地图与时间 | 150 省 / 26 国；1936-01-01 开局；暂停与 1~5 倍速；按小时结算；手机端地图可折叠右侧面板、按钮缩放、双击放大、单指拖动与双指捏合 |
| 政治与内政 | 4 种意识形态、四党支持率、选举、稳定度、战争支持度、执政党宣传、兵役/经济法案、政治决议 |
| 经济与资源 | 6 种战略资源（钢/油/橡胶/铝/钨/铬）、资源满足率、贸易协定（10 政治 + 1 民工）、民用/军用工厂、装备与建设 |
| 陆军与编制 | 4 种师模板（步兵师/七步二炮/装甲师/四十宽主力师）、战斗宽度上限、预备队；训练队列；补给网络、包围断补给、损耗、抵抗 |
| 将领与计划 | 将领属性（攻/防/计划/后勤）、7 种特质、经验与授勋、驻防/进攻线/突进三种作战计划、自动推进 |
| 空军 | 5 个空域部署；制空、近距支援、战略轰炸三种任务 |
| 海军 | 3 个海域部署；巡逻、护航、破交；跨海与登陆需要对应海域制海权 |
| 外交 | 关系、阵营、宣战、停战、正当化战争目标、保障独立、邀请入阵营、志愿军、租借、情报渗透 |
| 历史与国策 | 历史事件链（莱茵兰、德奥合并、慕尼黑、苏德条约、但泽、冬季战争、巴巴罗萨、珍珠港等）；12 个国策（含德国历史国策）；9 项科技 |
| 和平与抵抗 | 玩家打赢后的和平会议：吞并 / 扶植傀儡；抵抗度、驻军镇压、情报加成；占领区破坏 |
| 教学与资料 | 65 条术语图鉴、6 页新手指南、可搜索的原版事件/国策/决议资料库（自备数据导入）、原版世界地图查看器（自备地图数据） |
| 存档 | version 13；保存政治、贸易、将领、海空军部署、抵抗、战争目标等；同地图旧档自动兼容 |

更完整的逐版本开发记录见 [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md)。

## 构建

### 环境

- JDK 17
- Android SDK Platform 35、Build-Tools 35.0.0
- Gradle 8.11.1（仓库自带 wrapper）
- 无需 NDK

### 命令行

```bash
git clone https://github.com/TwiEmbers/Android-Kotlin-hoi4.git
cd Android-Kotlin-hoi4

# Linux / macOS / Termux(AndroidIDE)：
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug

# Windows：
gradlew.bat assembleDebug
```

APK 输出：`app/build/outputs/apk/debug/app-debug.apk`

也可以在 Android Studio 中直接打开工程。`local.properties` 不提交，Android Studio 会自动生成；命令行构建可用 `ANDROID_HOME` 环境变量。

### 在手机上构建

工程已经在 AndroidIDE / Termux 的 proot 环境里构建过。注意 `/sdcard` 分区不可执行，需用：

```bash
sh ./gradlew --no-daemon assembleDebug
```

如果没有 `aapt2`，可安装 Termux 的 aarch64 版并配置 Gradle 的 `android.aapt2FromMavenOverride`。

## 操作

- 单指拖动地图，双指缩放
- 先点自己的省份，再点目标省份：移动或进攻
- 顶栏：暂停与速度、日期、政治/人力/工厂等概况
- 右侧「国家指令」：训练师团、建造工厂、宣战/停战、新手指南、资料库、国策与科研、保存/读取
- 右侧「国策与科研」弹层含 10 个分页：国策、科研、军工、外交、编队、政治、图鉴、经济、空军、海军
- 选中省份后底栏显示地形、胜利点、宽度上限、补给与抵抗度
- 新手指南会在打开时暂停游戏

## 原版资料库（可选，自备正版文件）

仓库**不包含**官方文本数据。游戏内「原版资料库」的数据需要由正版游戏文件在本地生成：

1. 从你的《钢铁雄心4》安装目录取出这些文件夹：
   - `localisation/`
   - `events/`
   - `common/national_focus/`
   - `common/decisions/`
   - 可选：`common/scripted_effects/`、`common/ideas/`、`common/characters/`
2. 放到一个目录，例如 `hoi4_export/`
3. 运行导入脚本：

```bash
python3 tools/import_hoi4.py --input /path/to/hoi4_export
```

脚本会在 `app/src/main/assets/hoi4/` 生成 `events.tsv.gz`、`focuses.tsv.gz`、`decisions.tsv.gz`，然后重新构建 APK 即可。

规则与说明：

- 生成的 `app/src/main/assets/hoi4/` 已在 `.gitignore` 中，**不要提交到 GitHub**
- 当前阶段资料库展示的是原版**文本与结构数据**（事件标题/描述/选项、国策名称/描述/前置/耗时、决议标题/描述/分类），尚未把官方脚本的触发条件和效果逐条转换为游戏逻辑
- 如果你愿意，后续可以继续做“原版脚本效果映射”
- 不要将生成的资料库或用它构建的 APK 对外分发

## 原版地图查看器（可选，自备正版文件）

仓库同样不包含官方地图素材。`tools/import_hoi4_map.py` 可以把正版游戏的地图数据转换成可浏览的世界政治地图：

```bash
python3 tools/import_hoi4_map.py \
  --map-dir /path/to/hoi4/map \
  --states-dir /path/to/hoi4/history/states \
  --countries-dir /path/to/hoi4/common/countries \
  --tags-file /path/to/hoi4/common/country_tags/00_countries.txt \
  --loc-dir /path/to/hoi4/localisation/simp_chinese \
  --out local_game_data/official_map_preview.png \
  --assets-dir app/src/main/assets/hoi4_map
```

生成完成后重新编译 APK，主菜单会出现「原版地图」按钮：

- 支持拖动、双指缩放
- 点击省份显示州名、所有者、地形、类型和胜利点
- 数据来自 `provinces.bmp`、`definition.csv`、`history/states`、国家颜色和本地化

说明：

- `app/src/main/assets/hoi4_map/` 已在 `.gitignore` 中，不要提交
- 目前是**查看器**，还不是可玩地图；把原版地图接入游戏玩法需要把州/省模型、邻接关系、国家和 AI 全部转成引擎数据，工程量较大
- 生成的地图 PNG 只适合本地个人使用，不要公开分发

## 工具链

原版脚本解析器的架构、进度与贴图裁剪计划见 [docs/CLAUSEWITZ_ENGINE.md](docs/CLAUSEWITZ_ENGINE.md)。

| 脚本 | 作用 |
| --- | --- |
| `tools/generate_map.py` | 从 Natural Earth 50m 数据生成 150 省地图与 `MapGeometry.kt` |
| `tools/generate_art.py` | 程序化生成地图贴图、国旗、面板、按钮、顶栏、徽章、兵牌 |
| `tools/generate_branding.py` | 生成启动图标、仓库横幅、Logo |
| `tools/import_hoi4.py` | 解析用户自备的钢4文本/脚本，生成原版资料库数据包 |
| `tools/import_hoi4_map.py` | 解析用户自备的钢4地图/州/国家数据，生成原版地图预览与查看器数据 |
| `tools/import_hoi4_gfx.py` | 从 `gfx/interface` 挑选核心 UI 贴图（顶栏/图标）转为 Android PNG |
| `tools/render_map_preview.py` | 从地形贴图和省份数据生成带名称的 `docs/map_preview.png` |

依赖 Python 3、Pillow、shapely（地图脚本还需要 Natural Earth 数据）。地图与 UI 贴图都是程序化生成的，不依赖官方素材。

## 项目结构

```text
app/src/main/java/com/honggezinezi/hoi4/
├── game/      # 引擎：政治、经济、军事、海空军、外交、事件、存档
├── screens/   # 主菜单、游戏主界面
├── render/    # 地图渲染
├── ui/        # UiKit、音效、字体
└── ...
app/src/main/assets/
├── map/       # 地形与海洋贴图（程序生成）
├── ui/        # 面板、按钮、徽章、兵牌（程序生成）
├── flags/     # 程序生成国旗
├── sounds/    # 简易音效
├── fonts/     # Noto Sans CJK 子集
└── hoi4/      # 原版资料库数据（默认忽略，需自行导入）
tools/         # 地图、贴图、品牌、资料库导入脚本
docs/          # 预览图、开发记录
```

## 已知限制与后续方向

- 原版事件/国策/决议目前只做了文本资料库，尚未执行完整脚本效果
- 师编制、作战计划、外交和占领是“可玩简化版”，不是 1:1 原版模拟
- 没有海运运输船、真正的海战战斗和航母系统
- 原版资料库的完整导入还依赖用户提供的文件
- 后续可做：原版脚本触发/效果映射、更多国家国策树、事件图鉴联动、AI 强化

## 贡献

欢迎 Issue 和 PR。但请不要提交：

- 《钢铁雄心4》的官方文本、本地化文件、图标或其它美术素材
- 用 `import_hoi4.py` 生成的 `assets/hoi4/` 数据包
- 含正版文本数据的 APK / 压缩包

## 版权与免责声明

- 本项目是**非盈利同人学习项目**，与 Paradox Interactive 无任何关联，也未获其官方认可。
- “Hearts of Iron IV / 钢铁雄心4”名称及相关商标归 Paradox Interactive 所有。
- 仓库中的代码、程序生成的地图、UI 贴图、图标、音效和文案均为本项目原创或由开源素材生成。
- 字体使用 Noto Sans CJK（SIL Open Font License）；地图基础数据来自 Natural Earth（公有领域）。
- 通过导入脚本生成的官方文本数据**不在本仓库内**，仅供用户在本地个人学习使用；请勿再分发。

## 许可

代码采用 [MIT License](LICENSE)。

---

<div align="center">
<sub>从 1936 年开始，改写欧洲的历史。</sub>
</div>
