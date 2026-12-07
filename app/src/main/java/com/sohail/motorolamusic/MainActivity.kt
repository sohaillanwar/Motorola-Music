package com.sohail.motorolamusic

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sohail.motorolamusic.ui.navigation.MusicNavGraph
import com.sohail.motorolamusic.ui.theme.AmoledBackground
import com.sohail.motorolamusic.ui.theme.LightBackground
import com.sohail.motorolamusic.ui.theme.MotorolaMusicTheme
import com.sohail.motorolamusic.ui.theme.resolveDarkTheme
import com.sohail.motorolamusic.ui.viewmodel.LibraryViewModel
import com.sohail.motorolamusic.ui.viewmodel.PlayerViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val playerViewModel: PlayerViewModel = viewModel()
            val libraryViewModel: LibraryViewModel = viewModel()

            val controller by playerViewModel.controller.collectAsStateWithLifecycle()
            val playerState by playerViewModel.uiState.collectAsStateWithLifecycle()
            val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()

            val isDarkTheme = resolveDarkTheme(libraryState.themeMode)
            val pageBackground = if (isDarkTheme) AmoledBackground else LightBackground
            val accent by animateColorAsState(
                targetValue = libraryState.accentTheme.accentFor(isDarkTheme),
                animationSpec = tween(durationMillis = 260),
                label = "app_accent_color",
            )

            var isKeepScreenTargetActive by remember { mutableStateOf(false) }

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window ?: return@SideEffect
                    window.setBackgroundDrawable(ColorDrawable(pageBackground.toArgb()))
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                        @Suppress("DEPRECATION")
                        window.statusBarColor = pageBackground.toArgb()
                        @Suppress("DEPRECATION")
                        window.navigationBarColor = pageBackground.toArgb()
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        window.isNavigationBarContrastEnforced = false
                    }
                    val insetsController = WindowCompat.getInsetsController(window, view)
                    insetsController.isAppearanceLightStatusBars = !isDarkTheme
                    insetsController.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            DisposableEffect(libraryState.keepScreenOn, isKeepScreenTargetActive) {
                val shouldKeepOn = libraryState.keepScreenOn && isKeepScreenTargetActive
                if (shouldKeepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            MotorolaMusicTheme(
                darkTheme = isDarkTheme,
                accentColor = accent,
            ) {
                MusicNavGraph(
                    controller = controller,
                    playerState = playerState,
                    libraryState = libraryState,
                    playerViewModel = playerViewModel,
                    libraryViewModel = libraryViewModel,
                    isDarkTheme = isDarkTheme,
                    accent = accent,
                    onKeepScreenActiveChange = { isKeepScreenTargetActive = it },
                )
            }
        }
    }
}
