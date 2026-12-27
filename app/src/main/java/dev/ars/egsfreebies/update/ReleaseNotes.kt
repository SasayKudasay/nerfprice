package dev.ars.egsfreebies.update

import java.util.Locale

sealed interface ReleaseNoteBlock {
    data class Heading(val text: String) : ReleaseNoteBlock
    data class Paragraph(val text: String) : ReleaseNoteBlock
    data class Bullet(val text: String) : ReleaseNoteBlock
}

/**
 * Достаёт из Markdown-описания GitHub-релиза раздел «Что нового» и превращает
 * его в простые блоки для отображения в диалоге.
 */
internal object ReleaseNotes {
    private const val MAX_BLOCKS = 40
    private const val MAX_TEXT_LENGTH = 600

    private val topHeading = Regex("""^##\s+(.+?)\s*#*\s*$""")
    private val subHeading = Regex("""^#{3,6}\s+(.+?)\s*#*\s*$""")
    private val singleHeading = Regex("""^#\s+(.+?)\s*#*\s*$""")
    private val bulletLine = Regex("""^\s*(?:[-*•+]|\d+[.)])\s+(.+)$""")
    private val markdownLink = Regex("""\[([^\]]+)]\([^)]+\)""")

    private val changesTitles = listOf(
        "\u0447\u0442\u043e \u043d\u043e\u0432\u043e\u0433\u043e",
        "\u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u044f",
        "\u0441\u043f\u0438\u0441\u043e\u043a \u0438\u0437\u043c\u0435\u043d\u0435\u043d\u0438\u0439",
        "changelog",
        "what's new",
        "whats new",
    )
    private val skipTitles = listOf(
        "\u0444\u0430\u0439\u043b",
        "\u0443\u0441\u0442\u0430\u043d\u043e\u0432\u043a\u0430",
        "\u0441\u043a\u0430\u0447\u0430\u0442\u044c",
        "\u0437\u0430\u0433\u0440\u0443\u0437\u043a\u0430",
        "\u043f\u0440\u043e\u0432\u0435\u0440\u043a\u0430",
        "sha-256",
        "\u043a\u043e\u043d\u0442\u0440\u043e\u043b\u044c\u043d\u0430\u044f \u0441\u0443\u043c\u043c\u0430",
    )

    private data class Section(val title: String?, val lines: List<String>)

    fun parse(body: String): List<ReleaseNoteBlock> {
        if (body.isBlank()) return emptyList()
        val normalized = body.replace("\r\n", "\n").replace('\r', '\n')
        val sections = splitSections(normalized)
        val changes = sections.filter { section ->
            val title = section.title ?: return@filter false
            isChangesTitle(title)
        }
        val chosen = if (changes.isNotEmpty()) {
            changes
        } else {
            sections.filter { section ->
                val title = section.title ?: return@filter true
                val lower = title.lowercase(Locale.ROOT)
                skipTitles.none { lower.contains(it) }
            }
        }
        val blocks = mutableListOf<ReleaseNoteBlock>()
        for (section in chosen) {
            if (changes.isEmpty() && section.title != null) {
                addBlock(blocks, ReleaseNoteBlock.Heading(clean(section.title)))
            }
            parseLines(section.lines, blocks)
            if (blocks.size >= MAX_BLOCKS) break
        }
        return blocks.take(MAX_BLOCKS)
    }

    private fun splitSections(body: String): List<Section> {
        val sections = mutableListOf<Section>()
        var title: String? = null
        var lines = mutableListOf<String>()
        fun flush() {
            if (title != null || lines.any { it.isNotBlank() }) {
                sections += Section(title, lines)
            }
            title = null
            lines = mutableListOf()
        }
        for (raw in body.split('\n')) {
            val line = raw.trimEnd()
            val top = topHeading.matchEntire(line.trim())
            if (top != null) {
                flush()
                title = clean(top.groupValues[1])
                continue
            }
            val single = singleHeading.matchEntire(line.trim())
            if (single != null) {
                flush()
                title = clean(single.groupValues[1])
                continue
            }
            lines += line
        }
        flush()
        return sections
    }

    private fun isChangesTitle(title: String): Boolean {
        val lower = title.lowercase(Locale.ROOT)
        return changesTitles.any { lower.contains(it) }
    }

    private fun parseLines(lines: List<String>, out: MutableList<ReleaseNoteBlock>) {
        val paragraph = StringBuilder()
        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                addBlock(out, ReleaseNoteBlock.Paragraph(paragraph.toString()))
                paragraph.setLength(0)
            }
        }
        for (raw in lines) {
            if (out.size >= MAX_BLOCKS) break
            val line = raw.trim()
            if (line.isEmpty()) {
                flushParagraph()
                continue
            }
            if (line.startsWith("```")) {
                flushParagraph()
                continue
            }
            if (line == "---" || line == "***" || line == "___") {
                flushParagraph()
                continue
            }
            val sub = subHeading.matchEntire(line)
            if (sub != null) {
                flushParagraph()
                addBlock(out, ReleaseNoteBlock.Heading(clean(sub.groupValues[1])))
                continue
            }
            val bullet = bulletLine.matchEntire(line)
            if (bullet != null) {
                flushParagraph()
                addBlock(out, ReleaseNoteBlock.Bullet(clean(bullet.groupValues[1])))
                continue
            }
            val text = line.removePrefix(">").trim()
            if (text.isEmpty()) {
                flushParagraph()
                continue
            }
            if (paragraph.isNotEmpty()) paragraph.append(' ')
            paragraph.append(text)
        }
        flushParagraph()
    }

    private fun addBlock(out: MutableList<ReleaseNoteBlock>, block: ReleaseNoteBlock) {
        val text = when (block) {
            is ReleaseNoteBlock.Heading -> block.text
            is ReleaseNoteBlock.Paragraph -> block.text
            is ReleaseNoteBlock.Bullet -> block.text
        }
        if (text.isNotBlank()) out += block
    }

    private fun clean(raw: String): String {
        val withLinks = markdownLink.replace(raw) { it.groupValues[1] }
        val cleaned = withLinks
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .replace("~~", "")
            .trim()
        if (cleaned.length <= MAX_TEXT_LENGTH) return cleaned
        return cleaned.take(MAX_TEXT_LENGTH - 1).trimEnd() + "…"
    }
}
