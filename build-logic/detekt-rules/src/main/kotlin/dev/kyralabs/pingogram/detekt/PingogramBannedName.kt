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
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtImportDirective
import org.jetbrains.kotlin.psi.KtPackageDirective
import org.jetbrains.kotlin.psi.KtSimpleNameExpression
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType
import kotlin.io.path.invariantSeparatorsPathString

/**
 * Reports a name banned from production sources (every module's `src/<source set>/` but its test source sets), where
 * the project's rules ban it by discipline only. Like [PingogramHardcodedToken] it matches by name, so a call is
 * reported however it is imported; an import that renames it is reported itself, as its uses no longer say the name.
 * With [callsOnly], only calls of the name are, not other references to it.
 */
abstract class PingogramBannedName(
    config: Config,
    id: String,
    private val banned: String,
    private val reason: String,
    private val callsOnly: Boolean,
) : Rule(config) {
    override val issue = Issue(id, Severity.Defect, "`$banned` is banned from production code.", Debt.FIVE_MINS)

    override fun visitCondition(root: KtFile): Boolean =
        super.visitCondition(root) &&
            isProduction(root.absolutePath().invariantSeparatorsPathString)

    override fun visitImportDirective(importDirective: KtImportDirective) {
        super.visitImportDirective(importDirective)
        val renamed = importDirective.aliasName != null
        if (renamed && importDirective.importedFqName?.shortName()?.asString() == banned) {
            report(CodeSmell(issue, Entity.from(importDirective), "`$banned`, renamed by its import, $reason"))
        }
    }

    override fun visitSimpleNameExpression(expression: KtSimpleNameExpression) {
        super.visitSimpleNameExpression(expression)
        if (expression.getReferencedName() != banned) return
        val isDirective =
            expression.getStrictParentOfType<KtImportDirective>() != null ||
                expression.getStrictParentOfType<KtPackageDirective>() != null
        val isCall = (expression.parent as? KtCallExpression)?.calleeExpression == expression
        if (isDirective || (callsOnly && !isCall)) return
        report(CodeSmell(issue, Entity.from(expression), "`$banned` $reason"))
    }

    internal companion object {
        /** A module's `src/<source set>/kotlin/` (or `java/`): the source set is the folder after `src`. */
        private val SOURCE_SET = Regex("""(?:^|/)src/([^/]+)/(?:kotlin|java)/""")

        /**
         * Whether [path] is in a production source set: the one of its last `src/<source set>/kotlin/`, nearest the
         * file, so the folders the project itself sits in never count; not a test one (`test`, `androidTest`,
         * `testFoss`…).
         */
        internal fun isProduction(path: String): Boolean {
            val sourceSet =
                SOURCE_SET
                    .findAll(path)
                    .lastOrNull()
                    ?.groupValues
                    ?.get(1) ?: return false
            return !sourceSet.contains("test", ignoreCase = true)
        }
    }
}
