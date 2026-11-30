package dev.kyralabs.pingogram.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kyralabs.pingogram.core.ui.illustration.Illustration
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene
import dev.kyralabs.pingogram.core.ui.illustration.Illustrations
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.theme.spacing

/**
 * The Material 3 Expressive empty state (`docs/DESIGN_SYSTEM.md` §6): the screen's illustration [scene]
 * (`docs/adr/0046-illustrations.md`), a `headlineSmallEmphasized` title, a `bodyMedium` body and an optional [action],
 * centered in the available space. It scrolls when it does not fit, e.g. in landscape at 200% font scale. The scene
 * enters, plays its loop twice and rests ([Illustration]); it is decorative, so screen readers skip it.
 *
 * @param action the screen's next step, if it has one: a [Button] with [ButtonDefaults.shapes].
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EmptyState(
    scene: IllustrationScene,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        // At least as tall as the viewport, so short content is centered and long content scrolls.
        val minHeight = if (constraints.hasBoundedHeight) maxHeight else Dp.Unspecified
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minHeight)
                    .padding(
                        horizontal = MaterialTheme.spacing.windowMarginCompact,
                        vertical = MaterialTheme.spacing.extraLarge,
                    ),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Illustration(scene)
            Spacer(Modifier.height(MaterialTheme.spacing.extraLarge))
            Text(
                text = title,
                modifier = Modifier.widthIn(max = TextMaxWidth).semantics { heading() },
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
            Spacer(Modifier.height(MaterialTheme.spacing.small))
            Text(
                text = body,
                modifier = Modifier.widthIn(max = TextMaxWidth),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (action != null) {
                Spacer(Modifier.height(MaterialTheme.spacing.extraLarge))
                action()
            }
        }
    }
}

// Keeps centered lines short enough to read on wide windows.
private val TextMaxWidth = 360.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@PingogramPreviews
@Composable
private fun EmptyStatePreview() {
    PingogramPreview {
        EmptyState(
            scene = Illustrations.s03,
            title = "Nothing here yet",
            body = "Content shows up here as soon as there is some.",
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@PingogramPreviews
@Composable
private fun EmptyStateErrorPreview() {
    PingogramPreview {
        EmptyState(
            scene = Illustrations.s06,
            title = "Something went wrong",
            body = "Check your connection and try again.",
            action = {
                Button(onClick = {}, shapes = ButtonDefaults.shapes()) {
                    Text("Try again", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            },
        )
    }
}
