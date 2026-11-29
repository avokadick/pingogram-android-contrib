package dev.kyralabs.pingogram.pushtest

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.core.ui.theme.spacing
import javax.inject.Inject

/** The spike's screen ("Push test", debug builds only): pick a distributor, then read each step's result. */
@AndroidEntryPoint
class PushTestActivity : ComponentActivity() {
    @Inject
    lateinit var pushTest: PushTest

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PingogramTheme {
                val state by pushTest.state.collectAsStateWithLifecycle()
                PushTestScreen(state, onRegister = pushTest::register, onRefresh = pushTest::refresh)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        pushTest.refresh()
    }
}

@Composable
private fun PushTestScreen(
    state: PushTest.State,
    onRegister: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            Text("UnifiedPush test, first account", style = MaterialTheme.typography.titleLarge)
            Text("Distributor chosen: ${state.distributor ?: "none"}")
            Text("Registration (kept across restarts): ${state.registration}")
            Text("Telegram: ${state.step}")
            Text("Last push: ${state.lastPush}")
            if (state.distributors.isEmpty()) {
                Text("No UnifiedPush distributor is installed. Install ntfy, then come back.")
            }
            state.distributors.forEach { distributor ->
                Button(onClick = { onRegister(distributor) }) { Text("Register with $distributor") }
            }
            FilledTonalButton(onClick = onRefresh) { Text("Look for distributors again") }
        }
    }
}
