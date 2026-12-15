package ai.ember.embodiment

import ai.ember.embodiment.ui.EmberNav
import ai.ember.embodiment.ui.EmberTheme
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/** FragmentActivity (a ComponentActivity) because BiometricPrompt needs one. Edge-to-edge is enforced on Android 15; insets handled in Compose. */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val graph = applicationContext.graph
        // While private mode is unlocked: no screenshots, no screen recording, blank recent-apps thumbnail.
        lifecycleScope.launch {
            graph.adultGate.unlocked.collect { unlocked ->
                if (unlocked) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        setContent {
            EmberTheme {
                Surface(Modifier.fillMaxSize().safeDrawingPadding()) { EmberNav(graph) }
            }
        }
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        applicationContext.graph.adultGate.touch()
    }
}
