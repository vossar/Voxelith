package dev.voxelith.launcher.ui

import android.app.Activity
import android.os.Build
import android.view.WindowManager

fun applyLauncherNotch(a: Activity) {
    if (Build.VERSION.SDK_INT < 28) return
    val lp = a.window.attributes
    lp.layoutInDisplayCutoutMode =
        if (Build.VERSION.SDK_INT >= 30)
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        else
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    a.window.attributes = lp
    a.window.setBackgroundDrawable(
        android.graphics.drawable.ColorDrawable(android.graphics.Color.rgb(8, 10, 9))
    )
    @Suppress("DEPRECATION")
    a.window.decorView.systemUiVisibility =
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
        android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
        android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
        android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    a.window.decorView.requestApplyInsets()
}
