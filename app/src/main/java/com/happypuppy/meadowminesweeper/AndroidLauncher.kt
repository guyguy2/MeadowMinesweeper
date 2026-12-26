package com.happypuppy.meadowminesweeper

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.happypuppy.meadowminesweeper.ui.AppBuildInfo

class AndroidLauncher : AndroidApplication() {
    @Volatile
    private var firstFrameRendered: Boolean = false

    @Volatile
    private var cachedSystemReducedMotion: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstFrameRendered && (SystemClock.uptimeMillis() - splashStartMs) < SPLASH_MAX_HOLD_MS
        }
        super.onCreate(savedInstanceState)
        cachedSystemReducedMotion = readSystemReducedMotion()
        configureEdgeToEdgeSystemBars()
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
        }
        val gdxGame = MeadowMinesweeperGdxGame(
            buildInfo = readBuildInfo(),
            onOpenPrivacyPolicy = { openExternalUrl(MeadowMinesweeperGdxGame.PRIVACY_POLICY_URL) },
            onRateApp = { openPlayStore() },
            onFirstFrameRendered = { firstFrameRendered = true },
        )
        initialize(gdxGame, config)
        attachSafeAreaInsetsListener(gdxGame)
    }

    override fun onResume() {
        super.onResume()
        cachedSystemReducedMotion = readSystemReducedMotion()
        window.decorView.requestApplyInsets()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            cachedSystemReducedMotion = readSystemReducedMotion()
            configureEdgeToEdgeSystemBars()
            window.decorView.requestApplyInsets()
        }
    }

    private fun attachSafeAreaInsetsListener(gdxGame: MeadowMinesweeperGdxGame) {
        val decor = window.decorView
        decor.setOnApplyWindowInsetsListener { view, insets ->
            forwardSafeAreaInsets(gdxGame, insets)
            view.onApplyWindowInsets(insets)
        }
        decor.rootWindowInsets?.let { forwardSafeAreaInsets(gdxGame, it) }
        decor.requestApplyInsets()
    }

    private fun forwardSafeAreaInsets(gdxGame: MeadowMinesweeperGdxGame, insets: WindowInsets) {
        val left: Int
        val top: Int
        val right: Int
        val bottom: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = insets.getInsets(WindowInsets.Type.displayCutout())
            val gestures = insets.getInsets(WindowInsets.Type.systemGestures())
            left = cutout.left
            top = maxOf(cutout.top, gestures.top)
            right = cutout.right
            bottom = maxOf(cutout.bottom, gestures.bottom)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val dc = insets.displayCutout
            @Suppress("DEPRECATION")
            val gestureTop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                insets.systemGestureInsets.top
            } else {
                insets.stableInsetTop
            }
            @Suppress("DEPRECATION")
            val gestureBottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                insets.systemGestureInsets.bottom
            } else {
                insets.stableInsetBottom
            }
            left = dc?.safeInsetLeft ?: 0
            top = maxOf(dc?.safeInsetTop ?: 0, gestureTop)
            right = dc?.safeInsetRight ?: 0
            bottom = maxOf(dc?.safeInsetBottom ?: 0, gestureBottom)
        } else {
            @Suppress("DEPRECATION")
            val stableTop = insets.stableInsetTop
            @Suppress("DEPRECATION")
            val stableBottom = insets.stableInsetBottom
            left = 0
            top = stableTop
            right = 0
            bottom = stableBottom
        }
        gdxGame.updateSafeAreaInsetsPx(left, top, right, bottom)
    }

    private fun configureEdgeToEdgeSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.apply {
                setSystemBarsAppearance(
                    0,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                )
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    private fun openPlayStore() {
        runOnUiThread {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=$packageName"),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                openExternalUrl("https://play.google.com/store/apps/details?id=$packageName")
            }
        }
    }

    private fun openExternalUrl(url: String) {
        runOnUiThread {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(webIntent)
            } catch (_: ActivityNotFoundException) {
                // No browser installed; ignore safely.
            }
        }
    }

    private fun readBuildInfo(): AppBuildInfo {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0)
        }
        val vName = pkgInfo.versionName ?: "1.0.0"
        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        return AppBuildInfo(
            versionName = vName,
            versionCode = vCode,
            systemReducedMotion = cachedSystemReducedMotion,
            systemReducedMotionProvider = { cachedSystemReducedMotion },
        )
    }

    private fun readSystemReducedMotion(): Boolean {
        val animScale = try {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        return animScale == 0f
    }

    companion object {
        private const val SPLASH_MAX_HOLD_MS = 1_200L
    }
}
