package shiroikuma.shashinsoji

import android.app.Application
import android.content.Context
import kotlin.concurrent.thread
import shiroikuma.shashinsoji.data.AppState
import shiroikuma.shashinsoji.diag.Diag
import shiroikuma.shashinsoji.sk.SkLanguage
import shiroikuma.shashinsoji.sk.SkUi

class ShashinsojiApp : Application() {
    // Below Android 13 the chosen language does not reach the application context by itself, and
    // what is built off it (a notification) would come out in the system's language.
    override fun attachBaseContext(base: Context) = super.attachBaseContext(SkLanguage.wrap(base))

    override fun onCreate() {
        super.onCreate()
        SkUi.init(this)
        AppState.init(this)
        Diag.init(this)
        // What the screens read is made here, before any screen is drawn: a state first made by a
        // reading in the background, while a screen was being drawn, could not be read by that screen
        // and ended the app (+004, on opening a directory read before).
        shiroikuma.shashinsoji.scan.Scanner.progress
        shiroikuma.shashinsoji.ui.Desk.directory
        shiroikuma.shashinsoji.ui.Nav.bundle
        // Asserted at every start: the system forgets the per-app language over a sideloaded update.
        SkLanguage.reassert(this)
        val keepDays = SkUi.diagKeepDays
        thread(name = "diag-clean-up") { Diag.cleanUp(this, keepDays) }
    }
}
