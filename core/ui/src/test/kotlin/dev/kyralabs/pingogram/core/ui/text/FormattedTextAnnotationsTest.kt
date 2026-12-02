package dev.kyralabs.pingogram.core.ui.text

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.domain.model.TextEntity
import dev.kyralabs.pingogram.core.domain.model.TextEntityType
import dev.kyralabs.pingogram.core.ui.link.LinksNotTapped
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** [toAnnotatedString]: every entity type, UTF-16 offsets, nesting, and entities that do not fit the text. */
class FormattedTextAnnotationsTest {
    private val styles =
        FormattedTextStyles(
            linkColor = Color.Blue,
            mentionColor = Color.Magenta,
            codeBackground = Color.LightGray,
            spoilerColor = Color.DarkGray,
            quoteColor = Color.Gray,
            boldWeight = FontWeight.SemiBold,
        )

    // Styles

    @Test
    fun `text without entities stays plain`() {
        val annotated =
            FormattedText(
                "Hello",
                emptyList<TextEntity>().toImmutableList(),
            ).toAnnotatedString(styles, onLinkClick = LinksNotTapped)

        assertEquals(AnnotatedString("Hello"), annotated)
    }

    @Test
    fun `bold uses the emphasized weight of the style`() {
        val annotated = annotate("a bold word", "bold" to TextEntityType.Bold)

        assertEquals(listOf(Styled("bold", SpanStyle(fontWeight = FontWeight.SemiBold))), annotated.styled())
    }

    @Test
    fun `italic is a true italic`() {
        val annotated = annotate("an italic word", "italic" to TextEntityType.Italic)

        assertEquals(listOf(Styled("italic", SpanStyle(fontStyle = FontStyle.Italic))), annotated.styled())
    }

    @Test
    fun `underline and strikethrough decorate`() {
        val annotated =
            annotate(
                "under and struck",
                "under" to TextEntityType.Underline,
                "struck" to TextEntityType.Strikethrough,
            )

        assertEquals(
            listOf(
                Styled("under", SpanStyle(textDecoration = TextDecoration.Underline)),
                Styled("struck", SpanStyle(textDecoration = TextDecoration.LineThrough)),
            ),
            annotated.styled(),
        )
    }

    @Test
    fun `underline nested in strikethrough combines both decorations`() {
        val text = "one two three"
        val annotated =
            annotate(
                text,
                entity(text, "one two three", TextEntityType.Strikethrough),
                entity(text, "two", TextEntityType.Underline),
            )

        val both = TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
        assertEquals(
            listOf(
                Styled("one ", SpanStyle(textDecoration = TextDecoration.LineThrough)),
                Styled("two", SpanStyle(textDecoration = both)),
                Styled(" three", SpanStyle(textDecoration = TextDecoration.LineThrough)),
            ),
            annotated.styled(),
        )
    }

    @Test
    fun `code, pre and pre-code are monospace on the code background`() {
        val annotated =
            annotate(
                "code pre kotlin",
                "code" to TextEntityType.Code,
                "pre" to TextEntityType.Pre,
                "kotlin" to TextEntityType.PreCode("kotlin"),
            )

        val monospace = SpanStyle(fontFamily = FontFamily.Monospace, background = Color.LightGray)
        assertEquals(
            listOf(Styled("code", monospace), Styled("pre", monospace), Styled("kotlin", monospace)),
            annotated.styled(),
        )
    }

    @Test
    fun `text that draws its blocks marks code and pre instead of giving them a background`() {
        val text = "code pre kotlin"
        val annotated =
            FormattedText(
                text,
                listOf(
                    entity(text, "code", TextEntityType.Code),
                    entity(text, "pre", TextEntityType.Pre),
                    entity(text, "kotlin", TextEntityType.PreCode("kotlin")),
                ).toImmutableList(),
            ).toAnnotatedString(styles, drawsBlocks = true, onLinkClick = LinksNotTapped)

        val monospace = SpanStyle(fontFamily = FontFamily.Monospace)
        assertEquals(
            listOf(Styled("code", monospace), Styled("pre", monospace), Styled("kotlin", monospace)),
            annotated.styled(),
        )
        assertEquals(
            listOf("code" to TextBlock.CODE, "pre" to TextBlock.PRE, "kotlin" to TextBlock.PRE),
            annotated.blocks(),
        )
        assertTrue(annotated.hasTextBlocks())
    }

    @Test
    fun `block quotes are italic in the quote color`() {
        val annotated =
            annotate(
                "quote expandable",
                "quote" to TextEntityType.BlockQuote,
                "expandable" to TextEntityType.ExpandableBlockQuote,
            )

        val quote = SpanStyle(fontStyle = FontStyle.Italic, color = Color.Gray)
        assertEquals(listOf(Styled("quote", quote), Styled("expandable", quote)), annotated.styled())
    }

    @Test
    fun `mentions, hashtags, cashtags, bot commands and media timestamps are colored`() {
        val annotated =
            annotate(
                "@ada Ada #tag \$USD /start 1:02",
                "@ada" to TextEntityType.Mention,
                "Ada" to TextEntityType.MentionName(userId = 7),
                "#tag" to TextEntityType.Hashtag,
                "\$USD" to TextEntityType.Cashtag,
                "/start" to TextEntityType.BotCommand,
                "1:02" to TextEntityType.MediaTimestamp(seconds = 62),
            )

        val mention = SpanStyle(color = Color.Magenta)
        assertEquals(
            listOf("@ada", "Ada", "#tag", "\$USD", "/start", "1:02").map { Styled(it, mention) },
            annotated.styled(),
        )
        assertTrue(annotated.links().isEmpty())
    }

    @Test
    fun `with a mention listener, mentions and mention names open who they name`() {
        val listener = LinkInteractionListener {}
        val text = "@ada and Grace"
        val annotated =
            FormattedText(
                text,
                listOf(
                    entity(text, "@ada", TextEntityType.Mention),
                    entity(text, "Grace", TextEntityType.MentionName(userId = 7)),
                ).toImmutableList(),
            ).toAnnotatedString(styles, onMentionClick = listener, onLinkClick = LinksNotTapped)

        val links = annotated.links()
        assertEquals(listOf("@ada", "Grace"), links.map { it.first })
        assertEquals(
            listOf(MentionTarget.Username("ada"), MentionTarget.User(7)),
            links.map { mentionTarget(it.second) },
        )
        assertTrue(links.all { (it.second as LinkAnnotation.Clickable).linkInteractionListener === listener })
        assertEquals(
            SpanStyle(color = Color.Magenta),
            links
                .first()
                .second.styles
                ?.style,
        )
    }

    @Test
    fun `other links name nobody`() {
        assertEquals(null, mentionTarget(LinkAnnotation.Url("https://example.org")))
        assertEquals(null, mentionTarget(LinkAnnotation.Clickable(SPOILER_TAG) {}))
    }

    @Test
    fun `custom emoji, bank cards and unknown entities show the text as it is`() {
        val annotated =
            annotate(
                "😀 at 4111 x",
                "😀" to TextEntityType.CustomEmoji(customEmojiId = 1),
                "4111" to TextEntityType.BankCardNumber,
                "x" to TextEntityType.Unknown,
            )

        assertEquals("😀 at 4111 x", annotated.text)
        assertTrue(annotated.spanStyles.isEmpty())
        assertTrue(annotated.links().isEmpty())
    }

    @Test
    fun `with a listener, each custom emoji is a link that names it, without a style of its own`() {
        val listener = LinkInteractionListener {}
        val text = "😀 and 🎉"
        val annotated =
            FormattedText(
                text,
                listOf(
                    entity(text, "😀", TextEntityType.CustomEmoji(customEmojiId = 11)),
                    entity(text, "🎉", TextEntityType.CustomEmoji(customEmojiId = 12)),
                ).toImmutableList(),
            ).toAnnotatedString(styles, onCustomEmojiClick = listener, onLinkClick = LinksNotTapped)

        val links = annotated.links()
        assertEquals(listOf("😀", "🎉"), links.map { it.first })
        assertEquals(listOf<Long?>(11, 12), links.map { customEmojiIdOf(it.second) })
        assertTrue(links.all { (it.second as LinkAnnotation.Clickable).linkInteractionListener === listener })
        assertTrue(links.all { it.second.styles == null })
    }

    @Test
    fun `a custom emoji in a link, a mention or a hidden spoiler opens only what holds it`() {
        val listener = LinkInteractionListener {}
        val text = "😀 here, 🎉 there, 🤫 hidden"
        val annotated =
            FormattedText(
                text,
                listOf(
                    entity(text, "😀 here", TextEntityType.TextUrl("https://example.org")),
                    entity(text, "😀", TextEntityType.CustomEmoji(customEmojiId = 1)),
                    entity(text, "🎉 there", TextEntityType.MentionName(userId = 7)),
                    entity(text, "🎉", TextEntityType.CustomEmoji(customEmojiId = 2)),
                    entity(text, "🤫 hidden", TextEntityType.Spoiler),
                    entity(text, "🤫", TextEntityType.CustomEmoji(customEmojiId = 3)),
                ).toImmutableList(),
            ).toAnnotatedString(styles, onCustomEmojiClick = listener, onLinkClick = LinksNotTapped)

        assertTrue(annotated.links().none { customEmojiIdOf(it.second) != null })
    }

    @Test
    fun `an emoji-only text links its custom emoji only with a listener`() {
        val text = FormattedText("😀", persistentListOf(TextEntity(0, 2, TextEntityType.CustomEmoji(5))))

        assertTrue(text.customEmojiText().links().isEmpty())
        val links = text.customEmojiText(LinkInteractionListener {}).links()
        assertEquals(listOf<Long?>(5), links.map { customEmojiIdOf(it.second) })
    }

    @Test
    fun `other links name no custom emoji`() {
        assertEquals(null, customEmojiIdOf(LinkAnnotation.Url("https://example.org")))
        assertEquals(null, customEmojiIdOf(LinkAnnotation.Clickable(SPOILER_TAG) {}))
    }

    @Test
    fun `a date is a link in the mention style that names its moment`() {
        val listener = LinkInteractionListener {}
        val text = "Meet Sunday 6 PM"
        val annotated =
            FormattedText(
                text,
                listOf(entity(text, "Sunday 6 PM", TextEntityType.DateTime(1_796_580_000, format = null)))
                    .toImmutableList(),
            ).toAnnotatedString(styles, onMentionClick = listener, onLinkClick = LinksNotTapped)

        val links = annotated.links()
        assertEquals(listOf("Sunday 6 PM"), links.map { it.first })
        assertEquals(1_796_580_000L, dateTimeOf(links.single().second))
        assertEquals(null, mentionTarget(links.single().second))
        assertEquals(listOf(Styled("Sunday 6 PM", SpanStyle(color = Color.Magenta))), annotated.styled())
    }

    @Test
    fun `a date is no link without a listener, and other links name no moment`() {
        val annotated = annotate("at 5", "5" to TextEntityType.DateTime(unixTime = 0, format = null))

        assertTrue(annotated.links().isEmpty())
        assertEquals(null, dateTimeOf(LinkAnnotation.Url("https://example.org")))
        assertEquals(null, dateTimeOf(LinkAnnotation.Clickable("mention:ada") {}))
    }

    @Test
    fun `a custom emoji keeps its emoji, marked with its id for its picture`() {
        val annotated = annotate("Hi 😀", "😀" to TextEntityType.CustomEmoji(customEmojiId = 42))

        assertEquals("Hi 😀", annotated.text)
        val marks = annotated.getStringAnnotations(CUSTOM_EMOJI_TAG, 0, annotated.length)
        assertEquals(listOf(Triple("42", 3, 5)), marks.map { Triple(it.item, it.start, it.end) })
        assertTrue(annotated.hasCustomEmoji())
    }

    // Links

    @Test
    fun `a URL gets https when it has no scheme, and keeps the one it has`() {
        val annotated =
            annotate(
                "example.org and http://example.com/a",
                "example.org" to TextEntityType.Url,
                "http://example.com/a" to TextEntityType.Url,
            )

        assertEquals(
            listOf("example.org" to "https://example.org", "http://example.com/a" to "http://example.com/a"),
            annotated.links().map { (part, link) -> part to (link as LinkAnnotation.Url).url },
        )
    }

    @Test
    fun `text URLs, email addresses and phone numbers open what they stand for`() {
        val annotated =
            annotate(
                "docs ada@example.org +1 555-0100",
                "docs" to TextEntityType.TextUrl("tg://resolve?domain=docs"),
                "ada@example.org" to TextEntityType.EmailAddress,
                "+1 555-0100" to TextEntityType.PhoneNumber,
            )

        assertEquals(
            listOf("tg://resolve?domain=docs", "mailto:ada@example.org", "tel:+15550100"),
            annotated.links().map { (_, link) -> (link as LinkAnnotation.Url).url },
        )
    }

    @Test
    fun `links are underlined in the link color and use the given listener`() {
        val listener = LinkInteractionListener {}
        val text = "see example.org"

        val link =
            FormattedText(text, listOf(entity(text, "example.org", TextEntityType.Url)).toImmutableList())
                .toAnnotatedString(styles, onLinkClick = listener)
                .links()
                .single()
                .second as LinkAnnotation.Url

        assertEquals(SpanStyle(color = Color.Blue, textDecoration = TextDecoration.Underline), link.styles?.style)
        assertSame(listener, link.linkInteractionListener)
    }

    // Spoilers

    @Test
    fun `a hidden spoiler is a block of the spoiler color that reveals on tap`() {
        val onSpoilerClick = LinkInteractionListener {}

        val annotated = annotate("the end: secret", "secret" to TextEntityType.Spoiler, onSpoilerClick = onSpoilerClick)

        assertEquals(
            listOf(Styled("secret", SpanStyle(color = Color.DarkGray, background = Color.DarkGray))),
            annotated.styled(),
        )
        val (part, link) = annotated.links().single()
        assertEquals("secret", part)
        assertEquals(SPOILER_TAG, (link as LinkAnnotation.Clickable).tag)
        assertSame(onSpoilerClick, link.linkInteractionListener)
        // The link keeps the text hidden, instead of the default link look.
        assertEquals(SpanStyle(color = Color.DarkGray, background = Color.DarkGray), link.styles?.style)
    }

    @Test
    fun `a hidden spoiler covers the styles inside it, and its links stay inert`() {
        val text = "secret link"
        val annotated =
            annotate(
                text,
                entity(text, "secret link", TextEntityType.Spoiler),
                entity(text, "link", TextEntityType.TextUrl("https://example.org")),
                entity(text, "secret", TextEntityType.Bold),
            )

        assertEquals(
            SpanStyle(color = Color.DarkGray, background = Color.DarkGray),
            annotated.spanStyles.last().item,
        )
        assertTrue(annotated.links().none { it.second is LinkAnnotation.Url })
    }

    @Test
    fun `a revealed spoiler shows its text and links`() {
        val text = "secret link"
        val annotated =
            FormattedText(
                text,
                listOf(
                    entity(text, "secret link", TextEntityType.Spoiler),
                    entity(text, "link", TextEntityType.TextUrl("https://example.org")),
                ).toImmutableList(),
            ).toAnnotatedString(styles, spoilersRevealed = true, onLinkClick = LinksNotTapped)

        assertTrue(annotated.spanStyles.isEmpty())
        assertEquals(listOf("link"), annotated.links().map { it.first })
    }

    @Test
    fun `text that draws its blocks hides a spoiler as transparent text over a marked block`() {
        val text = "a secret"
        val annotated =
            FormattedText(text, listOf(entity(text, "secret", TextEntityType.Spoiler)).toImmutableList())
                .toAnnotatedString(styles, drawsBlocks = true, onLinkClick = LinksNotTapped)

        assertEquals(listOf(Styled("secret", SpanStyle(color = Color.Transparent))), annotated.styled())
        assertEquals(listOf("secret" to TextBlock.SPOILER), annotated.blocks())
    }

    @Test
    fun `a revealed spoiler draws no block`() {
        val text = "a secret"
        val annotated =
            FormattedText(text, listOf(entity(text, "secret", TextEntityType.Spoiler)).toImmutableList())
                .toAnnotatedString(styles, spoilersRevealed = true, drawsBlocks = true, onLinkClick = LinksNotTapped)

        assertEquals(emptyList<Pair<String, String>>(), annotated.blocks())
        assertFalse(annotated.hasTextBlocks())
    }

    // Offsets

    @Test
    fun `offsets count UTF-16 code units, so emoji before an entity take two`() {
        val text = "👋🏽 hi, bold"
        // 👋🏽 is a surrogate pair plus a modifier pair: four code units.
        val annotated = annotate(text, TextEntity(offset = 9, length = 4, type = TextEntityType.Bold))

        assertEquals(listOf(Styled("bold", SpanStyle(fontWeight = FontWeight.SemiBold))), annotated.styled())
    }

    @Test
    fun `an entity over an emoji covers its whole surrogate pair`() {
        val text = "a 😀 b"
        val annotated = annotate(text, TextEntity(offset = 2, length = 2, type = TextEntityType.Italic))

        assertEquals(listOf(Styled("😀", SpanStyle(fontStyle = FontStyle.Italic))), annotated.styled())
    }

    @Test
    fun `nested entities keep both, bold inside a link`() {
        val text = "read the docs"
        val annotated =
            annotate(
                text,
                entity(text, "the docs", TextEntityType.TextUrl("https://example.org")),
                entity(text, "docs", TextEntityType.Bold),
            )

        assertEquals(listOf(Styled("docs", SpanStyle(fontWeight = FontWeight.SemiBold))), annotated.styled())
        assertEquals(listOf("the docs"), annotated.links().map { it.first })
    }

    @Test
    fun `partly overlapping entities apply where they are`() {
        val text = "abcdef"
        val annotated =
            annotate(
                text,
                TextEntity(offset = 0, length = 4, type = TextEntityType.Bold),
                TextEntity(offset = 2, length = 4, type = TextEntityType.Italic),
            )

        assertEquals(
            listOf(
                Styled("abcd", SpanStyle(fontWeight = FontWeight.SemiBold)),
                Styled("cdef", SpanStyle(fontStyle = FontStyle.Italic)),
            ),
            annotated.styled(),
        )
    }

    @Test
    fun `entities past the end of the text are cut there, and empty ones dropped`() {
        val annotated =
            annotate(
                "short",
                TextEntity(offset = 2, length = 100, type = TextEntityType.Bold),
                TextEntity(offset = 10, length = 3, type = TextEntityType.Italic),
                TextEntity(offset = -2, length = 3, type = TextEntityType.Code),
                TextEntity(offset = 1, length = 0, type = TextEntityType.Underline),
            )

        assertEquals(
            listOf(
                Styled("ort", SpanStyle(fontWeight = FontWeight.SemiBold)),
                Styled("s", SpanStyle(fontFamily = FontFamily.Monospace, background = Color.LightGray)),
            ),
            annotated.styled(),
        )
    }

    private fun annotate(
        text: String,
        vararg parts: Pair<String, TextEntityType>,
        onSpoilerClick: LinkInteractionListener? = null,
    ): AnnotatedString =
        FormattedText(text, parts.map { (part, type) -> entity(text, part, type) }.toImmutableList())
            .toAnnotatedString(styles, onSpoilerClick = onSpoilerClick, onLinkClick = LinksNotTapped)

    private fun annotate(
        text: String,
        vararg entities: TextEntity,
    ): AnnotatedString =
        FormattedText(text, entities.toList().toImmutableList()).toAnnotatedString(styles, onLinkClick = LinksNotTapped)

    /** The entity over the first occurrence of [part] in [text]. */
    private fun entity(
        text: String,
        part: String,
        type: TextEntityType,
    ) = TextEntity(text.indexOf(part).also { check(it >= 0) { "No $part in $text" } }, part.length, type)

    /** A span: the part of the text it covers, and its style. */
    private data class Styled(
        val part: String,
        val style: SpanStyle,
    )

    private fun AnnotatedString.styled(): List<Styled> =
        spanStyles.map {
            Styled(text.substring(it.start, it.end), it.item)
        }

    private fun AnnotatedString.blocks(): List<Pair<String, String>> =
        getStringAnnotations(TEXT_BLOCK_TAG, 0, length).map { text.substring(it.start, it.end) to it.item }

    private fun AnnotatedString.links(): List<Pair<String, LinkAnnotation>> =
        getLinkAnnotations(0, length).map { text.substring(it.start, it.end) to it.item }
}
