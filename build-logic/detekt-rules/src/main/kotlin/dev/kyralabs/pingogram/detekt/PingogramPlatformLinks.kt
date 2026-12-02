package dev.kyralabs.pingogram.detekt

import io.github.detekt.psi.absolutePath
import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtImportDirective
import kotlin.io.path.invariantSeparatorsPathString

/**
 * Reports links that would open through the window's own handler, the platform's, in production code: reading
 * `LocalUriHandler.current`, or building a `LinkAnnotation.Url` (which `Text` opens with it unless given a listener).
 * Compose gives each dialog, sheet and popup window a `LocalUriHandler` of its own, so such a link skips the app's
 * handler there (Pingogram's own links, tracking parameters removed). `core:ui`'s `AppUriHandler.kt` is the one file
 * that may: everything else uses its helpers.
 */
class PingogramPlatformLinks(
    config: Config = Config.empty,
) : Rule(config) {
    override val issue =
        Issue(
            "PingogramPlatformLinks",
            Severity.Defect,
            "Links must open through the app's handler, in every window.",
            Debt.FIVE_MINS,
        )

    override fun visitCondition(root: KtFile): Boolean {
        val path = root.absolutePath().invariantSeparatorsPathString
        return super.visitCondition(root) && PingogramBannedName.isProduction(path) && !path.endsWith(HELPER_FILE)
    }

    override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
        super.visitDotQualifiedExpression(expression)
        val receiver = expression.receiverExpression.text.substringAfterLast('.')
        val selector = expression.selectorExpression
        when {
            receiver == "LocalUriHandler" && selector?.text == "current" -> {
                report(CodeSmell(issue, Entity.from(expression), "`LocalUriHandler.current` $HANDLER_ADVICE"))
            }

            receiver == "LinkAnnotation" && (selector as? KtCallExpression)?.calleeExpression?.text == "Url" -> {
                report(CodeSmell(issue, Entity.from(expression), "`LinkAnnotation.Url(…)` $LINK_ADVICE"))
            }
        }
    }

    override fun visitImportDirective(importDirective: KtImportDirective) {
        super.visitImportDirective(importDirective)
        // Imported on its own, `Url(…)` would no longer say what it builds.
        if (importDirective.importedFqName?.asString() == LINK_URL) {
            report(CodeSmell(issue, Entity.from(importDirective), "`$LINK_URL`, imported, $LINK_ADVICE"))
        }
    }

    private companion object {
        const val HELPER_FILE = "core/ui/src/main/kotlin/dev/kyralabs/pingogram/core/ui/link/AppUriHandler.kt"
        const val LINK_URL = "androidx.compose.ui.text.LinkAnnotation.Url"
        const val HANDLER_ADVICE =
            "is the window's handler, the platform's in a dialog, sheet or popup: use core:ui's rememberAppUriHandler()."
        const val LINK_ADVICE =
            "opens with the window's handler unless given a listener: use core:ui's appLink(url, styles, " +
                "rememberAppLinkListener())."
    }
}
