package ai.ember.embodiment.ui

import ai.ember.embodiment.core.EmberGraph
import ai.ember.embodiment.core.capabilityNamesFor
import ai.ember.embodiment.core.permissions.ConsentFlowScreen
import ai.ember.embodiment.core.permissions.EmberPermission
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

object Routes {
    const val CONSENT = "consent"
    const val OPT_IN = "listening-opt-in"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val LOG = "log"
    const val MODELS = "models"
    const val PRIVATE_PACK = "private-files"
}

@Composable
fun EmberNav(graph: EmberGraph) {
    val nav = rememberNavController()
    val settings by graph.settings.settings.collectAsState()
    val start = if (settings.consentCompleted) Routes.HOME else Routes.CONSENT
    Column(Modifier.fillMaxSize()) {
        StatusBar(graph) // always visible on every screen: what is on + one-tap kill switch
        NavHost(nav, startDestination = start, modifier = Modifier.weight(1f)) {
            composable(Routes.CONSENT) {
                ConsentFlowScreen(
                    onFinished = {
                        syncConsentGates(graph)
                        nav.navigate(Routes.OPT_IN) { popUpTo(Routes.CONSENT) { inclusive = true } }
                    },
                    onDecision = { p, granted -> graph.logEvent("user", "consent." + p.name.lowercase() + (if (granted) ".granted" else ".denied"), true) },
                    onSkipped = { p -> graph.logEvent("user", "consent." + p.name.lowercase() + ".skipped") },
                )
            }
            composable(Routes.OPT_IN) { ListeningOptInScreen(graph) { goHome(nav, graph) } }
            composable(Routes.HOME) {
                HomeScreen(
                    graph,
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onLog = { nav.navigate(Routes.LOG) },
                    onModels = { nav.navigate(Routes.MODELS) },
                    onConsent = { nav.navigate(Routes.CONSENT) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    graph, onBack = { nav.popBackStack() }, onModels = { nav.navigate(Routes.MODELS) }, onConsent = { nav.navigate(Routes.CONSENT) },
                    onPrivateFiles = { nav.navigate(Routes.PRIVATE_PACK) },
                )
            }
            composable(Routes.LOG) { ActionLogScreen(graph) { nav.popBackStack() } }
            composable(Routes.PRIVATE_PACK) { PrivatePackScreen(graph) { nav.popBackStack() } }
            composable(Routes.MODELS) { ModelImportScreen(graph) { nav.popBackStack() } }
        }
    }
}

private fun goHome(nav: NavHostController, graph: EmberGraph) {
    graph.settings.update { it.copy(consentCompleted = true) }
    nav.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
}

/** After the consent flow, record each capability the user actually allowed (the Allow tap is the consent). */
private fun syncConsentGates(graph: EmberGraph) {
    val ctx = graph.app
    EmberPermission.entries.forEach { p ->
        val granted = p.isGranted(ctx)
        capabilityNamesFor(p).forEach { cap -> if (granted) graph.consent.setEnabled(cap, true) }
    }
}
