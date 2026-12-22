package fi.vladi.versome

import android.app.Application
import fi.vladi.versome.i18n.UiStrings

class VersoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        UiStrings.initialize(this)
    }
}
