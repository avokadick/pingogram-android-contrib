package dev.kyralabs.pingogram.feature.settings.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.kyralabs.pingogram.core.ui.illustration.Illustration
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene
import dev.kyralabs.pingogram.core.ui.illustration.Illustrations
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews

/**
 * A feature page's explainer (`docs/adr/0046-illustrations.md` point 8): its 120 × 120 [scene], first on the page and
 * centred above its first group. It shows each time the page opens. It is decorative, like every illustration, and
 * cannot be dismissed: the page's groups and footers carry its meaning.
 */
@Composable
internal fun SettingsExplainer(
    scene: IllustrationScene,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Illustration(scene) }
}

@PingogramPreviews
@Composable
private fun SettingsExplainerPreview() {
    PingogramPreview { SettingsExplainer(Illustrations.s42) }
}
