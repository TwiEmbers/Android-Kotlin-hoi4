# UI 与贴图复用规则

这是项目的长期约定，后续所有界面开发都按此执行：

1. **官方资源优先**：所有 UI 布局、面板、按钮、图标、地图和贴图，优先复用正版《钢铁雄心4》的 `interface/`、`gfx/interface/`、`gfx/flags/` 和地图源文件。
2. **缺资源先请示**：如果需要的官方资源还没有搬运到手机，先向用户说明缺少的具体目录/文件并请用户搬运；不要先用自绘资源长期替代。
3. **允许适配编辑**：如果官方资源尺寸/格式不适合 Android，可以转换格式、裁切、九宫格、调整颜色/清晰度，或参照原版风格重新生成，但必须保持原版视觉语言。
4. **Android 性能约束**：体积、内存、点击热区、缩放分辨率按手机优化；地图显示使用官方原生 5632 宽贴图，省份查找图降到 4096 宽以节省内存，最大放大 5 倍以避免拉伸。
5. **公开仓库回退**：官方文件不能随公开仓库分发；本地和私有测试 APK 走官方资源路径，公开构建缺少官方贴图时回退到项目原创的等价 UI，并在代码里保留清晰回退。

## 当前已复用的原版资源

- 顶栏：`topbar/background.dds`、7 个资源/紧张度图标
- 主菜单：`menu_top_bg.dds`、`menu.dds`、`select_date_bg.dds`、`select_date_1936/1939.dds`
- 底栏：`main_screens_bottom.dds`
- 速度控制：`date_pause_button.dds`、`date_pause_button_bg.dds`、`topbar/speed_step.dds`
- 按钮：`frontend_panel_button_center.dds`（9-patch）
- 选国家面板：`country_selection_bg.dds`
- 底部州标题条：`province_header.dds`
- 地图部队计数牌：`onmap_unit_counter.dds`、`onmap_unit_counter_selected.dds`、`counters/divisions_small/onmap_unit_infantry_icon.dds`
- 外交面板：`diplo_action_imp_relations_bg.dds`
- 集团军 / 集团军群牌：`theatre_army_group.dds`、`theatre_army_group_selected.dds`、`theatre_selection_background.dds`
- 地图：官方 `map/provinces.bmp`、`heightmap.bmp` 等生成的高清政治地图

## 尚未搬运、后续需要的资源

- `gfx/interface/ideas/`、`goals/`、`technologies/`、`decisions/` 子目录（国策树/决议/理念/科技界面会用）
- `gfx/leaders/`（国家领导人头像）
- `gfx/event_pictures/`（事件插画）
- `integrated_dlc/`（如需要支持 DLC 内容）

做对应功能前会向用户具体列出需要搬运的文件。
