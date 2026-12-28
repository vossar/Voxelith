package dev.voxelith.launcher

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
import dev.voxelith.launcher.ui.screens.RuntimeSetupScreen
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import dev.voxelith.launcher.ui.VoxelithHome
import dev.voxelith.launcher.ui.VoxelithTheme

class MainActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var composeView: ComposeView

    private var fragmentContainerId: Int = View.NO_ID
    private var fragmentOpen = false

    private var runtimeSetupRunning by mutableStateOf(false)
    private var runtimeSetupFailed by mutableStateOf(false)
    private var runtimeSetupStatus by mutableStateOf("Проверка Java...")

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(
            context: Context,
            intent: Intent
        ) {
            refreshCompose()
        }
    }

    private val notifPerm =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DriverManager.init(this)

        Prefs.init(this)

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

        requestNotificationPermission()
        registerStatusReceiver()

        if (!Prefs.runtimesInitialized ||
            !RuntimeManager.allInstalled(this)
        ) {
            startRuntimeSetup()
        }

        refreshCompose()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {
                    if (fragmentOpen) {
                        closeFragment()
                    } else {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        )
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

    private fun registerStatusReceiver() {
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(
                receiver,
                IntentFilter(
                    LaunchService.ACTION_STATUS
                ),
                Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(
                receiver,
                IntentFilter(
                    LaunchService.ACTION_STATUS
                )
            )
        }
    }

    private fun refreshCompose() {
        composeView.setContent {
            VoxelithTheme {
                if (runtimeSetupRunning || !Prefs.runtimesInitialized) {
                    RuntimeSetupScreen(
                        status = runtimeSetupStatus,
                        failed = runtimeSetupFailed,
                        onRetry = {
                            startRuntimeSetup()
                        }
                    )
                } else {
                    VoxelithHome(
                    account = Prefs.account,
                    version = Prefs.version,

                    onVersions = {
                        openFragment(
                            VersionsFragment()
                        )
                    },

                    onAccounts = {
                        openFragment(
                            AccountsFragment()
                        )
                    },

                    onSettings = {
                        openFragment(
                            SettingsFragment()
                        )
                    },

                    onAbout = {
                        openFragment(
                            AboutFragment()
                        )
                    },

                    onLaunch = {
                        launchGame()
                    }
                )
                }
            }
        }
    }

    private fun openFragment(fragment: Fragment) {
        if (fragmentContainerId == View.NO_ID) {
            fragmentContainerId = View.generateViewId()

            val container = FrameLayout(this).apply {
                id = fragmentContainerId
                setBackgroundColor(android.graphics.Color.rgb(8, 10, 9))
            }

            root.addView(
                container,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        composeView.visibility = View.GONE

        supportFragmentManager.beginTransaction()
            .replace(fragmentContainerId, fragment)
            .commit()

        fragmentOpen = true
    }

    private fun closeFragment() {
        if (!fragmentOpen) return

        supportFragmentManager.popBackStackImmediate()

        if (fragmentContainerId != View.NO_ID) {
            root.removeView(findViewById(fragmentContainerId))
            fragmentContainerId = View.NO_ID
        }

        fragmentOpen = false
        composeView.visibility = View.VISIBLE
        refreshCompose()
    }

    private fun startRuntimeSetup() {
        if (runtimeSetupRunning) return

        runtimeSetupRunning = true
        runtimeSetupFailed = false
        runtimeSetupStatus = "Проверка Java..."
        refreshCompose()

        Thread {
            try {
                for (name in RuntimeManager.NAMES) {
                    if (RuntimeManager.isInstalled(this, name)) {
                        runOnUiThread {
                            runtimeSetupStatus = "$name уже установлен"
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
                    runtimeSetupStatus = "Java Runtime готов"
                    refreshCompose()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    runtimeSetupRunning = false
                    runtimeSetupFailed = true
                    runtimeSetupStatus =
                        "Ошибка: ${e.message ?: e.javaClass.simpleName}"
                    refreshCompose()
                }
            }
        }.start()
    }

    private fun launchGame() {
        when {
            Prefs.account.isEmpty() -> {
                toast("Выберите аккаунт")
            }

            Prefs.version.isEmpty() -> {
                toast("Выберите версию")
            }

            !VersionsRepo.isInstalled(
                this,
                Prefs.version
            ) -> {
                toast("Сначала скачайте версию")
            }

            !RuntimeManager.isInstalled(
                this,
                Prefs.javaVer
            ) -> {
                toast("Установите Java в настройках")
            }

            !(
            BuiltinRendererManager.isBuiltin(Prefs.renderer) ||
            RendererPluginManager.isPlugin(this, Prefs.renderer) ||
            DriverManager.isInstalled(this)
        ) -> {
            toast("Установите или импортируйте рендерер в настройках")
        }

            else -> {
                val intent = Intent(
                    this,
                    LaunchService::class.java
                )

                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(intent)
                } else {
                    @Suppress("DEPRECATION")
                    startService(intent)
                }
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

        if (::composeView.isInitialized) {
            refreshCompose()
        }
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(receiver)
        } catch (_: Exception) {
        }

        super.onDestroy()
    }
}
