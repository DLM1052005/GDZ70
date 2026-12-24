package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AlgebraViolet
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.GeometryEmerald
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

enum class SyntaxRole(val label: String, val color: Color) {
    SUBJECT("Подлежащее", CyanGlow),
    PREDICATE("Сказуемое", GeometryEmerald),
    ATTRIBUTE("Определение", IndigoAura),
    OBJECT("Дополнение", GoldCoin),
    ADVERBIAL("Обстоятельство", Color(0xFFFB923C)),
    NONE("", TextSecondary);

    companion object {
        fun fromRaw(raw: String): SyntaxRole {
            val s = raw.trim().lowercase()
            return when {
                s.contains("подлеж") || s == "subject" || s == "— " || s == "—" -> SUBJECT
                s.contains("сказуем") || s == "predicate" || s == "=" -> PREDICATE
                s.contains("определ") || s == "attribute" || s.contains("~") -> ATTRIBUTE
                s.contains("дополн") || s == "object" || s.contains("--") -> OBJECT
                s.contains("обстоят") || s == "adverbial" || s.contains("-.") -> ADVERBIAL
                else -> NONE
            }
        }
    }
}

enum class PhraseGroup(val badge: String, val fullLabel: String, val accent: Color) {
    PARTICIPIAL("ПО", "Причастный оборот", GoldCoin),
    ADVERBIAL_PHRASE("ДО", "Деепричастный оборот", AlgebraViolet),
    NONE("", "", Color.Transparent);

    companion object {
        fun fromRaw(raw: String): PhraseGroup {
            val s = raw.trim().lowercase()
            return when {
                s.contains("дееприч") || s == "до" || s == "adverbial_phrase" -> ADVERBIAL_PHRASE
                s.contains("причаст") || s == "по" || s == "participial" -> PARTICIPIAL
                else -> NONE
            }
        }
    }
}

data class SyntaxToken(
    val word: String,
    val posTag: String = "",
    val role: SyntaxRole = SyntaxRole.NONE,
    val question: String = "",
    val group: PhraseGroup = PhraseGroup.NONE,
    val groupBoundary: String = "" // START, MID, END, SINGLE, ""
)

data class SyntaxArrow(
    val fromIndex: Int,
    val toIndex: Int,
    val question: String = "",
    val relationType: String = ""
)

private data class RawArrowSpec(
    val fromRef: String,
    val toRef: String,
    val question: String,
    val relationType: String
)

data class ParsedRusSyntax(
    val sentence: String,
    val tokens: List<SyntaxToken>,
    val scheme: String = "",
    val characteristic: String = "",
    val title: String = "СИНТАКСИЧЕСКИЙ РАЗБОР",
    val arrows: List<SyntaxArrow> = emptyList()
)

fun parseRusSyntaxBlock(raw: String): ParsedRusSyntax {
    var title = "СИНТАКСИЧЕСКИЙ РАЗБОР"
    var sentence = ""
    var scheme = ""
    var characteristic = ""
    val tokens = mutableListOf<SyntaxToken>()
    val rawArrows = mutableListOf<RawArrowSpec>()
    var section = "" // "tokens" | "arrows"

    val lines = raw.replace("\r\n", "\n").lines()
    for (lineRaw in lines) {
        val line = lineRaw.trim()
        if (line.isEmpty()) continue
        val lower = line.lowercase()

        when {
            lower.startsWith("заголовок:") || lower.startsWith("тип:") -> {
                title = line.substringAfter(':').trim().ifBlank { title }
                section = ""
            }
            lower.startsWith("предложение:") || lower.startsWith("словосочетание:") || lower.startsWith("sentence:") -> {
                if (lower.startsWith("словосочетание:") && title == "СИНТАКСИЧЕСКИЙ РАЗБОР") {
                    title = "СЛОВОСОЧЕТАНИЕ"
                }
                sentence = line.substringAfter(':').trim()
                section = ""
            }
            lower.startsWith("схема:") || lower.startsWith("scheme:") -> {
                scheme = line.substringAfter(':').trim()
                section = ""
            }
            lower.startsWith("характеристика:") || lower.startsWith("итог:") || lower.startsWith("вид связи:") || lower.startsWith("characteristic:") -> {
                val tail = line.substringAfter(':').trim()
                characteristic = if (characteristic.isBlank()) tail else "$characteristic $tail"
                section = ""
            }
            lower.startsWith("связи:") || lower.startsWith("связь:") || lower.startsWith("стрелки:") || lower.startsWith("arrows:") -> {
                section = "arrows"
                val tail = line.substringAfter(':').trim()
                if (tail.contains("->") || tail.contains("→")) {
                    parseRawArrowLine(tail)?.let { rawArrows.add(it) }
                }
            }
            lower.startsWith("разбор:") || lower.startsWith("слова:") || lower.startsWith("tokens:") -> {
                val tail = line.substringAfter(':').trim()
                section = "tokens"
                if (tail.isNotEmpty() && tail.contains('|')) {
                    parseSyntaxTokenLine(tail)?.let { tokens.add(it) }
                }
            }
            section == "arrows" || line.contains("->") || line.contains("-->") || line.contains("→") -> {
                parseRawArrowLine(line)?.let { rawArrows.add(it) }
            }
            line.contains('|') -> {
                section = "tokens"
                parseSyntaxTokenLine(line)?.let { tokens.add(it) }
            }
            section == "tokens" && (line.startsWith("-") || line.startsWith("•")) -> {
                val cleaned = line.removePrefix("-").removePrefix("•").trim()
                if (cleaned.contains('|')) {
                    parseSyntaxTokenLine(cleaned)?.let { tokens.add(it) }
                } else if (cleaned.isNotBlank()) {
                    tokens.add(SyntaxToken(word = cleaned))
                }
            }
        }
    }

    if (tokens.isEmpty() && sentence.isNotBlank()) {
        sentence.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { w ->
            tokens.add(SyntaxToken(word = w))
        }
    } else if (tokens.isEmpty() && rawArrows.isNotEmpty()) {
        val uniqueWords = linkedSetOf<String>()
        rawArrows.forEach {
            uniqueWords.add(it.fromRef.replace('_', ' ').trim())
            uniqueWords.add(it.toRef.replace('_', ' ').trim())
        }
        uniqueWords.filter { it.isNotBlank() && !it.startsWith("#") && it.toIntOrNull() == null }
            .forEach { tokens.add(SyntaxToken(word = it)) }
    }

    val resolvedArrows = resolveSyntaxArrows(tokens, rawArrows)

    return ParsedRusSyntax(
        sentence = sentence,
        tokens = tokens,
        scheme = scheme,
        characteristic = characteristic,
        title = title,
        arrows = resolvedArrows
    )
}

private fun parseRawArrowLine(line: String): RawArrowSpec? {
    val clean = line.removePrefix("-").removePrefix("•").trim()
    val cols = clean.split('|').map { it.trim() }
    val pairExpr = cols.getOrNull(0).orEmpty()
    val arrowSep = when {
        pairExpr.contains("-->") -> "-->"
        pairExpr.contains("->") -> "->"
        pairExpr.contains("→") -> "→"
        else -> return null
    }
    val parts = pairExpr.split(arrowSep, limit = 2)
    if (parts.size < 2) return null
    val fromRef = parts[0].trim()
    val toRef = parts[1].trim()
    if (fromRef.isBlank() || toRef.isBlank()) return null

    val q = cols.getOrNull(1).orEmpty().let { rawQ ->
        if (rawQ == "-" || rawQ.equals("нет", true)) "" else rawQ
    }
    val relType = cols.getOrNull(2).orEmpty().let { rawR ->
        if (rawR == "-" || rawR.equals("нет", true)) "" else rawR
    }
    return RawArrowSpec(fromRef, toRef, q, relType)
}

private fun cleanWordForArrowMatch(raw: String): String {
    return raw.trim()
        .lowercase()
        .replace('ё', 'е')
        .replace('_', ' ')
        .trim(',', '.', '!', '?', ':', ';', '"', '«', '»', '(', ')', '|')
}

private fun resolveTokenRefIndex(
    ref: String,
    tokens: List<SyntaxToken>,
    preferNearIdx: Int? = null
): Int? {
    val trimmed = ref.trim()
    if (trimmed.startsWith("#")) {
        val oneBased = trimmed.removePrefix("#").toIntOrNull()
        if (oneBased != null && oneBased in 1..tokens.size) return oneBased - 1
    }
    val pureInt = trimmed.toIntOrNull()
    if (pureInt != null && pureInt in 1..tokens.size) return pureInt - 1

    val needle = cleanWordForArrowMatch(trimmed)
    if (needle.isEmpty()) return null

    val normalizedTokens = tokens.map { cleanWordForArrowMatch(it.word) }
    val exactMatches = normalizedTokens.indices.filter { normalizedTokens[it] == needle }
    if (exactMatches.isNotEmpty()) {
        return if (preferNearIdx != null) {
            exactMatches.minBy { abs(it - preferNearIdx) }
        } else {
            exactMatches.first()
        }
    }

    // Multi-word reference fallback (pick last or main word in ref that matches)
    val subWords = needle.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val partialMatches = normalizedTokens.indices.filter { idx ->
        val tok = normalizedTokens[idx]
        tok.isNotEmpty() && (tok in subWords || (needle.length >= 4 && tok.startsWith(needle)))
    }
    if (partialMatches.isNotEmpty()) {
        return if (preferNearIdx != null) {
            partialMatches.minBy { abs(it - preferNearIdx) }
        } else {
            partialMatches.last()
        }
    }
    return null
}

private fun resolveSyntaxArrows(
    tokens: List<SyntaxToken>,
    rawArrows: List<RawArrowSpec>
): List<SyntaxArrow> {
    if (tokens.isEmpty() || rawArrows.isEmpty()) return emptyList()
    val result = mutableListOf<SyntaxArrow>()
    for (spec in rawArrows) {
        val fromIdx = resolveTokenRefIndex(spec.fromRef, tokens) ?: continue
        val toIdx = resolveTokenRefIndex(spec.toRef, tokens, preferNearIdx = fromIdx) ?: continue
        if (fromIdx != toIdx) {
            result.add(
                SyntaxArrow(
                    fromIndex = fromIdx,
                    toIndex = toIdx,
                    question = spec.question,
                    relationType = spec.relationType
                )
            )
        }
    }
    return result
}

private fun parseSyntaxTokenLine(line: String): SyntaxToken? {
    val clean = line.removePrefix("-").removePrefix("•").trim()
    val cols = clean.split('|').map { it.trim() }
    val word = cols.getOrNull(0).orEmpty().trim()
    if (word.isBlank()) return null

    val posTag = cols.getOrNull(1).orEmpty().let { if (it == "-" || it.equals("нет", true)) "" else it }
    val role = SyntaxRole.fromRaw(cols.getOrNull(2).orEmpty())
    val question = cols.getOrNull(3).orEmpty().let { q ->
        if (q == "-" || q.equals("нет", true)) "" else q
    }
    val group = PhraseGroup.fromRaw(cols.getOrNull(4).orEmpty())
    val rawBoundary = cols.getOrNull(5).orEmpty().trim().lowercase()
    val boundary = when {
        rawBoundary in setOf("start", "begin", "начало", "откр", "[") -> "START"
        rawBoundary in setOf("end", "finish", "конец", "закр", "]") -> "END"
        rawBoundary in setOf("single", "одиноч", "[]") -> "SINGLE"
        rawBoundary in setOf("mid", "middle", "середина", "внутри") -> "MID"
        group != PhraseGroup.NONE -> "MID"
        else -> ""
    }

    return SyntaxToken(
        word = word,
        posTag = posTag,
        role = role,
        question = question,
        group = group,
        groupBoundary = boundary
    )
}

enum class MorphemeKind(val label: String, val accent: Color) {
    PREFIX("Приставка", CyanGlow),
    ROOT("Корень", GeometryEmerald),
    SUFFIX("Суффикс", AlgebraViolet),
    ENDING("Окончание", GoldCoin),
    POSTFIX("Постфикс", Color(0xFFFB7185)),
    LINKING("Соединит.", Color(0xFF38BDF8)),
    NONE("Основа", TextSecondary);

    companion object {
        fun fromRaw(raw: String): MorphemeKind {
            val s = raw.trim().lowercase()
            return when {
                s.contains("пристав") || s == "prefix" -> PREFIX
                s.contains("корен") || s.contains("корн") || s == "root" -> ROOT
                s.contains("суффик") || s == "suffix" -> SUFFIX
                s.contains("окончан") || s == "ending" -> ENDING
                s.contains("постфик") || s == "postfix" -> POSTFIX
                s.contains("соедин") || s.contains("интерфик") || s == "linking" -> LINKING
                else -> NONE
            }
        }
    }
}

data class MorphemePart(
    val text: String,
    val kind: MorphemeKind,
    val inStem: Boolean = kind != MorphemeKind.ENDING
)

data class ParsedRusMorpheme(
    val word: String,
    val partOfSpeech: String = "",
    val parts: List<MorphemePart> = emptyList(),
    val explanation: String = ""
)

fun parseRusMorphemeBlock(raw: String): ParsedRusMorpheme {
    var word = ""
    var pos = ""
    var explanation = ""
    val parts = mutableListOf<MorphemePart>()

    for (lineRaw in raw.replace("\r\n", "\n").lines()) {
        val line = lineRaw.trim()
        if (line.isEmpty()) continue
        val lower = line.lowercase()

        when {
            lower.startsWith("слово:") || lower.startsWith("word:") -> {
                word = line.substringAfter(':').trim()
            }
            lower.startsWith("часть речи:") || lower.startsWith("pos:") -> {
                pos = line.substringAfter(':').trim()
            }
            lower.startsWith("пояснение:") || lower.startsWith("итог:") || lower.startsWith("note:") -> {
                explanation = line.substringAfter(':').trim()
            }
            lower.startsWith("состав:") || lower.startsWith("морфемы:") -> {
                val tail = line.substringAfter(':').trim()
                if (tail.contains('|')) {
                    parseMorphemeLine(tail)?.let { parts.add(it) }
                }
            }
            line.contains('|') -> {
                parseMorphemeLine(line)?.let { parts.add(it) }
            }
        }
    }

    if (word.isBlank() && parts.isNotEmpty()) {
        word = parts.joinToString("") { if (it.text == "∅") "" else it.text }
    }

    return ParsedRusMorpheme(
        word = word,
        partOfSpeech = pos,
        parts = parts,
        explanation = explanation
    )
}

private fun parseMorphemeLine(line: String): MorphemePart? {
    val clean = line.removePrefix("-").removePrefix("•").trim()
    val cols = clean.split('|').map { it.trim() }
    val text = cols.getOrNull(0).orEmpty().trim()
    if (text.isBlank()) return null
    val kind = MorphemeKind.fromRaw(cols.getOrNull(1).orEmpty())
    val stemFlagRaw = cols.getOrNull(2).orEmpty().trim().lowercase()
    val inStem = when {
        stemFlagRaw in setOf("нет", "no", "false", "0") -> false
        stemFlagRaw in setOf("да", "yes", "true", "1", "основа") -> true
        else -> kind != MorphemeKind.ENDING
    }
    return MorphemePart(text = text, kind = kind, inStem = inStem)
}

data class ParsedRusParseItem(
    val label: String,
    val value: String
)

data class ParsedRusParse(
    val title: String,
    val subjectWord: String,
    val items: List<ParsedRusParseItem>,
    val conclusion: String = ""
)

fun parseRusParseBlock(raw: String): ParsedRusParse {
    var title = "Языковой разбор"
    var subjectWord = ""
    var conclusion = ""
    val items = mutableListOf<ParsedRusParseItem>()

    for (lineRaw in raw.replace("\r\n", "\n").lines()) {
        val line = lineRaw.trim()
        if (line.isEmpty()) continue
        val lower = line.lowercase()

        when {
            lower.startsWith("заголовок:") || lower.startsWith("тип:") -> {
                title = line.substringAfter(':').trim().ifBlank { title }
            }
            lower.startsWith("слово:") || lower.startsWith("текст:") -> {
                subjectWord = line.substringAfter(':').trim()
            }
            lower.startsWith("вывод:") || lower.startsWith("итог:") || lower.startsWith("ответ:") -> {
                conclusion = line.substringAfter(':').trim()
            }
            line.contains('|') -> {
                val cols = line.removePrefix("-").removePrefix("•").split('|').map { it.trim() }
                val l = cols.getOrNull(0).orEmpty()
                val v = cols.drop(1).joinToString(" • ").trim()
                if (l.isNotBlank()) {
                    items.add(ParsedRusParseItem(l, v))
                }
            }
            line.contains(':') -> {
                val idx = line.indexOf(':')
                val l = line.substring(0, idx).removePrefix("-").removePrefix("•").trim()
                val v = line.substring(idx + 1).trim()
                if (l.isNotBlank()) {
                    items.add(ParsedRusParseItem(l, v))
                }
            }
            else -> {
                items.add(ParsedRusParseItem("", line.removePrefix("-").removePrefix("•").trim()))
            }
        }
    }

    return ParsedRusParse(
        title = title,
        subjectWord = subjectWord,
        items = items,
        conclusion = conclusion
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RusSyntaxCard(
    raw: String,
    modifier: Modifier = Modifier
) {
    val parsed = remember(raw) { parseRusSyntaxBlock(raw) }
    val hasArrows = parsed.arrows.isNotEmpty()
    val mainWordIndices = remember(parsed.arrows) { parsed.arrows.map { it.fromIndex }.toSet() }
    val tokenBounds = remember(parsed) { mutableStateMapOf<Int, Rect>() }
    var containerCoords by remember(parsed) { mutableStateOf<LayoutCoordinates?>(null) }
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A1424))
            .border(1.dp, CyanGlow.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("rus_syntax_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = parsed.title.uppercase(),
                color = CyanGlow,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            Text(
                text = "Русский язык",
                color = TextSecondary,
                fontSize = 10.sp
            )
        }

        if (parsed.sentence.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = parsed.sentence,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (parsed.tokens.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            containerCoords = coords
                        }
                    }
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (hasArrows) 36.dp else 0.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (hasArrows) 10.dp else 8.dp),
                    verticalArrangement = Arrangement.spacedBy(if (hasArrows) 32.dp else 12.dp)
                ) {
                    parsed.tokens.forEachIndexed { idx, token ->
                        SyntaxWordTokenView(
                            token = token,
                            index = idx,
                            isMainWord = idx in mainWordIndices,
                            modifier = Modifier.onGloballyPositioned { childCoords ->
                                val parent = containerCoords
                                if (parent != null && parent.isAttached && childCoords.isAttached) {
                                    tokenBounds[idx] = parent.localBoundingBoxOf(childCoords, false)
                                }
                            }
                        )
                    }
                }

                if (hasArrows) {
                    val arrowColors = listOf(GoldCoin, CyanGlow, Color(0xFFFB7185), AlgebraViolet, GeometryEmerald)
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .testTag("rus_syntax_arrows_canvas")
                    ) {
                        val rowHeightStep = 18.dp.toPx()
                        val baseArcLift = 16.dp.toPx()
                        val staggerStep = 7.dp.toPx()
                        val headLen = 7.dp.toPx()
                        val strokeW = 1.8.dp.toPx()
                        val pillPadH = 5.dp.toPx()
                        val pillPadV = 2.dp.toPx()

                        parsed.arrows.forEachIndexed { aIdx, arrow ->
                            val src = tokenBounds[arrow.fromIndex] ?: return@forEachIndexed
                            val dst = tokenBounds[arrow.toIndex] ?: return@forEachIndexed
                            val color = arrowColors[aIdx % arrowColors.size]

                            val startX = src.center.x.coerceIn(8f, size.width - 8f)
                            val startY = (src.top + 3.dp.toPx()).coerceAtLeast(10f)
                            val endX = dst.center.x.coerceIn(8f, size.width - 8f)
                            val endY = (dst.top + 3.dp.toPx()).coerceAtLeast(10f)

                            val sameRow = abs(src.top - dst.top) < rowHeightStep
                            val path = Path()
                            val labelAnchor: Offset
                            val tangentAngle: Float

                            if (sameRow) {
                                val distNorm = (abs(endX - startX) / 140f).coerceIn(0.4f, 1.5f)
                                val apexY = (minOf(startY, endY) - baseArcLift * distNorm - (aIdx % 3) * staggerStep)
                                    .coerceAtLeast(10f)
                                val ctrlX = (startX + endX) * 0.5f
                                val ctrlY = apexY * 2f - 0.5f * (startY + endY)
                                path.moveTo(startX, startY)
                                path.quadraticTo(ctrlX, ctrlY, endX, endY)

                                // Quadratic Bezier midpoint at t=0.5 is 0.25*P0 + 0.5*P1 + 0.25*P2
                                val midX = 0.25f * startX + 0.5f * ctrlX + 0.25f * endX
                                val midY = 0.25f * startY + 0.5f * ctrlY + 0.25f * endY
                                labelAnchor = Offset(midX, midY)
                                tangentAngle = atan2(endY - ctrlY, endX - ctrlX)
                            } else {
                                // Multi-row route: curve upward out of source word, cruise into lane right above destination, land cleanly
                                val dstLaneY = (endY - baseArcLift - (aIdx % 2) * staggerStep).coerceAtLeast(10f)
                                val srcLiftY = (startY - baseArcLift * 0.75f).coerceAtLeast(8f)
                                val approachX = if (endX >= startX) {
                                    (endX - 18.dp.toPx()).coerceAtLeast(12f)
                                } else {
                                    (endX + 18.dp.toPx()).coerceAtMost(size.width - 12f)
                                }
                                path.moveTo(startX, startY)
                                path.cubicTo(
                                    startX, srcLiftY,
                                    approachX, dstLaneY - 6.dp.toPx(),
                                    endX, endY
                                )
                                labelAnchor = Offset(
                                    ((approachX + endX) * 0.5f).coerceIn(28f, size.width - 28f),
                                    (dstLaneY - 4.dp.toPx()).coerceAtLeast(10f)
                                )
                                tangentAngle = atan2(endY - (dstLaneY - 6.dp.toPx()), endX - approachX)
                            }

                            // Origin cross marker dot on main word
                            drawCircle(
                                color = color,
                                radius = 3.2.dp.toPx(),
                                center = Offset(startX, startY)
                            )

                            drawPath(
                                path = path,
                                color = color,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )

                            // Crisp triangular arrowhead pointing into dependent word
                            val spread = 0.48f
                            val p1 = Offset(
                                endX - headLen * cos(tangentAngle - spread),
                                endY - headLen * sin(tangentAngle - spread)
                            )
                            val p2 = Offset(
                                endX - headLen * cos(tangentAngle + spread),
                                endY - headLen * sin(tangentAngle + spread)
                            )
                            val headPath = Path().apply {
                                moveTo(endX, endY)
                                lineTo(p1.x, p1.y)
                                lineTo(p2.x, p2.y)
                                close()
                            }
                            drawPath(path = headPath, color = color)

                            // Question pill at midpoint
                            val qText = arrow.question.trim()
                            if (qText.isNotEmpty()) {
                                val layout = textMeasurer.measure(
                                    text = AnnotatedString(qText),
                                    style = TextStyle(
                                        color = color,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                val pillW = layout.size.width + pillPadH * 2f
                                val pillH = layout.size.height + pillPadV * 2f
                                val rx = (labelAnchor.x - pillW * 0.5f).coerceIn(2f, (size.width - pillW - 2f).coerceAtLeast(2f))
                                val ry = (labelAnchor.y - pillH * 0.5f).coerceAtLeast(1f)
                                drawRoundRect(
                                    color = Color(0xFF0A1424),
                                    topLeft = Offset(rx, ry),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                )
                                drawRoundRect(
                                    color = color.copy(alpha = 0.7f),
                                    topLeft = Offset(rx, ry),
                                    size = Size(pillW, pillH),
                                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                drawText(
                                    textLayoutResult = layout,
                                    topLeft = Offset(rx + pillPadH, ry + pillPadV)
                                )
                            }
                        }
                    }
                }
            }
        }

        val usedRoles = remember(parsed.tokens) {
            parsed.tokens.map { it.role }.filter { it != SyntaxRole.NONE }.distinct()
        }
        val usedGroups = remember(parsed.tokens) {
            parsed.tokens.map { it.group }.filter { it != PhraseGroup.NONE }.distinct()
        }

        if (parsed.arrows.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                parsed.arrows.forEachIndexed { idx, arrow ->
                    val fromWord = parsed.tokens.getOrNull(arrow.fromIndex)?.word.orEmpty()
                    val toWord = parsed.tokens.getOrNull(arrow.toIndex)?.word.orEmpty()
                    val label = buildString {
                        append(fromWord)
                        append(" [×] ──")
                        if (arrow.question.isNotBlank()) {
                            append("(${arrow.question.trim('(', ')')})")
                        }
                        append("──▶ ")
                        append(toWord)
                        if (arrow.relationType.isNotBlank()) {
                            append(" • ${arrow.relationType}")
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(GoldCoin.copy(alpha = 0.12f))
                            .border(1.dp, GoldCoin.copy(alpha = 0.42f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("rus_syntax_arrow_chip_$idx")
                    ) {
                        Text(
                            text = label,
                            color = TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (usedRoles.isNotEmpty() || usedGroups.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                usedRoles.forEach { role ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Canvas(modifier = Modifier.size(width = 24.dp, height = 10.dp)) {
                            drawSyntaxRoleLine(role, role.color, size.width, size.height)
                        }
                        Text(
                            text = role.label,
                            color = role.color,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                usedGroups.forEach { grp ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(grp.accent.copy(alpha = 0.16f))
                            .border(1.dp, grp.accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${grp.badge} — ${grp.fullLabel}",
                            color = grp.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (parsed.scheme.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(CardSurfaceDark)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Схема: ${parsed.scheme}",
                    color = GoldCoin,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (parsed.characteristic.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = parsed.characteristic,
                color = TextPrimary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun SyntaxWordTokenView(
    token: SyntaxToken,
    index: Int,
    isMainWord: Boolean = false,
    modifier: Modifier = Modifier
) {
    val underlineColor = if (token.group != PhraseGroup.NONE && token.role == SyntaxRole.NONE) {
        token.group.accent
    } else {
        token.role.color
    }
    val hasLeftBound = token.group != PhraseGroup.NONE && (token.groupBoundary == "START" || token.groupBoundary == "SINGLE")
    val hasRightBound = token.group != PhraseGroup.NONE && (token.groupBoundary == "END" || token.groupBoundary == "SINGLE")

    Column(
        modifier = modifier
            .width(IntrinsicSize.Max)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (token.group != PhraseGroup.NONE) token.group.accent.copy(alpha = 0.08f) else Color.Transparent
            )
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("rus_syntax_token_$index"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val topParts = buildList {
            if (isMainWord) add("×")
            if (token.posTag.isNotBlank()) add(token.posTag)
            if (token.question.isNotBlank()) add(token.question)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (token.group != PhraseGroup.NONE && (hasLeftBound || token.groupBoundary == "MID")) {
                Text(
                    text = token.group.badge,
                    color = token.group.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (topParts.isNotEmpty()) {
                Text(
                    text = topParts.joinToString(" "),
                    color = if (isMainWord && underlineColor == TextSecondary) GoldCoin else underlineColor.copy(alpha = 0.92f),
                    fontSize = 10.sp,
                    fontWeight = if (isMainWord) FontWeight.Bold else FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            } else {
                Spacer(modifier = Modifier.height(13.dp))
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasLeftBound) {
                Text(
                    text = "|",
                    color = token.group.accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Text(
                text = token.word,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            if (hasRightBound) {
                Text(
                    text = "|",
                    color = token.group.accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        val effectiveRole = when {
            token.role != SyntaxRole.NONE -> token.role
            token.group == PhraseGroup.PARTICIPIAL -> SyntaxRole.ATTRIBUTE
            token.group == PhraseGroup.ADVERBIAL_PHRASE -> SyntaxRole.ADVERBIAL
            else -> SyntaxRole.NONE
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            if (effectiveRole != SyntaxRole.NONE) {
                drawSyntaxRoleLine(effectiveRole, underlineColor, size.width, size.height)
            }
            if (hasLeftBound) {
                drawLine(
                    color = token.group.accent,
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            if (hasRightBound) {
                drawLine(
                    color = token.group.accent,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSyntaxRoleLine(
    role: SyntaxRole,
    color: Color,
    width: Float,
    height: Float
) {
    val midY = height * 0.5f
    val strokePx = 2.dp.toPx()
    when (role) {
        SyntaxRole.SUBJECT -> {
            drawLine(
                color = color,
                start = Offset(0f, midY),
                end = Offset(width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }
        SyntaxRole.PREDICATE -> {
            val offset = 2.dp.toPx()
            drawLine(
                color = color,
                start = Offset(0f, midY - offset),
                end = Offset(width, midY - offset),
                strokeWidth = 1.7.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(0f, midY + offset),
                end = Offset(width, midY + offset),
                strokeWidth = 1.7.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        SyntaxRole.ATTRIBUTE -> {
            val path = Path()
            val amp = (height * 0.34f).coerceAtLeast(2.dp.toPx())
            val waveLen = 6.dp.toPx().coerceAtLeast(8f)
            path.moveTo(0f, midY)
            var x = 0f
            var up = true
            while (x < width) {
                val nextX = (x + waveLen).coerceAtMost(width)
                val ctrlX = (x + nextX) / 2f
                val ctrlY = if (up) midY - amp else midY + amp
                path.quadraticTo(ctrlX, ctrlY, nextX, midY)
                x = nextX
                up = !up
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        SyntaxRole.OBJECT -> {
            drawLine(
                color = color,
                start = Offset(0f, midY),
                end = Offset(width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()), 0f)
            )
        }
        SyntaxRole.ADVERBIAL -> {
            drawLine(
                color = color,
                start = Offset(0f, midY),
                end = Offset(width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(
                    floatArrayOf(6.dp.toPx(), 3.dp.toPx(), 1.8.dp.toPx(), 3.dp.toPx()),
                    0f
                )
            )
        }
        SyntaxRole.NONE -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RusMorphemeCard(
    raw: String,
    modifier: Modifier = Modifier
) {
    val parsed = remember(raw) { parseRusMorphemeBlock(raw) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1428))
            .border(1.dp, AlgebraViolet.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("rus_morpheme_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "МОРФЕМНЫЙ РАЗБОР (ПО СОСТАВУ)",
                color = AlgebraViolet,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            if (parsed.partOfSpeech.isNotBlank()) {
                Text(
                    text = parsed.partOfSpeech,
                    color = GoldCoin,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (parsed.word.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = parsed.word,
                color = TextSecondary,
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (parsed.parts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                parsed.parts.forEachIndexed { idx, part ->
                    MorphemeSegmentView(part = part, index = idx)
                    if (idx < parsed.parts.lastIndex) {
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = CardBorderSubtle.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                parsed.parts.forEach { part ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(part.kind.accent.copy(alpha = 0.16f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${part.kind.label}: ${part.text}",
                                color = part.kind.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (parsed.parts.any { it.inStem }) {
                    val stemText = parsed.parts.filter { it.inStem && it.text != "∅" }.joinToString("") { it.text }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF1E293B))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Основа: $stemText",
                            color = TextPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (parsed.explanation.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = parsed.explanation,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun MorphemeSegmentView(
    part: MorphemePart,
    index: Int
) {
    Column(
        modifier = Modifier
            .width(IntrinsicSize.Max)
            .padding(horizontal = 2.dp)
            .testTag("rus_morpheme_part_$index"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top morpheme symbol canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
        ) {
            val strokePx = 2.dp.toPx()
            val w = size.width
            val h = size.height
            when (part.kind) {
                MorphemeKind.PREFIX -> {
                    val path = Path().apply {
                        moveTo(2.dp.toPx(), h * 0.28f)
                        lineTo(w - 2.dp.toPx(), h * 0.28f)
                        lineTo(w - 2.dp.toPx(), h * 0.92f)
                    }
                    drawPath(
                        path = path,
                        color = part.kind.accent,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                MorphemeKind.ROOT -> {
                    val path = Path().apply {
                        moveTo(1.dp.toPx(), h * 0.90f)
                        quadraticTo(w / 2f, -h * 0.15f, w - 1.dp.toPx(), h * 0.90f)
                    }
                    drawPath(
                        path = path,
                        color = part.kind.accent,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                MorphemeKind.SUFFIX -> {
                    val path = Path().apply {
                        moveTo(2.dp.toPx(), h * 0.90f)
                        lineTo(w / 2f, h * 0.18f)
                        lineTo(w - 2.dp.toPx(), h * 0.90f)
                    }
                    drawPath(
                        path = path,
                        color = part.kind.accent,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                MorphemeKind.POSTFIX -> {
                    val path = Path().apply {
                        moveTo(2.dp.toPx(), h * 0.90f)
                        lineTo(w / 2f, h * 0.22f)
                        lineTo(w - 2.dp.toPx(), h * 0.90f)
                    }
                    drawPath(
                        path = path,
                        color = part.kind.accent,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                MorphemeKind.LINKING -> {
                    drawCircle(
                        color = part.kind.accent,
                        radius = 4.dp.toPx(),
                        center = Offset(w / 2f, h * 0.55f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                MorphemeKind.ENDING, MorphemeKind.NONE -> Unit
            }
        }

        // Morpheme text (box drawn around ending!)
        val isEnding = part.kind == MorphemeKind.ENDING
        Box(
            modifier = Modifier
                .then(
                    if (isEnding) {
                        Modifier
                            .border(1.8.dp, part.kind.accent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    } else {
                        Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = part.text,
                color = if (isEnding) part.kind.accent else TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Stem bottom bracket under parts belonging to stem
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            if (part.inStem) {
                val y = size.height * 0.72f
                drawLine(
                    color = TextSecondary,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
fun RusParseCard(
    raw: String,
    modifier: Modifier = Modifier
) {
    val parsed = remember(raw) { parseRusParseBlock(raw) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A1622))
            .border(1.dp, GoldCoin.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("rus_parse_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = parsed.title.uppercase(),
                color = GoldCoin,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
            if (parsed.subjectWord.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(GoldCoin.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = parsed.subjectWord,
                        color = GoldCoin,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (parsed.items.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                parsed.items.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardSurfaceDark.copy(alpha = 0.72f))
                            .padding(horizontal = 9.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        if (item.label.isNotBlank()) {
                            Text(
                                text = "${item.label}:",
                                color = CyanGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = item.value.ifBlank { item.label },
                            color = TextPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (parsed.conclusion.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(GeometryEmerald.copy(alpha = 0.14f))
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    text = parsed.conclusion,
                    color = GeometryEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
