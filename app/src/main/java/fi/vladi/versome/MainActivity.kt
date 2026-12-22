package fi.vladi.versome

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.vladi.versome.ads.Ads
import fi.vladi.versome.ui.VersoApp

class MainActivity : ComponentActivity() {
    private lateinit var ads: Ads
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ads = Ads(this)
        setContent { VersoApp(viewModel<VersoViewModel>(), ads, onExit = { finish() }) }
    }
    override fun onDestroy() {
        ads.destroy()
        super.onDestroy()
    }
}
