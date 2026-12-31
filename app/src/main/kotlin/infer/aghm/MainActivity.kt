package infer.aghm

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import infer.aghm.state.AghmViewModel
import infer.aghm.ui.screens.MainShell
import infer.aghm.ui.theme.AghmTheme
import infer.aghm.ui.theme.isAghmDarkTheme

class MainActivity : ComponentActivity() {
    private val viewModel: AghmViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        setContent {
            val uiState by viewModel.state.collectAsStateWithLifecycle()
            val isDark = isAghmDarkTheme(uiState.uiPrefs.colorMode)

            LaunchedEffect(isDark) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }

            AghmTheme(uiPrefs = uiState.uiPrefs) {
                MainShell(viewModel = viewModel)
            }
        }
    }
}
