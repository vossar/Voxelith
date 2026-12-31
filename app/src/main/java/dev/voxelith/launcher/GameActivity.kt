package dev.voxelith.launcher

import dev.voxelith.launcher.core.tr
import dev.voxelith.launcher.launch.buildJvmCommand
import dev.voxelith.launcher.launch.ClasspathBuilder
import dev.voxelith.launcher.core.ExitInfoDump
import dev.voxelith.launcher.core.LogPaths
import dev.voxelith.launcher.core.Net
import dev.voxelith.launcher.core.Prefs
import dev.voxelith.launcher.runtime.BuiltinRendererManager
import dev.voxelith.launcher.runtime.LwjglPort
import dev.voxelith.launcher.runtime.RendererPluginManager
import dev.voxelith.launcher.runtime.RuntimeManager
import dev.voxelith.launcher.versions.VersionsRepo
import dev.voxelith.launcher.account.Accounts
import android.app.Activity
import android.os.Bundle
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.FrameLayout
import android.widget.TextView
import android.graphics.Color
import android.system.Os
import com.google.gson.JsonParser
import com.oracle.dalvik.VMLauncher
import com.movtery.zalithlauncher.bridge.ZLBridge
import java.io.File
import java.util.UUID

class GameActivity : Activity(), android.view.TextureView.SurfaceTextureListener, SurfaceHolder.Callback {

    private lateinit var surfaceView: android.view.View
    private var launched = false
    private var launching = false

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Prefs.init(this)
        dev.voxelith.launcher.core.LogStore.rotate(this)
        ExitInfoDump.dump(this)
        if (Prefs.closeLauncher) {
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching {
                    val am = getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                    am.runningAppProcesses?.firstOrNull { it.processName == packageName }
                        ?.let { android.os.Process.killProcess(it.pid) }
                }
            }, 2500)
        }

        window.setFlags(
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
        )
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Prefs.sustained && android.os.Build.VERSION.SDK_INT >= 24) {
            runCatching { window.setSustainedPerformanceMode(true) }
        }

        if (Prefs.ignoreNotch) {
            if (android.os.Build.VERSION.SDK_INT >= 28) {
                val lp = window.attributes
                lp.layoutInDisplayCutoutMode =
                    if (android.os.Build.VERSION.SDK_INT >= 30)
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                window.attributes = lp
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility =
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }

        val root = FrameLayout(this)

        if (Prefs.gameTexture) {
            val vxTv = android.view.TextureView(this).apply { isOpaque = true }
            vxTv.surfaceTextureListener = this
            surfaceView = vxTv
        } else {
            val vxSv = android.view.SurfaceView(this)
            vxSv.holder.addCallback(this)
            surfaceView = vxSv
        }
        surfaceView.setOnTouchListener { v, e ->
            runCatching {
                val gw = if (org.lwjgl.glfw.CallbackBridge.windowWidth > 0)
                    org.lwjgl.glfw.CallbackBridge.windowWidth.toFloat() else v.width.toFloat()
                val gh = if (org.lwjgl.glfw.CallbackBridge.windowHeight > 0)
                    org.lwjgl.glfw.CallbackBridge.windowHeight.toFloat() else v.height.toFloat()
                val x = e.x * gw / v.width
                val y = e.y * gh / v.height
                org.lwjgl.glfw.CallbackBridge.mouseX = x
                org.lwjgl.glfw.CallbackBridge.mouseY = y
                org.lwjgl.glfw.CallbackBridge.nativeSendCursorPos(x, y)
                when (e.actionMasked) {
                    android.view.MotionEvent.ACTION_DOWN ->
                        org.lwjgl.glfw.CallbackBridge.nativeSendMouseButton(0, 1, 0)
                    android.view.MotionEvent.ACTION_UP,
                    android.view.MotionEvent.ACTION_CANCEL ->
                        org.lwjgl.glfw.CallbackBridge.nativeSendMouseButton(0, 0, 0)
                }
            }
            true
        }

        root.addView(
            surfaceView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val ch = dev.voxelith.launcher.controls.ControlsHost(this) {
                status.visibility != android.view.View.VISIBLE ||
                    org.lwjgl.glfw.CallbackBridge.graphicsReady
            }
            root.addView(ch, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            ch.onScale = { p -> requestResScale(p) }
        Prefs.controlLayout = false  // слой в стиле ZL2 отключён: один слой управления

        status = TextView(this).apply {
            text = "Voxelith\n" + tr("Preparing Minecraft...")
            setTextColor(Color.WHITE)
            textSize = 16f
            setPadding(24, 24, 24, 24)
        }

        root.addView(
            status,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        status.postDelayed({ status.visibility = android.view.View.GONE }, 20000)

        // плашка FPS теперь в слое управления
        if (Prefs.logAuto) root.addView(
            LogWindow(this),
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )
        setContentView(root)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == dev.voxelith.launcher.terracotta.TerracottaCore.REQ_VPN) {
            dev.voxelith.launcher.terracotta.TerracottaCore.onVpnResult(this, resultCode == RESULT_OK)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) runCatching { dev.voxelith.launcher.terracotta.TerracottaCore.shutdown(this) }
        if (isFinishing) {
            log("GAME_PROCESS_KILL")
            android.os.Process.killProcess(android.os.Process.myPid())
        }
    }

    private fun friendlyRes(side: Int, scale: Float): Int {
        var d = (side * scale).toInt()
        if (d % 2 != 0) d--
        return d
    }

    /** Размер рендера по правилу: проценты или своё (20-300% стороны экрана, чётные). */
    private fun computeRenderSize(sw: Int, sh: Int): IntArray {
        if (Prefs.resRule == 1) {
            fun side(v: Int, s: Int): Int {
                val minV = friendlyRes(maxOf(2, Math.round(s * 0.2f)), 1f).coerceAtLeast(2)
                val maxV = Math.round(s * 3f).coerceAtLeast(minV)
                return friendlyRes((if (v > 0) v else s).coerceIn(minV, maxV), 1f)
            }
            return intArrayOf(side(Prefs.customW, sw), side(Prefs.customH, sh))
        }
        val sc = Prefs.resScale.coerceIn(25, 300) / 100f
        return intArrayOf(friendlyRes(sw, sc), friendlyRes(sh, sc))
    }

    /** Применяет размер буфера и показ; возвращает размер окна игры. */
    private fun prepareRender(sw: Int, sh: Int, live: Boolean): IntArray {
        val custom = Prefs.resRule == 1
        val identity = !custom && Prefs.resScale == 100
        val r = if (identity) intArrayOf(sw, sh) else computeRenderSize(sw, sh)
        val rw = r[0]
        val rh = r[1]
        var dw = sw
        var dh = sh
        var ox = 0
        var oy = 0
        if (custom && rw > 0 && rh > 0) {
            val sc = minOf(sw / rw.toFloat(), sh / rh.toFloat())
            dw = (rw * sc).toInt()
            dh = (rh * sc).toInt()
            ox = (sw - dw) / 2
            oy = (sh - dh) / 2
        }
        if (!(identity && !live)) {
            val apply = Runnable {
                runCatching {
                    val lp = if (custom)
                        FrameLayout.LayoutParams(dw, dh).apply { gravity = android.view.Gravity.CENTER }
                    else
                        FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT
                        )
                    surfaceView.layoutParams = lp
                    val vxTv = surfaceView as? android.view.TextureView
                    val vxSv = surfaceView as? android.view.SurfaceView
                    if (identity) {
                        bufW = 0; bufH = 0
                        if (vxTv != null) {
                            if (vxTv.width > 0 && vxTv.height > 0) vxTv.surfaceTexture?.setDefaultBufferSize(vxTv.width, vxTv.height)
                        } else vxSv?.holder?.setSizeFromLayout()
                    } else {
                        bufW = rw; bufH = rh
                        if (vxTv != null) vxTv.surfaceTexture?.setDefaultBufferSize(rw, rh)
                        else vxSv?.holder?.setFixedSize(rw, rh)
                    }
                }
            }
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                apply.run()
            } else {
                val latch = java.util.concurrent.CountDownLatch(1)
                runOnUiThread { apply.run(); latch.countDown() }
                latch.await(2, java.util.concurrent.TimeUnit.SECONDS)
            }
        }
        if (identity) {
            org.lwjgl.glfw.CallbackBridge.displayW = 0
            org.lwjgl.glfw.CallbackBridge.displayH = 0
            org.lwjgl.glfw.CallbackBridge.displayOffsetX = 0
            org.lwjgl.glfw.CallbackBridge.displayOffsetY = 0
        } else {
            org.lwjgl.glfw.CallbackBridge.windowWidth = rw
            org.lwjgl.glfw.CallbackBridge.windowHeight = rh
            org.lwjgl.glfw.CallbackBridge.displayW = dw
            org.lwjgl.glfw.CallbackBridge.displayH = dh
            org.lwjgl.glfw.CallbackBridge.displayOffsetX = ox
            org.lwjgl.glfw.CallbackBridge.displayOffsetY = oy
        }
        log("RES_PREP rule=${Prefs.resRule} screen=${sw}x${sh} render=${rw}x${rh} display=${dw}x${dh}+${ox}+${oy} live=$live")
        return intArrayOf(rw, rh)
    }

    private val resHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var resPending = 100
    private val resRunnable = Runnable { applyResScale(resPending) }

    private fun requestResScale(percent: Int) {
        resPending = percent
        resHandler.removeCallbacks(resRunnable)
        resHandler.postDelayed(resRunnable, 50)
    }

    private var scalePanel: android.view.View? = null

    private fun applyResScale(percent: Int) {
        Prefs.resScale = percent
        refreshRender()
    }

    private fun refreshRender() {
        val parent = surfaceView.parent as? android.view.View ?: return
        val sw = parent.width
        val sh = parent.height
        if (sw <= 0 || sh <= 0) return
        val r = prepareRender(sw, sh, true)
        org.lwjgl.glfw.CallbackBridge.windowWidth = r[0]
        org.lwjgl.glfw.CallbackBridge.windowHeight = r[1]
        runCatching { org.lwjgl.glfw.CallbackBridge.nativeSendScreenSize(r[0], r[1]) }
    }

    private fun toggleScalePanel(root: FrameLayout) {
        scalePanel?.let { root.removeView(it); scalePanel = null; return }
        val panel = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(36, 22, 36, 22)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xF2101114.toInt())
                setStroke(2, 0xFF2A2C31.toInt())
                cornerRadius = 12f
            }
        }
        val label = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 13f
            typeface = android.graphics.Typeface.MONOSPACE
            text = tr("Render scale: {0}%", Prefs.resScale)
        }
        val bar = android.widget.SeekBar(this).apply {
            max = 275
            progress = Prefs.resScale.coerceIn(25, 300) - 25
            progressTintList = android.content.res.ColorStateList.valueOf(0xFF3DDC84.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(0xFFE6E6E6.toInt())
        }
        if (Prefs.resRule == 1) {
            bar.visibility = android.view.View.GONE
            label.text = tr("Custom resolution: {0}x{1} (change in settings)", Prefs.customW, Prefs.customH)
        }
        bar.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: android.widget.SeekBar?, p: Int, fromUser: Boolean) {
                label.text = tr("Render scale: {0}%", p + 25)
            }
            override fun onStartTrackingTouch(sb: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(sb: android.widget.SeekBar?) { requestResScale(bar.progress + 25) }
        })
        val close = TextView(this).apply {
            text = tr("[ Done ]"); setTextColor(0xFF3DDC84.toInt()); textSize = 14f; typeface = android.graphics.Typeface.MONOSPACE
            gravity = android.view.Gravity.END; setPadding(0, 18, 0, 0)
            setOnClickListener { root.removeView(panel); scalePanel = null }
        }
        panel.addView(label)
        panel.addView(bar, android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT))
        panel.addView(close)
        root.addView(
            panel,
            FrameLayout.LayoutParams(maxOf((root.width * 0.55f).toInt(), 520), FrameLayout.LayoutParams.WRAP_CONTENT).apply {
                gravity = android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL
                bottomMargin = 28
            }
        )
        scalePanel = panel
    }

    private fun setupHud(root: FrameLayout) {
        val hud = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setPadding(18, 8, 18, 8)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0x99000000.toInt())
                cornerRadius = 24f
            }
        }
        root.addView(
            hud,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.START }
        )

        var fps = "—"
        var compact = false
        hud.text = "FPS —"

        hud.post {
            val maxX = (root.width - hud.width).coerceAtLeast(0).toFloat()
            val maxY = (root.height - hud.height).coerceAtLeast(0).toFloat()
            val sx = Prefs.hudX
            val sy = Prefs.hudY
            hud.x = if (sx >= 0f) sx.coerceIn(0f, maxX) else (maxX - 8f).coerceAtLeast(0f)
            hud.y = if (sy >= 0f) sy.coerceIn(0f, maxY) else 8f
        }

        var offX = 0f
        var offY = 0f
        var downX = 0f
        var downY = 0f
        var moved = false
        val slop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        val uiHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var longFired = false
        val longPress = Runnable { longFired = true; toggleScalePanel(root) }
        hud.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    offX = v.x - e.rawX; offY = v.y - e.rawY
                    downX = e.rawX; downY = e.rawY; moved = false; longFired = false
                    uiHandler.postDelayed(longPress, android.view.ViewConfiguration.getLongPressTimeout().toLong())
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    if (!moved && (kotlin.math.abs(e.rawX - downX) > slop || kotlin.math.abs(e.rawY - downY) > slop)) {
                        moved = true
                        uiHandler.removeCallbacks(longPress)
                    }
                    if (moved) {
                        v.x = (e.rawX + offX).coerceIn(0f, (root.width - v.width).coerceAtLeast(0).toFloat())
                        v.y = (e.rawY + offY).coerceIn(0f, (root.height - v.height).coerceAtLeast(0).toFloat())
                    }
                }
                android.view.MotionEvent.ACTION_UP -> {
                    uiHandler.removeCallbacks(longPress)
                    if (moved) { Prefs.hudX = v.x; Prefs.hudY = v.y } else if (!longFired) compact = !compact
                }
                android.view.MotionEvent.ACTION_CANCEL -> uiHandler.removeCallbacks(longPress)
            }
            true
        }

        val am = getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val tick = object : Runnable {
            override fun run() {
                if (!hud.isAttachedToWindow) return
                val f = runCatching { org.lwjgl.glfw.CallbackBridge.getCurrentFps() }.getOrDefault(-1)
                fps = if (f >= 0) f.toString() else "—"
                val mi = android.app.ActivityManager.MemoryInfo()
                am.getMemoryInfo(mi)
                val total = mi.totalMem / 1048576L
                val used = total - mi.availMem / 1048576L
                val pss = android.os.Debug.getPss() / 1024
                hud.text = if (compact) "FPS $fps" else tr("FPS {0}\nRAM {1}/{2} MB\nGame {3} MB", fps, used, total, pss)
                hud.postDelayed(this, 1000)
            }
        }
        hud.post(tick)
    }

    private var gameSurface: android.view.Surface? = null
    private var bufW = 0
    private var bufH = 0

    override fun onSurfaceTextureAvailable(st: android.graphics.SurfaceTexture, width: Int, height: Int) {
        val sf = android.view.Surface(st)
        gameSurface = sf
        surfaceReady(sf)
    }

    override fun onSurfaceTextureSizeChanged(st: android.graphics.SurfaceTexture, width: Int, height: Int) {
        if (bufW > 0 && bufH > 0) st.setDefaultBufferSize(bufW, bufH)
        surfaceChangedTv(width, height)
    }

    override fun onSurfaceTextureDestroyed(st: android.graphics.SurfaceTexture): Boolean {
        surfaceGone()
        return true
    }

    override fun onSurfaceTextureUpdated(st: android.graphics.SurfaceTexture) {}

    override fun surfaceCreated(holder: SurfaceHolder) { surfaceReady(holder.surface) }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        surfaceChangedTv(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) { surfaceGone() }

    private fun surfaceReady(surface: android.view.Surface) {
        if (Prefs.refreshVote && android.os.Build.VERSION.SDK_INT >= 31) runCatching {
            @Suppress("DEPRECATION")
            val hz = windowManager.defaultDisplay.supportedModes.maxOf { it.refreshRate }
            surface.setFrameRate(
                hz,
                android.view.Surface.FRAME_RATE_COMPATIBILITY_DEFAULT,
                android.view.Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS
            )
        }
        if (launched || launching) {
            runCatching {
                ZLBridge.setupBridgeWindow(surface)
                log("SURFACE_RECREATED bridge window re-attached")
            }.onFailure {
                log("SURFACE_REATTACH_FAILED=${it.stackTraceToString()}")
            }
            return
        }

        launching = true

        Thread {
            launchMinecraft(surface)
        }.start()
    }

    private fun surfaceChangedTv(width: Int, height: Int) {
        if (launched) {
            log("SURFACE_CHANGED ${width}x${height}")
        }
    }

    private fun surfaceGone() {
        runCatching {
            if (isFinishing) {
                log("SURFACE_DESTROYED skipped release (activity finishing)")
                return
            }
            ZLBridge.releaseBridgeWindow()
            log("SURFACE_DESTROYED bridge released")
        }.onFailure {
            log("SURFACE_RELEASE_FAILED=${it.stackTraceToString()}")
        }
    }

    private fun uiStatus(text: String) {
        runOnUiThread {
            status.text = text
        }
    }

    private fun log(text: String) {
        if ("FAIL" in text || "EXCEPTION" in text || text.startsWith("JVM_EXIT")) dev.voxelith.launcher.core.LaunchLog.add("▷ $text")
        @Suppress("NAME_SHADOWING") val text = dev.voxelith.launcher.core.LaunchLog.mask(text)
        android.util.Log.e("Voxelith", text)

        runCatching {
            val f = File(filesDir, "logs/latest.log")
            f.parentFile?.mkdirs()
            f.appendText(text + "\n")
        }
        runCatching {
            LogPaths.file("voxelith.log").appendText(text + "\n")
        }
    }

    private fun launchMinecraft(surface: Surface) {
        try {
            val id = Prefs.version
            val accName = Prefs.account

            if (id.isEmpty()) {
                throw IllegalStateException(tr("No version selected"))
            }

            if (accName.isEmpty()) {
                throw IllegalStateException(tr("No account selected"))
            }

            val gameRoot = VersionsRepo.gameRoot(this)
            val vdir = File(gameRoot, "versions/$id")
            val effGameDir = VersionsRepo.gameDir(this, id).also { it.mkdirs() }
            dev.voxelith.launcher.core.LaunchLog.begin(this, id)
            dev.voxelith.launcher.controls.HotbarCfg.optionsFile = java.io.File(effGameDir, "options.txt")
            runCatching {
                if (dev.voxelith.launcher.modpack.BuildInfo.hint(id).contains("forge", ignoreCase = true)) {
                    val cfg = File(effGameDir, "config").also { it.mkdirs() }
                    val sp = File(cfg, "splash.properties")
                    val txt = if (sp.isFile) sp.readText() else ""
                    if (!Regex("(?m)^enabled=false\\s*$").containsMatchIn(txt)) {
                        val fixed = if (Regex("(?m)^enabled=").containsMatchIn(txt))
                            txt.replace(Regex("(?m)^enabled=.*$"), "enabled=false")
                        else txt + (if (txt.isEmpty() || txt.endsWith("\n")) "" else "\n") + "enabled=false\n"
                        sp.writeText(fixed)
                        log("FORGE_SPLASH_DISABLED " + sp.absolutePath)
                    }
                }
            }
            log("GAME_DIR=${effGameDir.absolutePath} isolation=${Prefs.versionIsolation}")
            val vjsonFile = File(vdir, "$id.json")

            if (!vjsonFile.isFile) {
                throw IllegalStateException(tr("{0}.json not found", id))
            }

            val vjson = JsonParser.parseString(
                vjsonFile.readText()
            ).asJsonObject

            val lwjglVersion = LwjglPort.detectVersion(vjson)

            runCatching {
                VersionsRepo.ensureAssets(this, id, vjson) { _, d, t -> uiStatus(tr("Assets: {0} / {1}", d, t)) }
            }.onSuccess { log("ASSETS_OK") }.onFailure { log("ASSETS_FAIL: " + it.stackTraceToString()) }
            uiStatus(tr("Preparing LWJGL {0}...", lwjglVersion))

            runCatching {
                LwjglPort.ensure(this, lwjglVersion)
            }.onFailure {
                log("LWJGL $lwjglVersion: ${it.stackTraceToString()}")
                uiStatus(
                    tr("LWJGL ERROR:") + "\n" +
                    "${it.javaClass.simpleName}\n" +
                    "${it.message}"
                )
                Thread.sleep(3000)
                throw it
            }

            uiStatus(tr("Java selection..."))

            val versionSettings =
                  dev.voxelith.launcher.instances.VersionSettings.resolve(
                      this,
                      id
                  )

              dev.voxelith.launcher.instances.VersionConfigStore.ensureExists(
                  this,
                  id
              )

              log(
                  "VERSION_SETTINGS " +
                  "java=${versionSettings.javaRuntime} " +
                  "ram=${versionSettings.ramMb} " +
                  "renderer=${versionSettings.renderer} " +
                  "isolation=${versionSettings.isolation}"
              )

              val rtName = versionSettings.javaRuntime
            val runtimeDir = RuntimeManager.dir(this, rtName)
            val javaBin = RuntimeManager.findJava(runtimeDir)
                ?: throw IllegalStateException(
                    tr("Java {0} is not installed", rtName)
                )

            val rtRoot = javaBin.parentFile!!.parentFile!!
            runCatching {
                val fake = File(applicationInfo.nativeLibraryDir, "libawt_xawt.so")
                for (dir in listOf(File(rtRoot, "lib/aarch64"), File(rtRoot, "jre/lib/aarch64"))) {
                    val tgt = File(dir, "libawt_xawt.so")
                    if (fake.exists() && tgt.exists() && tgt.length() != fake.length()) {
                        fake.copyTo(tgt, overwrite = true)
                    }
                }
            }
            runCatching {
                val want = File(rtRoot, "lib/aarch64/jli/libjli.so")
                if (!want.exists()) {
                    val real = rtRoot.walkTopDown().firstOrNull {
                        it.name == "libjli.so" &&
                            !java.nio.file.Files.isSymbolicLink(it.toPath())
                    }
                    if (real != null) {
                        want.parentFile!!.mkdirs()
                        Os.symlink(real.absolutePath, want.absolutePath)
                    }
                }
            }

            uiStatus(tr("JRE found"))

            uiStatus(
                "JRE:\\n" +
                javaBin.absolutePath
            )

            val builtinRenderer =
                BuiltinRendererManager.find(versionSettings.renderer)

            val pluginRenderer =
                RendererPluginManager.find(this, versionSettings.renderer)

            val drvDir: File
            val rendererGlLib: String
            val rendererEglLib: String?
            val rendererId: String
            val rendererEnv: Map<String, String>

            if (builtinRenderer != null) {
                drvDir = if (builtinRenderer.id == "opengles3_desktopgl_zink_kopper") {
                    // KOPPER_NATIVE: зависимости Mesa (libglapi, libcutils) линкер находит только в nativeLibraryDir
                    File(applicationInfo.nativeLibraryDir)
                } else {
                    BuiltinRendererManager.ensureInstalled(this, builtinRenderer)
                }

                rendererGlLib = builtinRenderer.library
                rendererEglLib = builtinRenderer.eglLibrary
                rendererId = builtinRenderer.id
                rendererEnv = builtinRenderer.env
            } else if (pluginRenderer != null) {
                drvDir = RendererPluginManager.libraryDir(
                    this,
                    pluginRenderer
                )

                rendererGlLib = pluginRenderer.glLibrary
                rendererEglLib =
                    pluginRenderer.eglLibrary.takeIf { it.isNotBlank() }

                rendererId = pluginRenderer.renderer

                rendererEnv =
                    if (pluginRenderer.pojavEnv.isNotEmpty()) {
                        pluginRenderer.pojavEnv
                    } else {
                        pluginRenderer.boatEnv
                    }
            } else {
                throw IllegalStateException(
                    tr("Renderer {0} not found", versionSettings.renderer)
                )
            }

            val natives = File(vdir, "natives")
            natives.mkdirs()

            val libsRoot = VersionsRepo.librariesRoot(this)
            val cp = ClasspathBuilder.build(this, vdir, id, vjson, lwjglVersion) { log(it) }

            run {
                val acc0 = Accounts.find(this, accName)
                if (acc0 != null && acc0.type == dev.voxelith.launcher.account.AccountType.MICROSOFT) {
                    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                        log("MS_TOKEN_REFRESH skipped: main thread")
                    } else {
                        try {
                            val fresh = dev.voxelith.launcher.account.microsoft.MicrosoftAuth.ensureFresh(acc0)
                            if (fresh !== acc0) { Accounts.put(this, fresh); log("MS_TOKEN_REFRESH ok: " + fresh.name) }
                            else log("MS_TOKEN_REFRESH not needed: " + acc0.name)
                        } catch (e: Throwable) {
                            log("MS_TOKEN_REFRESH failed: " + e.message)
                        }
                    }
                }
            }
            val session = Accounts.session(this, accName)
            val uuid = session.uuid
            dev.voxelith.launcher.core.LaunchLog.header(this, id, "${versionSettings.renderer}", effGameDir.absolutePath, effGameDir.absolutePath != gameRoot.absolutePath, "${versionSettings.jvmArgs}", rtName, accName + if (session.userType == "msa") " (Microsoft)" else " (Local)", "$lwjglVersion")

            val rawWidth = if (surfaceView.width > 0) surfaceView.width else 854

            val rawHeight = if (surfaceView.height > 0) surfaceView.height else 480

            val renderXY = prepareRender(rawWidth, rawHeight, false)
            val width = renderXY[0]
            val height = renderXY[1]

            val vars = mapOf(
                "auth_player_name" to session.name,
                "version_name" to id,
                "game_directory" to effGameDir.absolutePath,
                "assets_root" to
                    VersionsRepo.assetsRoot(this).absolutePath,
                "assets_index_name" to
                    vjson.getAsJsonObject("assetIndex")
                        .get("id").asString,
                "auth_uuid" to uuid,
                "auth_session" to "0",
                "game_assets" to VersionsRepo.assetsRoot(this).absolutePath,
                "auth_access_token" to session.accessToken,
                "user_type" to session.userType,
                "version_type" to
                    if (vjson.has("type"))
                        vjson.get("type").asString
                    else
                        "release",
                "resolution_width" to width.toString(),
                "resolution_height" to height.toString(),
                "natives_directory" to natives.absolutePath,
                "launcher_name" to "Voxelith",
                "launcher_version" to "1.0",
                "classpath_separator" to ":",
                "library_directory" to libsRoot.absolutePath
            )

            /*
             * ZL2-equivalent native library path.
             *
             * Order matters:
             * renderer/native libs
             * Java JLI
             * JVM
             * Android system libs
             * LWJGL natives
             * per-game natives
             */
            val javaLibDir =
                detectJavaLibDir(rtRoot)

            val jvmLibDir =
                if (File(
                        "$rtRoot$javaLibDir/server/libjvm.so"
                    ).isFile
                ) {
                    "/server"
                } else {
                    "/client"
                }

            val libraryPath = buildList {
                add(drvDir.absolutePath)

                add("$rtRoot$javaLibDir/jli")

                if (
                    rtName.contains("8", ignoreCase = true) ||
                    File(rtRoot, "jre").isDirectory
                ) {
                    add(
                        "$rtRoot/jre$javaLibDir$jvmLibDir"
                    )
                    add(
                        "$rtRoot/jre$javaLibDir"
                    )
                } else {
                    add(
                        "$rtRoot$javaLibDir$jvmLibDir"
                    )
                }


                add(LwjglPort.nativesDir(this@GameActivity, lwjglVersion).absolutePath)
                add("/system/lib64")
    add("/vendor/lib64")
    add("/vendor/lib64/hw")
    add("/system_ext/lib64")
    add(natives.absolutePath)
                add(
                    File(
                        cacheDir,
                        "builtin-renderers/$rendererId"
                    ).absolutePath
                )
            }.flatMap { listOf(it, it.replace("/data/user/0/", "/data/data/")) }.distinct().joinToString(":")

            uiStatus("NATIVE 1: environment...")

            // ZL2-compatible environment
            val env = linkedMapOf<String, String>()

            env["POJAV_NATIVEDIR"] = applicationInfo.nativeLibraryDir
            env["JAVA_HOME"] = rtRoot.absolutePath
            env["HOME"] = effGameDir.absolutePath
            env["TMPDIR"] = cacheDir.absolutePath
            val jvmDir = rtRoot.walkTopDown().firstOrNull { it.name == "libjvm.so" }?.parentFile?.absolutePath
            val firstDirs = listOfNotNull(jvmDir?.replace("/data/user/0/", "/data/data/"), jvmDir)
            env["LD_LIBRARY_PATH"] = (firstDirs + libraryPath.split(":")).distinct().joinToString(":")

            // ZL2 uses runtime/bin + the existing Android PATH
            env["PATH"] = listOfNotNull(
                File(rtRoot, "bin").absolutePath,
                Os.getenv("PATH")
            ).joinToString(":")

            env["AWTSTUB_WIDTH"] = width.toString()
            env["AWTSTUB_HEIGHT"] = height.toString()
            env["MOD_ANDROID_RUNTIME"] = ""
            if (LogPaths.debug) env["_JAVA_LAUNCHER_DEBUG"] = "1"

            // Pojav/Zalith native launcher needs the current Android VM and
            // Application object in its environment before launchJVM().
            uiStatus("NATIVE 1A: getJavaVMPointer...")
            log("BRIDGE_PROBE_BEFORE_GET_VM")
            val javaVm = ZLBridge.getJavaVMPointer()
            log("BRIDGE_PROBE_AFTER_GET_VM=$javaVm")
            uiStatus("NATIVE 1B: VM=$javaVm")

            if (javaVm == 0L) {
                throw IllegalStateException("getJavaVMPointer() returned 0")
            }

            uiStatus("NATIVE 1C: jObjectToString...")
            log("BRIDGE_PROBE_BEFORE_OBJECT")
            val applicationObject = ZLBridge.jObjectToString(applicationContext)
            log("BRIDGE_PROBE_AFTER_OBJECT=$applicationObject")
            uiStatus("NATIVE 1D: object OK")

            env["DALVIK_JAVAVM"] = javaVm.toString()
            env["DALVIK_APPLICATION"] = applicationObject
            log("DALVIK_JAVAVM=$javaVm")
            log("DALVIK_APPLICATION=$applicationObject")
            env["ALSOFT_DRIVERS"] = "oboe,opensl"

            // Renderer
            env["SDL_OPENGL_LIBRARY"] = rendererId
            env["POJAV_RENDERER"] = rendererId

            rendererEglLib?.let {
                // как у ZL2 для SDL_EGL_LIBRARY: полный путь; наши библиотеки лежат в папке рендерера, а не в nativeLibraryDir
                val full = File(drvDir, it)
                val p = if (full.isFile) full.absolutePath else it
                env["SDL_EGL_LIBRARY"] = p
                env["POJAVEXEC_EGL"] = p
            }

            rendererEnv.forEach { (key, value) ->
                if (value.isNotEmpty()) {
                    env[key] = value
                }
            }


            if (env["MESA_LOADER_DRIVER_OVERRIDE"] == "zink" &&
                !dev.voxelith.launcher.runtime.DriverManager.isPlugin(this, Prefs.renderer)) {
                env["MESA_GLSL_CACHE_DIR"] = cacheDir.absolutePath
                env["MESA_GL_VERSION_OVERRIDE"] = "4.6"
                env["MESA_GLSL_VERSION_OVERRIDE"] = "460"
                env["force_glsl_extensions_warn"] = "true"
                env["allow_glsl_extension_directive_midshader"] = "true"
                env["allow_higher_compat_version"] = "true"
                env.putIfAbsent("LIBGL_ES", "3")
            }

            if (builtinRenderer != null && rendererId == "opengles3_desktopgl_zink_kopper") {
                // как setRendererEnv у ZL2: mesaBased + needsZinkDriverOverride
                env["LIB_MESA_NAME"] = rendererGlLib
                env["MESA_GLSL_CACHE_DIR"] = cacheDir.absolutePath
                env["MESA_LOADER_DRIVER_OVERRIDE"] = "zink"
                env["MESA_GL_VERSION_OVERRIDE"] = "4.6"
                env["MESA_GLSL_VERSION_OVERRIDE"] = "460"
                env["force_glsl_extensions_warn"] = "true"
                env["allow_higher_compat_version"] = "true"
                env["allow_glsl_extension_directive_midshader"] = "true"
                env["LIBGL_DRIVERS_PATH"] = applicationInfo.nativeLibraryDir
                log("KOPPER_ENV egl=${env["POJAVEXEC_EGL"]}")
            }

            if (rendererId == "gallium_virgl") {
                env["VTEST_SOCKET_NAME"] =
                    File(cacheDir, ".virgl_test").absolutePath
            }

            if (rendererId == "opengles2") {
                env["LIBGL_ES"] = "2"
                env["LIBGL_MIPMAP"] = "3"
                env["LIBGL_NOERROR"] = "1"
                env["LIBGL_NOINTOVLHACK"] = "1"
                env["LIBGL_NORMALIZE"] = "1"
            }

            run {
                val vid = Prefs.version.lowercase()
                val key = when {
                    "fabric" in vid -> "INST_FABRIC"
                    "neoforge" in vid -> "INST_NEOFORGE"
                    "forge" in vid -> "INST_FORGE"
                    "quilt" in vid -> "INST_QUILT"
                    "optifine" in vid -> "INST_OPTIFINE"
                    "cleanroom" in vid -> "INST_CLEANROOM"
                    else -> null
                }
                if (key != null) env[key] = "1"
                val gd = VersionsRepo.gameDir(this@GameActivity, Prefs.version)
                if (File(gd, "config/lwjgl3ify.cfg").isFile) {
                    val xdg = File(gd, ".local/share").apply { mkdirs() }
                    env["XDG_DATA_HOME"] = xdg.absolutePath
                }
                log("ENV_EXTRA loader=$key xdg=${env["XDG_DATA_HOME"]}")
            }
            val vkCfg = dev.voxelith.launcher.instances.VersionConfigStore.load(this@GameActivity, id).vulkanDriver
            val vkSystem = vkCfg == "system" || (vkCfg.isEmpty() && Prefs.zinkSysVulkan)
            val vkChoice = if (vkCfg.isEmpty() || vkCfg == "system") Prefs.vulkanDriver else vkCfg
            if (vkSystem) env["POJAV_ZINK_PREFER_SYSTEM_DRIVER"] = "1"
            if (Prefs.zinkVsync) env["POJAV_VSYNC_IN_ZINK"] = "1"
            if (Prefs.dumpShaders) env["LIBGL_VGPU_DUMP"] = "1"
            run {
                val vkd = dev.voxelith.launcher.runtime.VxTurnip.find(this@GameActivity, vkChoice)
                val vkDir = dev.voxelith.launcher.runtime.VxTurnip.driverDir(this@GameActivity, vkd.id)
                env["DRIVER_PATH"] = vkDir
                env["DRIVER_LIB"] = vkd.lib
                env["DRIVER_GPU"] = vkd.gpu
                env.putIfAbsent("TMPDIR", cacheDir.absolutePath)
                log("VULKAN_DRIVER id=${vkd.id} path=$vkDir lib=${vkd.lib} gpu=${vkd.gpu} system=$vkSystem")
                val pojav = env["POJAV_RENDERER"].orEmpty()
                val usesVulkan = "zink" in pojav || pojav == "custom_gallium" || runCatching {
                    File(effGameDir, "options.txt").readLines()
                        .any { it.startsWith("preferredGraphicsBackend:") && "vulkan" in it }
                }.getOrDefault(false)
                if (!vkSystem && !vkd.builtin && usesVulkan) {
                    dev.voxelith.launcher.runtime.VxGuard.arm(this@GameActivity, id, vkd.name, vkCfg.isNotEmpty())
                } else {
                    dev.voxelith.launcher.runtime.VxGuard.disarm(this@GameActivity)
                }
            }

            // Install the COMPLETE environment into THIS process.
            // This must happen after all renderer variables are populated.
            // SFPEW: условия и окружение как в ZL2 2.9.3
            val sfpewLib: String? = run {
                val vc = dev.voxelith.launcher.instances.VersionConfigStore.load(this@GameActivity, id)
                fun on(s: dev.voxelith.launcher.instances.SettingState, global: Boolean) = when (s) {
                    dev.voxelith.launcher.instances.SettingState.FOLLOW_GLOBAL -> global
                    dev.voxelith.launcher.instances.SettingState.ENABLE -> true
                    dev.voxelith.launcher.instances.SettingState.DISABLE -> false
                }
                val plugin = builtinRenderer == null && pluginRenderer != null
                val fpeMod = dev.voxelith.launcher.mods.FpeMods.detect(File(effGameDir, "mods"))
                val mg = builtinRenderer?.id == "opengles3_mobileglues"
                if (mg) dev.voxelith.launcher.runtime.MgConfig.apply(this@GameActivity, env, id)
                val layer = !fpeMod && if (mg) dev.voxelith.launcher.runtime.MgConfig.bool(this@GameActivity, "sfpewLayer", id)
                    else plugin && on(vc.sfpewPluginLayer, Prefs.sfpewPluginLayer)
                log("SFPEW plugin=$plugin fpeMod=$fpeMod layer=$layer")
                if (!layer) return@run null
                val lib = File(applicationInfo.nativeLibraryDir, "libSimpleFPEWrapper.so").absolutePath
                env["SFPEW_LAYER"] = "1"
                env["SFPEW_EGL"] = env["SDL_EGL_LIBRARY"] ?: env["POJAVEXEC_EGL"] ?: "libEGL.so"
                if (on(vc.sfpewRelaxedContext, Prefs.sfpewRelaxedContext)) env["SFPEW_RELAXED_CONTEXT"] = "1"
                env["SDL_OPENGL_LIBRARY"] = lib
                env["SDL_EGL_LIBRARY"] = lib
                lib
            }

            if (dev.voxelith.launcher.mods.FpeMods.has(File(effGameDir, "mods"), "touchcontroller")) {
                val tcCfg = dev.voxelith.launcher.instances.VersionConfigStore.load(this@GameActivity, id)
                dev.voxelith.launcher.touch.ControllerProxy.start(this@GameActivity, tcCfg.touchVibrateMs, tcCfg.touchVibrateKind)
                    .onSuccess { log("TOUCH_PROXY started") }
                    .onFailure { log("TOUCH_PROXY failed: ${it.stackTraceToString()}") }
            }

            uiStatus("ENV E: setenv...")

            dev.voxelith.launcher.core.LaunchLog.section("Env Map")
            env.forEach { (key, value) ->
                try {
                    if (key == "LD_LIBRARY_PATH") Os.unsetenv(key) else Os.setenv(key, value, true)
                    log("ENV_SET $key=$value")
                    dev.voxelith.launcher.core.LaunchLog.add("▷ $key = $value")
                } catch (e: Throwable) {
                    log("ENV_SET_FAILED $key=${e.stackTraceToString()}")
                    throw e
                }
            }

            uiStatus("ENV F: setenv OK")

            // Same linker update used by ZL2
            // Native android_update_LD_LIBRARY_PATH is intentionally
            // disabled for now because the bridge previously crashed here.
            // LD_LIBRARY_PATH is already configured through the Java environment.
            // Skip ZL2 native android_update_LD_LIBRARY_PATH because it crashes
            // on this Android runtime.
            uiStatus("ENV G: linker SKIPPED")
            log("SET_LD_LIBRARY_PATH SKIPPED")

            uiStatus("ENV H: linker OK")

            uiStatus("NATIVE 2: environment ready")

            uiStatus(tr("1/5 Loading Java runtime..."))

            /*
             * ZL2 dlopenJavaRuntime().
             */
            uiStatus(tr("2/5 dlopen Java runtime..."))
            uiStatus(
                "JLI/JVM scan:\\n" +
                rtRoot.absolutePath
            )

            uiStatus(
                "RUNTIME FILES: scan skipped\n" +
                "Runtime loader will locate JLI/JVM directly"
            )

        dev.voxelith.launcher.core.LaunchLog.section("DLOPEN Java Runtime")
        dlopenJavaRuntime(rtRoot, rtName)
            uiStatus(tr("2/5 Java runtime OK"))

            /*
             * ZL2 dlopenEngine().
             *
             * OpenAL is part of the engine side.
             */
            val openal =
                File(natives, "libopenal.so")

            if (openal.isFile) {
                log("OPENAL_FOUND=${openal.absolutePath}")
                log("OPENAL_SIZE=${openal.length()}")
                log("OPENAL_DLOPEN_SKIPPED")
            } else {
                log("OPENAL_NOT_FOUND=${openal.absolutePath}")
            }

            /*
             * Renderer must be loaded before JVM launch.
             */
            uiStatus(tr("3/5 Loading renderer: {0}", versionSettings.renderer))

            val rendererFile = File(drvDir, rendererGlLib)

            val rendererPath =
                if (rendererFile.isFile) {
                    rendererFile.absolutePath
                } else {
                    rendererGlLib
                }

            log("========== RENDERER TEST ==========")
            log("RENDERER_ID=${versionSettings.renderer}")
            log("RENDERER_LIB=$rendererGlLib")
            log("RENDERER_FILE=${rendererFile.absolutePath}")
            log("RENDERER_EXISTS=${rendererFile.isFile}")
            log("RENDERER_SIZE=${if (rendererFile.isFile) rendererFile.length() else -1}")
            log("RENDERER_PATH=$rendererPath")

            dev.voxelith.launcher.core.LaunchLog.section("DLOPEN Renderer")
            if (!ZLBridge.dlopen(rendererPath)) {
                dev.voxelith.launcher.core.LaunchLog.dlopen(rendererPath, false)
                throw IllegalStateException("renderer dlopen failed: $rendererPath")
            }
            log("RENDERER_DLOPEN_OK=$rendererPath")
            dev.voxelith.launcher.core.LaunchLog.dlopen(rendererPath, true)
            log("========== RENDERER TEST END ==========")

            uiStatus(tr("4/5 setupBridgeWindow..."))
            ZLBridge.setupBridgeWindow(surface)
            uiStatus(tr("4/5 bridge OK"))
            log("========== BRIDGE TEST ==========")
            log("SETUP_BRIDGE_WINDOW_OK")
            log("SURFACE=$surface")
            log("========== BRIDGE TEST END ==========")

            /*
             * Build Java command line.
             *
             * VMLauncher expects the first argument to be
             * the Java executable, exactly like ZL2.
             */
            val jvmCmd = buildJvmCommand(
                id, vjson, gameRoot, effGameDir, rtRoot, rtName,
                versionSettings.ramMb, versionSettings.jvmArgs, width, height,
                natives, drvDir, rendererGlLib, lwjglVersion, vars, cp
            ) { log(it) }
            val cmd = jvmCmd.args
            val mainClass = jvmCmd.mainClass
            cmd.addAll(dev.voxelith.launcher.instances.VersionConfigStore.load(this, id).gameArgs.split(Regex("\\s+")).filter { it.isNotBlank() })
            if (sfpewLib != null) {
                cmd.removeAll { it.startsWith("-Dorg.lwjgl.opengl.libname=") }
                cmd.add(1, "-Dorg.lwjgl.opengl.libname=$sfpewLib")
                log("SFPEW libname=$sfpewLib")
            }

            run {
                val mi = cmd.indexOf(mainClass)
                if (mi >= 0) {
                    val tail = ArrayList(cmd.subList(mi + 1, cmd.size))
                    val keep = ArrayList<String>()
                    var k = 0
                    while (k < tail.size) {
                        val x = tail[k]
                        if (x.startsWith("--") && k + 1 < tail.size && tail[k + 1].contains("\${")) { k += 2; continue }
                        if (x.contains("\${")) { k++; continue }
                        keep.add(x)
                        k++
                    }
                    while (cmd.size > mi + 1) cmd.removeAt(cmd.size - 1)
                    cmd.addAll(keep)
                }
            }

            log(
                "=== Native Launch $id " +
                "renderer=${versionSettings.renderer} " +
                "java=$rtName ==="
            )

            log(
                "runtime=$rtRoot"
            )

            log(
                "renderer=$rendererPath"
            )

            log(
                "libraryPath=$libraryPath"
            )

            log(
                "classpath entries=${cp.size}"
            )
            cp.forEachIndexed { index, entry ->
                log("CP[$index]=$entry")
            }

            val lwjglCp = cp.filter {
                val n = File(it).name.lowercase()
                n.contains("lwjgl") || n.contains("glfw")
            }
            uiStatus(
                "LWJGL CP ${lwjglCp.size} entries\\n" +
                lwjglCp.joinToString("\\n") { File(it).name }
            )
            /*
             * Pojav/ZL2 launch order.
             */
            uiStatus(tr("5/5 native hooks"))

            com.movtery.zalithlauncher.bridge.ZLNativeInvoker.registerExitCallback(
                object : com.movtery.zalithlauncher.bridge.ZLNativeInvoker.ExitCallback {
                    override fun onJvmExit(exitCode: Int, isSignal: Boolean) {
                        log("JVM_EXIT_CALLBACK code=$exitCode signal=$isSignal")
                        dev.voxelith.launcher.runtime.VxGuard.exited(this@GameActivity, exitCode == 0 && !isSignal)
                        LogPaths.copyLatestCrash()
                        runOnUiThread { finish() }

                        runOnUiThread {
                            status.text = tr("Minecraft exited\\ncode={0}", exitCode)
                        }

                        launching = false
                    }
                }
            )

            log("ZLNATIVEINVOKER CALLBACK REGISTERED")

            try {
                log("========== EXIT HOOK ==========")

                ZLBridge.setupExitMethod(this)
                log("setupExitMethod OK")

                ZLBridge.initializeGameExitHook()
                log("initializeGameExitHook OK")

                log("========== EXIT HOOK END ==========")
            } catch (t: Throwable) {
                log("EXIT_HOOK_FAILED=${t.stackTraceToString()}")
                uiStatus("EXIT HOOK FAILED")
                throw t
            }

            try {
                val gameDir = VersionsRepo.gameDir(this, Prefs.version).also { it.mkdirs() }
                runCatching {
                    val of = File(gameDir, "options.txt")
                    val lines = if (of.exists()) of.readLines() else emptyList()
                    if (lines.none { it.startsWith("lang:") }) {
                        val loc = java.util.Locale.getDefault()
                        val minor = Regex("(?<![\\d.])1\\.(\\d+)").find(dev.voxelith.launcher.modpack.BuildInfo.hint(Prefs.version))?.groupValues?.get(1)?.toIntOrNull()
                        val country = if (minor != null && minor <= 10) loc.country.uppercase(java.util.Locale.ROOT)
                            else loc.country.lowercase(java.util.Locale.ROOT)
                        of.writeText((lines + "lang:${loc.language}_$country").joinToString("\n") + "\n")
                        log("GAME_LANG=${loc.language}_$country")
                    }
                }
                runCatching {
                    val api = Prefs.graphicsApi
                    val key = "preferredGraphicsBackend"
                    val value = when (api) { "vulkan" -> "\"vulkan\""; "opengl", "default_opengl" -> "\"opengl\""; else -> "\"default\"" }
                    val force = api == "opengl" || api == "vulkan"
                    val of = File(gameDir, "options.txt")
                    val lines = if (of.exists()) of.readLines().toMutableList() else mutableListOf()
                    val idx = lines.indexOfFirst { it.startsWith("$key:") }
                    if (idx < 0) lines.add("$key:$value") else if (force) lines[idx] = "$key:$value"
                    of.writeText(lines.joinToString("\n") + "\n")
                    log("GRAPHICS_API=$api $key:${lines.firstOrNull { it.startsWith("$key:") }}")
                }

                log("CHDIR_TARGET=${gameDir.absolutePath}")

                val result = ZLBridge.chdir(gameDir.absolutePath)

                log("CHDIR_RESULT=$result")

                if (result != 0) {
                    throw IllegalStateException(
                        "chdir failed: $result -> ${gameDir.absolutePath}"
                    )
                }

                uiStatus("CHDIR OK")
            } catch (t: Throwable) {
                log("CHDIR_FAILED=${t.stackTraceToString()}")
                uiStatus("CHDIR FAILED")
                throw t
            }

            log("JAVA_RUNTIME_PREP_OK")

    uiStatus("JVM CALL ENTER")
log("JVM_CALL_ENTER")

val code: Int

try {
    log("JVM_BRIDGE_BEFORE_CALL")
    uiStatus("VMLAUNCHER CALL")

    val launcherClass = com.oracle.dalvik.VMLauncher::class.java
    log("VMLAUNCHER_CLASS=${launcherClass.name}")
    log("VMLAUNCHER_LOADER=${launcherClass.classLoader}")

    val methods = launcherClass.declaredMethods
    log("VMLAUNCHER_METHOD_COUNT=${methods.size}")
    for (m in methods) {
        log("VMLAUNCHER_METHOD=${m.toGenericString()}")
    }

    run {
        val i = cmd.indexOfFirst { it.startsWith("-Djava.library.path=") }
        if (i >= 0) {
            val parts = cmd[i].removePrefix("-Djava.library.path=").split(":").filter { it.isNotEmpty() }
            val nl = parts.firstOrNull { it.endsWith("/lib/arm64") }
            if (nl != null) cmd[i] = "-Djava.library.path=" + (listOf(nl) + parts.filter { it != nl }).joinToString(":")
            val nlib = this@GameActivity.applicationInfo.nativeLibraryDir
            if (cmd.none { it.startsWith("-Dorg.lwjgl.openal.libname=") }) cmd.add(i + 1, "-Dorg.lwjgl.openal.libname=$nlib/libopenal.so")
            cmd.firstOrNull { it.startsWith("-Dorg.lwjgl.librarypath=") }?.removePrefix("-Dorg.lwjgl.librarypath=")?.let { d ->
                val ft = java.io.File(d, "libfreetype.so")
                if (ft.isFile && cmd.none { it.startsWith("-Dorg.lwjgl.freetype.libname=") }) cmd.add(i + 1, "-Dorg.lwjgl.freetype.libname=" + ft.absolutePath)
            }
            log("FLAGS_EXTRA openal=$nlib/libopenal.so")
        }
    }
    run {
        val raw = runCatching { dev.voxelith.launcher.core.Prefs.versionInfo }.getOrDefault("").trim()
        val vt = cmd.indexOf("--versionType")
        if (raw.isNotEmpty() && vt >= 0 && vt + 1 < cmd.size) {
            val vi = cmd.indexOf("--version")
            val mcv = if (vi >= 0 && vi + 1 < cmd.size) cmd[vi + 1] else ""
            val lv = runCatching { this@GameActivity.packageManager.getPackageInfo(this@GameActivity.packageName, 0).versionName }.getOrNull() ?: ""
            cmd[vt + 1] = raw.replace("[vx_version]", lv).replace("[mc_version]", mcv).replace('\n', ' ').take(64)
            log("VERSION_TYPE_CUSTOM=${cmd[vt + 1]}")
        }
    }
    val argv = cmd.toTypedArray()
    dev.voxelith.launcher.core.LaunchLog.args(argv)

    log("JVM_BRIDGE_ARGC=${argv.size}")
    argv.forEachIndexed { index, arg ->
        log("JVM_BRIDGE_ARGV[$index]=$arg")
    }
    log("JVM_BRIDGE_BEFORE_NATIVE")
    log("VXLOG_UNBUFFER=${dev.voxelith.launcher.runtime.VxLog.unbuffer()}")
    val gameLog = LogPaths.file("latest_game.log")
    val logHead = dev.voxelith.launcher.core.LaunchLog.headText().trimEnd() +
        "\n==================== Game Log ===================="
    val loggerReady = java.util.concurrent.CountDownLatch(1)
    // ZL2 запускает LoggerBridge в главном потоке
    runOnUiThread {
        runCatching {
            gameLog.createNewFile()
            com.movtery.zalithlauncher.bridge.LoggerBridge.start(gameLog.absolutePath)
            com.movtery.zalithlauncher.bridge.LoggerBridge.append(logHead)
        }.onFailure { log("LOGGER_BRIDGE_FAILED=${it.stackTraceToString()}") }
        loggerReady.countDown()
    }
    loggerReady.await()

    code = ZLBridge.launchJVM(argv)

    log("JVM_BRIDGE_AFTER_CALL code=$code")
    uiStatus("JVM RETURN code=$code")
} catch (t: Throwable) {
    log("JVM_BRIDGE_EXCEPTION=${t.stackTraceToString()}")
    uiStatus("JVM EXCEPTION: ${t.javaClass.simpleName}: ${t.message}")
    throw t
}

            log(
                "=== Minecraft exit code $code ==="
            )

            runOnUiThread {
                status.text =
                    tr("Minecraft exited\ncode={0}", code)
            }

        } catch (e: Throwable) {
            log(
                "=== Native launcher error ===\n" +
                e.stackTraceToString()
            )

            runOnUiThread {
                status.text =
                    tr("Error starting:\n") +
                    (e.message ?: e.javaClass.name)
            }
        } finally {
            launching = false
        }
    }


    /**
     * Pojav-style Java runtime preparation.
     *
     * This does not launch Java and does not modify the native bridge.
     * It only validates the runtime and prints the exact paths that the
     * native JVM launcher is expected to use.
     */
    private fun prepareJavaRuntime(
        rtRoot: File,
        nativesDir: File,
        rendererDir: File,
        gameRoot: File
    ) {
        log("========== JAVA RUNTIME PREP ==========")

        require(rtRoot.isDirectory) {
            "Runtime directory missing: ${rtRoot.absolutePath}"
        }

        val javaBin = File(rtRoot, "bin/java")
        require(javaBin.isFile) {
            "Java executable missing: ${javaBin.absolutePath}"
        }

        val jreLib = File(rtRoot, "lib")
        val jliDir = File(jreLib, "jli")

        val serverJvm = File(jreLib, "server/libjvm.so")
        val clientJvm = File(jreLib, "client/libjvm.so")

        val jvmDir = when {
            serverJvm.isFile -> serverJvm.parentFile
            clientJvm.isFile -> clientJvm.parentFile
            else -> null
        }

        log("JAVA_HOME=${rtRoot.absolutePath}")
        log("JAVA_BIN=${javaBin.absolutePath}")
        log("JRE_LIB=${jreLib.absolutePath}")
        log("JLI_DIR=${jliDir.absolutePath}")
        log("JVM_DIR=${jvmDir?.absolutePath ?: "<NOT FOUND>"}")
        log("NATIVE_DIR=${nativesDir.absolutePath}")
        log("RENDERER_DIR=${rendererDir.absolutePath}")
        log("GAME_ROOT=${gameRoot.absolutePath}")

        log("libjli.so=${File(jliDir, "libjli.so").isFile}")
        log("libjvm.so=${serverJvm.isFile || clientJvm.isFile}")

        val libraryPaths = linkedSetOf<String>()

        if (jvmDir != null) {
            libraryPaths += jvmDir.absolutePath
        }

        if (jliDir.isDirectory) {
            libraryPaths += jliDir.absolutePath
        }

        if (jreLib.isDirectory) {
            libraryPaths += jreLib.absolutePath
        }

        if (nativesDir.isDirectory) {
            libraryPaths += nativesDir.absolutePath
        }

        if (rendererDir.isDirectory) {
            libraryPaths += rendererDir.absolutePath
        }

        // Android system/vendor locations used by Pojav-style runtimes.
        libraryPaths += "/system/lib64"
        libraryPaths += "/vendor/lib64"
        libraryPaths += "/system/lib"
        libraryPaths += "/vendor/lib"

        val oldLd = System.getenv("LD_LIBRARY_PATH").orEmpty()

        val ld = buildString {
            append(libraryPaths.joinToString(":"))

            if (oldLd.isNotBlank()) {
                append(":")
                append(oldLd)
            }
        }

        log("LD_LIBRARY_PATH=$ld")

        // These are consumed by the native launcher / renderer.
        log("JAVA_HOME=${
            rtRoot.absolutePath
        }")
        log("POJAV_NATIVEDIR=${nativesDir.absolutePath}")
        log("TMPDIR=${cacheDir.absolutePath}")
        log("PATH=${File(rtRoot, "bin").absolutePath}:<ANDROID_PATH>")

        // Verify important runtime libraries before entering native code.
        val important = listOf(
            File(jliDir, "libjli.so"),
            File(jvmDir ?: jreLib, "libjvm.so"),
            File(jreLib, "libjava.so"),
            File(jreLib, "libverify.so"),
            File(jreLib, "libnet.so"),
            File(jreLib, "libnio.so")
        )

        for (lib in important) {
            log("JRE_LIB_CHECK ${lib.absolutePath} exists=${lib.isFile}")
        }

        log("LD_PATH_ENTRIES=${libraryPaths.size}")
        log("========== JAVA RUNTIME PREP END ==========")
    }

    private fun detectJavaLibDir(rtRoot: File): String {
        // Avoid recursively scanning the Android app-private runtime.
        // Current bundled ARM64 runtimes use lib/aarch64/{server,jli}.
        val candidates = listOf(
            // JRE 17/21/25
            "lib/server/libjvm.so",
            "lib/client/libjvm.so",

            // Older JRE 8 ARM64 layout
            "lib/aarch64/server/libjvm.so",
            "lib/arm64/server/libjvm.so",
            "lib/aarch64/client/libjvm.so",
            "lib/arm64/client/libjvm.so"
        )

        for (relative in candidates) {
            val file = File(rtRoot, relative)
            if (file.isFile) {
                val libDir = file.parentFile?.parentFile
                    ?: throw IllegalStateException(
                        "Invalid libjvm path: ${file.absolutePath}"
                    )

                return "/" + rtRoot.toPath()
                    .relativize(libDir.toPath())
                    .toString()
                    .replace(File.separatorChar, '/')
            }
        }

        throw IllegalStateException(
            "libjvm.so not found in expected ARM64 runtime paths: " +
                candidates.joinToString(", ")
        )
    }

    private fun dlopenJavaRuntime(
        rtRoot: File,
        rtName: String
    ) {
        runCatching { LogPaths.file("latest_game.log").writeText("") }
        LogPaths.markLaunch()
        runCatching { LogPaths.file("hs_err_last.log").delete() }
        log("========== JAVA RUNTIME LOAD ==========")
        log("RT_NAME=$rtName")
        log("RT_ROOT=${rtRoot.absolutePath}")

        val javaLibDir = detectJavaLibDir(rtRoot)

        log("JAVA_LIB_DIR=$javaLibDir")

        val javaRoot = if (
            rtName.contains("8", ignoreCase = true) &&
            File(rtRoot, "jre").isDirectory
        ) {
            File(rtRoot, "jre")
        } else {
            rtRoot
        }

        val libRoot = File(
            javaRoot,
            javaLibDir.removePrefix("/")
        )

        log("JAVA_ROOT=${javaRoot.absolutePath}")
        log("LIB_ROOT=${libRoot.absolutePath}")

        File(libRoot, "libtinyiconv.so").takeIf { it.isFile }?.let { f ->
            val ok = runCatching { ZLBridge.dlopen(f.absolutePath) }.getOrDefault(false)
            log("TINYICONV_PRELOAD=$ok")
            dev.voxelith.launcher.core.LaunchLog.dlopen(f.absolutePath, ok)
        }

        val required = listOf(
            "libjli.so",
            "jli/libjli.so",
            "server/libjvm.so",
            "libfreetype.so",
            "libverify.so",
            "libjava.so",
            "libnet.so",
            "libnio.so",
        )

        for (relative in required) {
            val file = File(libRoot, relative)

            log("JAVA_LIB_CHECK=$relative exists=${file.isFile}")

            if (!file.isFile) {
                continue
            }

            uiStatus("Loading: $relative")

            try {
                if (!ZLBridge.dlopen(file.absolutePath)) {
                    val why = runCatching { System.load(file.absolutePath); tr("System.load succeeded, the problem is in the namespace") }
                        .getOrElse { it.message ?: it.javaClass.simpleName }
                    log("DLOPEN_WHY=$why")
                    throw IllegalStateException("dlopen failed: ${file.absolutePath} :: $why")
                }
                log("SYSTEM_LOAD_OK=$relative")
                dev.voxelith.launcher.core.LaunchLog.dlopen(file.absolutePath, true)
                uiStatus("Loaded: $relative")
            } catch (e: Throwable) {
                log("SYSTEM_LOAD_FAILED=$relative")
                dev.voxelith.launcher.core.LaunchLog.dlopen(file.absolutePath, false, e.message)
                log("SYSTEM_LOAD_ERROR=${e.stackTraceToString()}")
                uiStatus("LOAD FAILED: $relative")
                throw e
            }
        }

        /*
         * Do not eagerly System.load every runtime .so.
         * Optional libraries are resolved by the linker when needed.
         */
        for (awt in listOf("libawt.so", "libawt_headless.so", "libfontmanager.so")) {
            val f = File(libRoot, awt)
            if (f.isFile) {
                val ok = runCatching { ZLBridge.dlopen(f.absolutePath) }.getOrDefault(false)
                log("AWT_PRELOAD $awt ok=$ok")
                dev.voxelith.launcher.core.LaunchLog.dlopen(f.absolutePath, ok)
            }
        }
        log("SYSTEM_LOAD_EXTRA_SKIPPED")
        log("JAVA_RUNTIME_PRELOAD_OK")
        log("========== JAVA RUNTIME LOAD END ==========")
    }

    private fun subst(
        input: String,
        vars: Map<String, String>
    ): String {
        var result = input

        vars.forEach { (key, value) ->
            result = result.replace(
                "\${$key}",
                value
            )
        }

        return result
    }
}
