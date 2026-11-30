package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.toArgb
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme

/**
 * The colors a Mini App gets (`themeParameters`, `theme_changed`), from the app's color roles as their places in the
 * app use them (`docs/DESIGN_SYSTEM.md` §2.2, `docs/adr/0044-mini-apps.md` point 4): the page is the app's `surface`,
 * a grouped page a settings page (`surfaceContainerHigh`, its sections on `surface`, `outlineVariant` between them),
 * the header and bottom bar the top bar's `surfaceContainer`, buttons and links `primary`, a destructive one `error`.
 */
internal fun miniAppTheme(colors: ColorScheme): MiniAppTheme =
    with(colors) {
        MiniAppTheme(
            background = surface.toArgb(),
            secondaryBackground = surfaceContainerHigh.toArgb(),
            headerBackground = surfaceContainer.toArgb(),
            bottomBarBackground = surfaceContainer.toArgb(),
            sectionBackground = surface.toArgb(),
            sectionSeparator = outlineVariant.toArgb(),
            text = onSurface.toArgb(),
            accentText = primary.toArgb(),
            sectionHeaderText = primary.toArgb(),
            subtitleText = onSurfaceVariant.toArgb(),
            destructiveText = error.toArgb(),
            hint = onSurfaceVariant.toArgb(),
            link = primary.toArgb(),
            button = primary.toArgb(),
            buttonText = onPrimary.toArgb(),
        )
    }
