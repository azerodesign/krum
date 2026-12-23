package com.azerostudio.krum

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Krum v1.9.0 — renderer markdown native buat pesan agent.
 * Tanpa library baru: parser block per baris + parser inline rekursif
 * kecil, aman buat teks partial/streaming (fence belum tertutup tetap
 * tampil sebagai code block, delimiter belum lengkap tampil literal,
 * tabel hanya jadi tabel kalau header+separator valid). HTML tidak
 * dieksekusi, link hanya http/https/mailto yang tappable.
 */

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Para(val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class ListBlock(val items: List<MdItem>) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object Rule : MdBlock
}

data class MdItem(val indent: Int, val marker: String, val checked: Boolean?, val text: String)

private val HEADING_RE = Regex("^(#{1,6})\\s+(.*)$")
private val LIST_RE = Regex("^(\\s*)(?:([-*+])|(\\d{1,3})[.)])\\s+(.*)$")
private val FENCE_RE = Regex("^\\s*(```+|~~~+)\\s*([A-Za-z0-9_+.#-]*)\\s*$")
private val RULE_RE = Regex("^\\s*([-*_])(\\s*\\1){2,}\\s*$")
private val TABLE_SEP_RE = Regex("^\\|?[\\s:|-]+\\|?$")

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|")
        .split("|").map { it.trim() }

fun parseMarkdown(src: String): List<MdBlock> {
    val lines = src.replace("\r\n", "\n").replace('\r', '\n').split("\n")
    val out = mutableListOf<MdBlock>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        if (trimmed.isEmpty()) { i++; continue }

        val fence = FENCE_RE.find(line)
        if (fence != null) {
            val marker = fence.groupValues[1]
            val lang = fence.groupValues[2]
            val body = mutableListOf<String>()
            i++
            while (i < lines.size) {
                val close = FENCE_RE.find(lines[i])
                if (close != null && close.groupValues[1][0] == marker[0] &&
                    close.groupValues[2].isEmpty()
                ) { i++; break }
                body.add(lines[i]); i++
            }
            // Fence belum tertutup (streaming): tetap code block.
            out.add(MdBlock.Code(lang, body.joinToString("\n").trimEnd('\n')))
            continue
        }

        val heading = HEADING_RE.find(trimmed)
        if (heading != null) {
            out.add(MdBlock.Heading(heading.groupValues[1].length, heading.groupValues[2].trim()))
            i++; continue
        }
        if (RULE_RE.matches(trimmed) && !trimmed.contains("|")) {
            out.add(MdBlock.Rule); i++; continue
        }
        if (trimmed.startsWith(">")) {
            val q = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                q.add(lines[i].trim().removePrefix(">").trim()); i++
            }
            out.add(MdBlock.Quote(q.joinToString("\n")))
            continue
        }
        // Tabel: header berisi | dan baris berikut separator ---|---
        if (trimmed.contains("|") && i + 1 < lines.size &&
            TABLE_SEP_RE.matches(lines[i + 1].trim()) &&
            lines[i + 1].contains("-")
        ) {
            val headers = splitTableRow(trimmed)
            val sepCells = splitTableRow(lines[i + 1].trim())
            if (sepCells.all { it.matches(Regex(":?-{2,}:?")) } && headers.size >= 2) {
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().contains("|") &&
                    lines[i].trim().isNotEmpty()
                ) {
                    val cells = splitTableRow(lines[i].trim())
                    rows.add(List(headers.size) { idx -> cells.getOrElse(idx) { "" } })
                    i++
                }
                out.add(MdBlock.Table(headers, rows))
                continue
            }
        }
        if (LIST_RE.matches(line)) {
            val items = mutableListOf<MdItem>()
            while (i < lines.size) {
                val m = LIST_RE.find(lines[i]) ?: break
                val indent = m.groupValues[1].replace("\t", "  ").length / 2
                val ordered = m.groupValues[3]
                var text = m.groupValues[4].trim()
                var checked: Boolean? = null
                val cb = Regex("^\\[([ xX])\\]\\s+(.*)$").find(text)
                if (cb != null) {
                    checked = cb.groupValues[1].lowercase() == "x"
                    text = cb.groupValues[2]
                }
                items.add(
                    MdItem(
                        indent.coerceAtMost(3),
                        if (ordered.isNotEmpty()) "$ordered." else "•",
                        checked, text,
                    ),
                )
                i++
                // Baris lanjutan menjorok milik item terakhir.
                while (i < lines.size && lines[i].isNotBlank() &&
                    (lines[i].startsWith("  ") || lines[i].startsWith("\t")) &&
                    !LIST_RE.matches(lines[i])
                ) {
                    val last = items.last()
                    items[items.lastIndex] = last.copy(text = last.text + " " + lines[i].trim())
                    i++
                }
            }
            out.add(MdBlock.ListBlock(items))
            continue
        }
        // Paragraf: gabung baris sampai kosong / block lain mulai.
        val para = mutableListOf(trimmed)
        i++
        while (i < lines.size) {
            val next = lines[i]
            val nt = next.trim()
            if (nt.isEmpty() || HEADING_RE.matches(nt) || FENCE_RE.matches(next) ||
                nt.startsWith(">") || LIST_RE.matches(next) ||
                (RULE_RE.matches(nt) && !nt.contains("|"))
            ) break
            // Baris tabel yang valid menghentikan paragraf.
            if (nt.contains("|") && i + 1 < lines.size &&
                TABLE_SEP_RE.matches(lines[i + 1].trim()) && lines[i + 1].contains("-")
            ) break
            para.add(nt); i++
        }
        out.add(MdBlock.Para(para.joinToString("\n")))
    }
    return out
}

private val MENTION_INLINE_RE =
    Regex("(?<![A-Za-z0-9_])@(Muse|jcode|opencode|kumi|tim|semua)\\b", RegexOption.IGNORE_CASE)
private val BARE_URL_RE = Regex("https?://[^\\s<>()\\[\\]\"']+")

/** Inline: `code`, **bold**, *italic*, ~~coret~~, [label](url), URL polos, @mention. */
fun mdInline(text: String): AnnotatedString = buildAnnotatedString {
    appendInline(text, 0)
}

private fun AnnotatedString.Builder.appendInline(text: String, depth: Int) {
    if (depth > 4) { append(text); return }
    var i = 0
    while (i < text.length) {
        val rest = text.substring(i)
        when {
            rest.startsWith("`") && !rest.startsWith("```") -> {
                val end = text.indexOf('`', i + 1)
                if (end > i + 1) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace, fontSize = 12.5.sp,
                            color = Accent, background = Surface3,
                        ),
                    )
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else { append('`'); i++ }
            }
            rest.startsWith("**") || rest.startsWith("__") -> {
                val delim = rest.substring(0, 2)
                val end = text.indexOf(delim, i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Fg))
                    appendInline(text.substring(i + 2, end), depth + 1)
                    pop()
                    i = end + 2
                } else { append(delim); i += 2 }
            }
            rest.startsWith("~~") -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = Muted))
                    appendInline(text.substring(i + 2, end), depth + 1)
                    pop()
                    i = end + 2
                } else { append("~~"); i += 2 }
            }
            rest.startsWith("*") || (rest.startsWith("_") &&
                (i == 0 || !text[i - 1].isLetterOrDigit())) -> {
                val delim = rest[0]
                val end = text.indexOf(delim, i + 1)
                val inner = if (end > i + 1) text.substring(i + 1, end) else ""
                if (end > i + 1 && inner.isNotBlank() && !inner.contains("\n") &&
                    (delim != '_' || end + 1 >= text.length || !text[end + 1].isLetterOrDigit())
                ) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    appendInline(inner, depth + 1)
                    pop()
                    i = end + 1
                } else { append(delim); i++ }
            }
            rest.startsWith("[") -> {
                val closeLabel = text.indexOf("](", i + 1)
                val closeUrl = if (closeLabel > i) text.indexOf(')', closeLabel + 2) else -1
                if (closeLabel > i && closeUrl > closeLabel + 2) {
                    val label = text.substring(i + 1, closeLabel)
                    val url = text.substring(closeLabel + 2, closeUrl).trim()
                    if (url.startsWith("https://") || url.startsWith("http://") ||
                        url.startsWith("mailto:")
                    ) {
                        pushLink(
                            LinkAnnotation.Url(
                                url,
                                TextLinkStyles(
                                    SpanStyle(
                                        color = EmberLight,
                                        textDecoration = TextDecoration.Underline,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                ),
                            ),
                        )
                        appendInline(label, depth + 1)
                        pop()
                    } else {
                        appendInline(label, depth + 1)
                    }
                    i = closeUrl + 1
                } else { append('['); i++ }
            }
            rest.startsWith("http://") || rest.startsWith("https://") -> {
                val m = BARE_URL_RE.find(rest)
                if (m != null && m.range.first == 0) {
                    var url = m.value
                    // Tanda baca akhir kalimat bukan bagian URL.
                    while (url.isNotEmpty() && url.last() in ".,;:!?") url = url.dropLast(1)
                    pushLink(
                        LinkAnnotation.Url(
                            url,
                            TextLinkStyles(
                                SpanStyle(
                                    color = EmberLight,
                                    textDecoration = TextDecoration.Underline,
                                ),
                            ),
                        ),
                    )
                    append(url)
                    pop()
                    i += url.length
                } else { append(text[i]); i++ }
            }
            rest.startsWith("@") -> {
                val m = MENTION_INLINE_RE.find(rest)
                if (m != null && m.range.first == 0) {
                    pushStyle(
                        SpanStyle(
                            color = EmberLight, background = Ember.copy(alpha = 0.22f),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    append(m.value)
                    pop()
                    i += m.value.length
                } else { append('@'); i++ }
            }
            else -> { append(text[i]); i++ }
        }
    }
}

@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier, baseSize: Int = 14) {
    val blocks = remember(text) { parseMarkdown(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (block in blocks) {
            when (block) {
                is MdBlock.Heading -> Text(
                    mdInline(block.text),
                    color = Fg,
                    fontSize = when (block.level) { 1 -> 19f; 2 -> 16.5f; 3 -> 15f; else -> 14f }.sp,
                    lineHeight = when (block.level) { 1 -> 24f; 2 -> 21f; else -> 19f }.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = if (block.level <= 2) 3.dp else 1.dp),
                )
                is MdBlock.Para -> Text(
                    mdInline(block.text), color = Fg,
                    fontSize = baseSize.sp, lineHeight = (baseSize + 6).sp,
                )
                is MdBlock.Quote -> Row(
                    Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                ) {
                    Box(
                        Modifier.width(3.dp).fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(Ember.copy(alpha = 0.55f)),
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        mdInline(block.text), color = Muted,
                        fontSize = baseSize.sp, lineHeight = (baseSize + 6).sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.weight(1f),
                    )
                }
                is MdBlock.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (item in block.items) {
                        Row(Modifier.padding(start = (item.indent * 16).dp)) {
                            if (item.checked != null) {
                                Box(
                                    Modifier.size(16.dp).clip(RoundedCornerShape(5.dp))
                                        .background(
                                            if (item.checked) Green.copy(alpha = 0.22f)
                                            else Surface3,
                                        )
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (item.checked) Icon(
                                        painterResource(R.drawable.ic_check), "Selesai",
                                        tint = Green, modifier = Modifier.size(11.dp),
                                    )
                                }
                                Spacer(Modifier.width(7.dp))
                            } else {
                                Text(
                                    item.marker,
                                    color = if (item.marker == "•") EmberLight else Accent,
                                    fontSize = baseSize.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.widthIn(min = 18.dp),
                                )
                            }
                            Text(
                                mdInline(item.text),
                                color = if (item.checked == true) Muted else Fg,
                                fontSize = baseSize.sp, lineHeight = (baseSize + 6).sp,
                                textDecoration = if (item.checked == true)
                                    TextDecoration.LineThrough else null,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                is MdBlock.Code -> MdCodeBlock(block)
                is MdBlock.Table -> MdTable(block)
                is MdBlock.Rule -> HorizontalDivider(color = Border, thickness = 1.dp)
            }
        }
    }
}

@Composable
private fun MdCodeBlock(block: MdBlock.Code) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(block.code) { mutableStateOf(false) }
    Surface(
        color = Bg, shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().background(Surface2)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.ic_code), null,
                    tint = Faint, modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    block.lang.ifBlank { "code" }.lowercase(),
                    color = Faint, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp))
                        .clickable {
                            clipboard.setText(AnnotatedString(block.code))
                            copied = true
                        }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painterResource(if (copied) R.drawable.ic_check else R.drawable.ic_copy),
                        "Salin kode", tint = if (copied) Green else Muted,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (copied) "Kesalin" else "Salin",
                        color = if (copied) Green else Muted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            SelectionContainer {
                Text(
                    block.code, color = Color(0xFFE8DCC8),
                    fontSize = 12.sp, lineHeight = 17.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun MdTable(block: MdBlock.Table) {
    Surface(
        color = Surface1, shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            Row(Modifier.background(Surface3)) {
                for (h in block.headers) {
                    Text(
                        mdInline(h), color = Fg, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, lineHeight = 16.sp,
                        modifier = Modifier.widthIn(min = 92.dp, max = 190.dp)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
            block.rows.forEachIndexed { idx, row ->
                HorizontalDivider(color = Border.copy(alpha = 0.6f), thickness = 1.dp)
                Row(
                    Modifier.background(
                        if (idx % 2 == 1) Surface2.copy(alpha = 0.55f) else Color.Transparent,
                    ),
                ) {
                    for (cell in row) {
                        Text(
                            mdInline(cell), color = Muted, fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.widthIn(min = 92.dp, max = 190.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
