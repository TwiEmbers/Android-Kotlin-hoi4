package com.honggezinezi.hoi4

/**
 * 屏幕安全区（单位：像素，来自刘海/挖孔区域）。
 * 由 MainActivity 在 WindowInsets 回调中更新，游戏界面布局时读取。
 */
object SafeArea {
    @Volatile var left = 0
    @Volatile var right = 0
    @Volatile var top = 0
    @Volatile var bottom = 0
}
