package dev.voxelith.launcher

import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.setup.SetupController
import dev.voxelith.launcher.setup.SetupPhase
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.platform.ComposeView
import dev.voxelith.launcher.ui.screens.SetupScreen

class SetupActivity : ComponentActivity() {

    private lateinit var controller: SetupController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(applicationContext)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = android.graphics.Color.parseColor("#0A0F1E")
        window.navigationBarColor = android.graphics.Color.parseColor("#0A0F1E")

        controller = SetupController(applicationContext, intent.getBooleanExtra("demo", false))

        setContentView(ComposeView(this).apply {
            setContent {
                SetupScreen(controller) {
                    finish()
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                }
            }
        })

        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (controller.phase != SetupPhase.RUNNING) finish()
            }
        })
    }
}
