
package com.honggezinezi.hoi4

import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import android.view.WindowInsets

class MainActivity : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
        }
        initialize(Hoi4Game(), config)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            window.decorView.setOnApplyWindowInsetsListener { view, insets ->
                val cutout = insets.displayCutout
                SafeArea.left = cutout?.safeInsetLeft ?: 0
                SafeArea.right = cutout?.safeInsetRight ?: 0
                SafeArea.top = cutout?.safeInsetTop ?: 0
                SafeArea.bottom = cutout?.safeInsetBottom ?: 0
                view.onApplyWindowInsets(insets)
            }
            window.decorView.requestApplyInsets()
        }
    }
}
