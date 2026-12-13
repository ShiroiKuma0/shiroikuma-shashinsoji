package shiroikuma.shashinsoji

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.ui.Root
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import shiroikuma.shashinsoji.sk.SkLanguage
import shiroikuma.shashinsoji.sk.SkRole
import shiroikuma.shashinsoji.sk.SkTheme
import shiroikuma.shashinsoji.sk.SkToastHost
import shiroikuma.shashinsoji.sk.SkUi
import shiroikuma.shashinsoji.sk.SkUiScreen

/**
 * The app's one window. It paints the window's ground and the strips under the status and
 * navigation bars from their roles, and hosts the screens between them: the directories and
 * their bundles, and the UI page over them.
 */
class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(SkLanguage.wrap(newBase))

    override fun onResume() { super.onResume(); inFront = true; resumes++; shiroikuma.shashinsoji.ui.Handover.resume(this) }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); setIntent(intent); shiroikuma.shashinsoji.ui.Handover.take(this, intent) }

    override fun onPause() { inFront = false; super.onPause() }

    companion object {
        /** Whether the app's own window is the one in front, where its own toast shows. */
        @Volatile
        var inFront = false
            private set

        /** Raised whenever the app is come back to: what may have changed outside it — a right given, a directory gone — is looked at again. */
        var resumes by androidx.compose.runtime.mutableIntStateOf(0)
            private set
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SkUi.init(this)
        AppState.init(this)
        // Another app may have handed a directory over; a window that is only built anew does not open it again.
        if (savedInstanceState == null) shiroikuma.shashinsoji.ui.Handover.take(this, intent)
        // The theme can only say black before any code runs; from here on the role decides.
        window.setBackgroundDrawable(ColorDrawable(SkUi.argb(SkRole.GROUND)))
        setContent {
            SkTheme {
                val ground = SkUi.color(SkRole.GROUND)
                val status = SkUi.color(SkRole.BAR_STATUS)
                val navigation = SkUi.color(SkRole.BAR_NAVIGATION)
                var page by rememberSaveable { mutableStateOf(false) }
                // The system draws its bars' marks light or dark; which one is read off the role behind them.
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(SkUi.argb(SkRole.GROUND)))
                    enableEdgeToEdge(statusBarStyle = barStyle(status.luminance() > 0.5f), navigationBarStyle = barStyle(navigation.luminance() > 0.5f))
                }
                Box(Modifier.fillMaxSize().background(ground)) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(status))
                        Box(Modifier.fillMaxWidth().weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
                            if (page) SkUiScreen(onBack = { page = false }, onOpenAppSettings = null) else Root(onOpenUi = { page = true })
                        }
                        Box(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(navigation))
                    }
                    SkToastHost(Modifier.windowInsetsPadding(WindowInsets.safeDrawing))
                }
            }
        }
    }

    /** A bar the window draws behind itself: nothing of the system's own over it, only its marks. */
    private fun barStyle(lightGround: Boolean): SystemBarStyle =
        if (lightGround) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
}
