package dev.voxelith.launcher

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.BuiltinRendererManager
import dev.voxelith.launcher.runtime.DriverManager
import dev.voxelith.launcher.runtime.RendererPluginManager
import dev.voxelith.launcher.runtime.RuntimeManager
import dev.voxelith.launcher.setup.SetupManager
import dev.voxelith.launcher.ui.applyLauncherNotch
import dev.voxelith.launcher.versions.VersionsRepo
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import dev.voxelith.launcher.ui.VoxelithHome
import dev.voxelith.launcher.ui.VoxelithTheme

class MainActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var composeView: ComposeView


    private var runtimeSetupRunning by mutableStateOf(false)
    private var runtimeSetupFailed by mutableStateOf(false)
    private var runtimeSetupStatus by mutableStateOf(tr("Checking Java..."))


    private val notifPerm =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DriverManager.init(this)

        Prefs.init(this)
        applyLauncherNotch(this)
        dev.voxelith.launcher.ui.UiCfg.init(this)

        root = FrameLayout(this).apply {
            setBackgroundColor(
                android.graphics.Color.rgb(8, 10, 9)
            )
        }

        composeView = ComposeView(this).apply {
            id = View.generateViewId()
        }

        root.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)

        root.setOnApplyWindowInsetsListener { v, insets ->
            v.setPadding(0, 0, 0, 0)
            insets
        }
        root.requestApplyInsets()

        requestNotificationPermission()

        if (!SetupManager.allDone(this)) {
            startActivity(android.content.Intent(this, SetupActivity::class.java))
        }

        refreshCompose()

    }

    private fun requestNotificationPermission() {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPerm.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }


    private fun refreshCompose() {
        composeView.setContent {
            VoxelithTheme {
                dev.voxelith.launcher.runtime.VxGuardDialog()
                if (!SetupManager.allDone(this@MainActivity)) {
                    dev.voxelith.launcher.ui.screens.SetupBlank()
                } else {
                    VoxelithHome(
                    account = Prefs.account,
                    version = Prefs.version,



                    onSettings = {},


                    onLaunch = {
                        launchGame()
                    }
                )
                }
            }
        }
    }



    private fun startRuntimeSetup() {
        if (runtimeSetupRunning) return

        runtimeSetupRunning = true
        runtimeSetupFailed = false
        runtimeSetupStatus = tr("Checking Java...")
        refreshCompose()

        Thread {
            try {
                for (name in RuntimeManager.NAMES) {
                    if (RuntimeManager.isInstalled(this, name)) {
                        runOnUiThread {
                            runtimeSetupStatus = tr("{0} is already installed", name)
                        }
                        continue
                    }

                    RuntimeManager.installBundled(
                        this,
                        name
                    ) { message ->
                        runOnUiThread {
                            runtimeSetupStatus = message
                        }
                    }
                }

                Prefs.runtimesInitialized = true

                runOnUiThread {
                    runtimeSetupRunning = false
                    runtimeSetupFailed = false
                    runtimeSetupStatus = tr("Java Runtime is ready")
                    refreshCompose()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    runtimeSetupRunning = false
                    runtimeSetupFailed = true
                    runtimeSetupStatus =
                        tr("Error: {0}", e.message ?: e.javaClass.simpleName)
                    refreshCompose()
                }
            }
        }.start()
    }

    private fun launchGame() {
        when {
            Prefs.account.isEmpty() -> {
                toast(tr("Select an account"))
            }

            Prefs.version.isEmpty() -> {
                toast(tr("Select a version"))
            }

            !VersionsRepo.isInstalled(
                this,
                Prefs.version
            ) -> {
                toast(tr("Download a version first"))
            }

            !RuntimeManager.isInstalled(
                this,
                Prefs.javaVer
            ) -> {
                toast(tr("Install Java in settings"))
            }

            !(
            BuiltinRendererManager.isBuiltin(Prefs.renderer) ||
            RendererPluginManager.isPlugin(this, Prefs.renderer) ||
            DriverManager.isInstalled(this)
        ) -> {
            toast(tr("Install or import a renderer in settings"))
        }

            else -> {
                startActivity(
                    Intent(this, GameActivity::class.java)
                )
            }
        }
    }

    private fun toast(
        message: String
    ) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    override fun onResume() {
        super.onResume()

        runCatching { dev.voxelith.launcher.runtime.VxGuard.check(this) }

        if (::composeView.isInitialized) {
            refreshCompose()
        }
    }

    override fun onDestroy() {

        super.onDestroy()
    }
}
