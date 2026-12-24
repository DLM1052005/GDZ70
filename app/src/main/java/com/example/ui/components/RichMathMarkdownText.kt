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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CardBorderSubtle
import com.example.ui.theme.CardSurfaceDark
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.IndigoAura
import com.example.ui.theme.TextPrimary
import kotlin.math.max

@Composable
fun RichMathMarkdownText(
    rawText: String,
    modifier: Modifier = Modifier,
    textColor: Color = TextPrimary,
    baseFontSize: TextUnit = 14.sp,
    enhancedBriefBoxes: Boolean = false,
    canViewPythonCode: Boolean = false
) {
    val blocks = remember(rawText, enhancedBriefBoxes) { parseRichBlocks(rawText, enhancedBriefBoxes) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is RichBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 18.sp
                        2 -> 16.sp
                        else -> 15.sp
                    }
                    RichInlineText(
                        rawText = block.text,
                        baseColor = CyanGlow,
                        textColor = CyanGlow,
                        fontSize = size,
                        fontWeight = FontWeight.Bold,
                        lineHeight = (size.value + 6).sp
                    )
                }

                is RichBlock.MathBlock -> {
                    MathFormulaCard(latex = block.latex)
                }

                is RichBlock.CodeBlock -> {
                    val langNorm = block.language.trim().lowercase()
                    val isPythonLang = langNorm in setOf("python", "py", "python3")
                    val hasGraphics = isPythonGraphicsBlock(block.language, block.code)
                    when {
                        langNorm == "rus_syntax" || langNorm == "rus_collocation" -> {
                            RusSyntaxCard(
                                raw = block.code,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        langNorm == "rus_morpheme" -> {
                            RusMorphemeCard(
                                raw = block.code,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        langNorm == "rus_parse" -> {
                            RusParseCard(
                                raw = block.code,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        langNorm == "geo_map" -> {
                            GeoMapCard(
                                raw = block.code,
                                isClosed = block.isClosed,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        hasGraphics || (isPythonLang && (!block.isClosed || !canViewPythonCode)) -> {
                            PythonPlotCard(
                                code = block.code,
                                isClosed = block.isClosed,
                                canViewCode = canViewPythonCode,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CardSurfaceDark)
                                    .border(1.dp, CardBorderSubtle, RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                            ) {
                                if (block.language.isNotBlank()) {
                                    Text(
                                        text = block.language,
                                        color = CyanGlow,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                Text(
                                    text = block.code,
                                    color = Color(0xFFE2E8F0),
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }

                is RichBlock.ListItem -> {
                    if (enhancedBriefBoxes) {
                        val stepLabel = block.bullet.trimEnd('.', ')').let { b ->
                            if (b.all { it.isDigit() }) "Шаг $b" else b
                        }
                        val extracted = remember(block.text) { extractBriefFormulaSplit(block.text) }
                        if (extracted != null) {
                            val (labelPart, formulaLatex) = extracted
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = if (!labelPart.isNullOrBlank()) "$stepLabel. $labelPart" else stepLabel,
                                    color = CyanGlow,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                MathFormulaCard(latex = formulaLatex)
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0E172A))
                                    .border(1.dp, IndigoAura.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = block.bullet,
                                    color = CyanGlow,
                                    fontSize = baseFontSize,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                RichInlineText(
                                    rawText = block.text,
                                    baseColor = textColor,
                                    textColor = textColor,
                                    fontSize = baseFontSize,
                                    lineHeight = 21.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = block.bullet,
                                color = CyanGlow,
                                fontSize = baseFontSize,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            RichInlineText(
                                rawText = block.text,
                                baseColor = textColor,
                                textColor = textColor,
                                fontSize = baseFontSize,
                                lineHeight = 21.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                is RichBlock.Table -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardSurfaceDark)
                            .border(1.dp, CardBorderSubtle, RoundedCornerShape(12.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        block.rows.forEachIndexed { rIdx, row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { cell ->
                                    RichInlineText(
                                        rawText = cell,
                                        baseColor = if (rIdx == 0) CyanGlow else textColor,
                                        textColor = if (rIdx == 0) CyanGlow else textColor,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = if (rIdx == 0) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.widthIn(min = 64.dp, max = 180.dp)
                                    )
                                }
                            }
                            if (rIdx == 0 && block.rows.size > 1) {
                                HorizontalDivider(color = CardBorderSubtle, thickness = 1.dp)
                            }
                        }
                    }
                }

                is RichBlock.Divider -> {
                    HorizontalDivider(
                        color = CardBorderSubtle,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }

                is RichBlock.Paragraph -> {
                    val answerBoxLatex = if (enhancedBriefBoxes) {
                        extractEnhancedAnswerBox(block.text)
                    } else null

                    if (answerBoxLatex != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Ответ",
                                color = CyanGlow,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            MathFormulaCard(latex = answerBoxLatex)
                        }
                    } else {
                        RichInlineText(
                            rawText = block.text,
                            baseColor = textColor,
                            textColor = textColor,
                            fontSize = baseFontSize,
                            lineHeight = 21.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RichInlineText(
    rawText: String,
    baseColor: Color,
    textColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit = 21.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier
) {
    val result = remember(rawText, baseColor) { buildRichAnnotatedResult(rawText, baseColor) }
    if (result.inlineFractions.isEmpty()) {
        Text(
            text = result.text,
            color = textColor,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = fontWeight,
            modifier = modifier
        )
    } else {
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val inlineContent = remember(result.inlineFractions, fontSize, density) {
            result.inlineFractions.mapValues { (_, fraction) ->
                val (wPx, hPx) = measureMathNode(
                    node = fraction,
                    fontSize = fontSize,
                    textMeasurer = textMeasurer,
                    density = density
                )
                val padWPx = with(density) { 4.dp.toPx() }
                val padHPx = with(density) { 2.dp.toPx() }
                InlineTextContent(
                    placeholder = Placeholder(
                        width = with(density) { (wPx + padWPx).toSp() },
                        height = with(density) { (hPx + padHPx).toSp() },
                        placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                    )
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        MathNodeView(node = fraction, fontSize = fontSize)
                    }
                }
            }
        }
        Text(
            text = result.text,
            inlineContent = inlineContent,
            color = textColor,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = fontWeight,
            modifier = modifier
        )
    }
}

private fun measureMathNodes(
    nodes: List<MathNode>,
    fontSize: TextUnit,
    textMeasurer: TextMeasurer,
    density: Density
): Pair<Float, Float> {
    var totalW = 0f
    var maxH = with(density) { (fontSize.value * 1.25f).sp.toPx() }
    for (node in nodes) {
        val (w, h) = measureMathNode(node, fontSize, textMeasurer, density)
        totalW += w
        if (h > maxH) maxH = h
    }
    return totalW to maxH
}

private fun measureMathNode(
    node: MathNode,
    fontSize: TextUnit,
    textMeasurer: TextMeasurer,
    density: Density
): Pair<Float, Float> {
    return when (node) {
        is MathNode.Text -> {
            if (node.value.isEmpty()) {
                0f to 0f
            } else {
                val sz = textMeasurer.measure(
                    text = AnnotatedString(node.value),
                    style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Medium)
                ).size
                sz.width.toFloat() to sz.height.toFloat()
            }
        }

        is MathNode.Fraction -> {
            val subSize = (fontSize.value * 0.82f).coerceAtLeast(10f).sp
            val (nw, nh) = measureMathNodes(node.numerator, subSize, textMeasurer, density)
            val (dw, dh) = measureMathNodes(node.denominator, subSize, textMeasurer, density)
            val horizPad = with(density) { 14.dp.toPx() }
            val minWidth = with(density) { 22.dp.toPx() }
            val barGap = with(density) { 7.dp.toPx() }
            max(max(nw, dw) + horizPad, minWidth) to (nh + dh + barGap)
        }

        is MathNode.Sqrt -> {
            val idxSize = (fontSize.value * 0.65f).coerceAtLeast(9f).sp
            val (iw, _) = if (!node.index.isNullOrEmpty()) {
                measureMathNodes(node.index, idxSize, textMeasurer, density)
            } else 0f to 0f
            val signW = textMeasurer.measure(
                text = AnnotatedString("√"),
                style = TextStyle(fontSize = (fontSize.value * 1.15f).sp, fontWeight = FontWeight.Bold)
            ).size.width.toFloat()
            val (rw, rh) = measureMathNodes(node.radicand, fontSize, textMeasurer, density)
            val pad = with(density) { 8.dp.toPx() }
            (iw + signW + rw + pad) to (rh + with(density) { 6.dp.toPx() })
        }

        is MathNode.Script -> {
            val scriptSize = (fontSize.value * 0.72f).coerceAtLeast(10f).sp
            val (bw, bh) = if (node.base != null) {
                measureMathNode(node.base, fontSize, textMeasurer, density)
            } else 0f to with(density) { fontSize.toPx() }
            val (subW, _) = if (!node.sub.isNullOrEmpty()) {
                measureMathNodes(node.sub, scriptSize, textMeasurer, density)
            } else 0f to 0f
            val (supW, _) = if (!node.sup.isNullOrEmpty()) {
                measureMathNodes(node.sup, scriptSize, textMeasurer, density)
            } else 0f to 0f
            (bw + max(subW, supW)) to (bh + with(density) { 6.dp.toPx() })
        }

        is MathNode.Group -> {
            measureMathNodes(node.children, fontSize, textMeasurer, density)
        }

        is MathNode.Overline -> {
            val (cw, ch) = measureMathNodes(node.children, fontSize, textMeasurer, density)
            val extra = with(density) { 10.dp.toPx() }
            max(cw, with(density) { 12.dp.toPx() }) to (ch + extra)
        }

        is MathNode.Cases -> {
            var maxRowW = 0f
            var totalH = 0f
            for (r in node.rows) {
                val (rw, rh) = measureMathNodes(r, fontSize, textMeasurer, density)
                if (rw > maxRowW) maxRowW = rw
                totalH += rh + with(density) { 4.dp.toPx() }
            }
            (maxRowW + with(density) { 20.dp.toPx() }) to totalH
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MathFormulaCard(latex: String) {
    val nodes = remember(latex) { parseLatexNodes(latex.trim()) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E172A))
            .border(1.dp, IndigoAura.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            nodes.forEach { node ->
                Box(modifier = Modifier.align(Alignment.CenterVertically)) {
                    MathNodeView(node = node, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun MathNodeRow(
    nodes: List<MathNode>,
    fontSize: TextUnit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        nodes.forEach { child ->
            MathNodeView(node = child, fontSize = fontSize)
        }
    }
}

@Composable
private fun MathNodeView(
    node: MathNode,
    fontSize: TextUnit
) {
    when (node) {
        is MathNode.Text -> {
            if (node.value.isNotEmpty()) {
                Text(
                    text = node.value,
                    color = Color(0xFFE0F2FE),
                    fontSize = fontSize,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        is MathNode.Fraction -> {
            val subSize = (fontSize.value * 0.82f).coerceAtLeast(10f).sp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(horizontal = 3.dp)
            ) {
                Box(modifier = Modifier.padding(horizontal = 3.dp)) {
                    MathNodeRow(nodes = node.numerator, fontSize = subSize)
                }
                Box(
                    modifier = Modifier
                        .padding(vertical = 2.dp)
                        .fillMaxWidth()
                        .widthIn(min = 18.dp)
                        .height(1.5.dp)
                        .background(CyanGlow)
                )
                Box(modifier = Modifier.padding(horizontal = 3.dp)) {
                    MathNodeRow(nodes = node.denominator, fontSize = subSize)
                }
            }
        }

        is MathNode.Sqrt -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                if (!node.index.isNullOrEmpty()) {
                    Box(modifier = Modifier.offset(y = (-6).dp, x = 2.dp)) {
                        MathNodeRow(
                            nodes = node.index,
                            fontSize = (fontSize.value * 0.65f).coerceAtLeast(9f).sp
                        )
                    }
                }
                Text(
                    text = "√",
                    color = CyanGlow,
                    fontSize = (fontSize.value * 1.15f).sp,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier
                        .width(IntrinsicSize.Max)
                        .padding(top = 1.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.2.dp)
                            .background(CyanGlow.copy(alpha = 0.85f))
                    )
                    Box(modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)) {
                        MathNodeRow(nodes = node.radicand, fontSize = fontSize)
                    }
                }
            }
        }

        is MathNode.Script -> {
            val scriptSize = (fontSize.value * 0.72f).coerceAtLeast(10f).sp
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (node.base != null) {
                    MathNodeView(node = node.base, fontSize = fontSize)
                }
                if (!node.sub.isNullOrEmpty()) {
                    Box(modifier = Modifier.offset(y = 4.dp)) {
                        MathNodeRow(nodes = node.sub, fontSize = scriptSize)
                    }
                }
                if (!node.sup.isNullOrEmpty()) {
                    Box(modifier = Modifier.offset(y = (-6).dp)) {
                        MathNodeRow(nodes = node.sup, fontSize = scriptSize)
                    }
                }
            }
        }

        is MathNode.Group -> {
            MathNodeRow(nodes = node.children, fontSize = fontSize)
        }

        is MathNode.Overline -> {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(IntrinsicSize.Max)
            ) {
                when (node.style) {
                    OverlineStyle.BAR -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(min = 10.dp)
                                .height(1.3.dp)
                                .background(CyanGlow)
                        )
                    }
                    OverlineStyle.VECTOR -> {
                        Text(
                            text = "→",
                            color = CyanGlow,
                            fontSize = (fontSize.value * 0.7f).sp,
                            lineHeight = 9.sp
                        )
                    }
                    OverlineStyle.HAT -> {
                        Text(
                            text = "ˆ",
                            color = CyanGlow,
                            fontSize = (fontSize.value * 0.75f).sp,
                            lineHeight = 8.sp
                        )
                    }
                    OverlineStyle.TILDE -> {
                        Text(
                            text = "~",
                            color = CyanGlow,
                            fontSize = (fontSize.value * 0.7f).sp,
                            lineHeight = 8.sp
                        )
                    }
                }
                MathNodeRow(nodes = node.children, fontSize = fontSize)
            }
        }

        is MathNode.Cases -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .padding(horizontal = 3.dp, vertical = 2.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .width(12.dp)
                        .fillMaxHeight()
                        .padding(end = 4.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val path = Path().apply {
                        moveTo(w, 2f)
                        quadraticTo(w * 0.45f, 2f, w * 0.45f, h * 0.25f)
                        lineTo(w * 0.45f, h * 0.42f)
                        quadraticTo(w * 0.45f, h * 0.5f, 1f, h * 0.5f)
                        quadraticTo(w * 0.45f, h * 0.5f, w * 0.45f, h * 0.58f)
                        lineTo(w * 0.45f, h * 0.75f)
                        quadraticTo(w * 0.45f, h - 2f, w, h - 2f)
                    }
                    drawPath(
                        path = path,
                        color = CyanGlow,
                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    node.rows.forEach { rowNodes ->
                        MathNodeRow(nodes = rowNodes, fontSize = fontSize)
                    }
                }
            }
        }
    }
}

sealed class RichBlock {
    data class Heading(val level: Int, val text: String) : RichBlock()
    data class MathBlock(val latex: String) : RichBlock()
    data class CodeBlock(
        val language: String,
        val code: String,
        val isClosed: Boolean = true
    ) : RichBlock()
    data class ListItem(val bullet: String, val text: String) : RichBlock()
    data class Table(val rows: List<List<String>>) : RichBlock()
    data object Divider : RichBlock()
    data class Paragraph(val text: String) : RichBlock()
}

internal fun isPythonGraphicsBlock(language: String, code: String): Boolean {
    val lang = language.trim().lowercase()
    if (lang !in setOf("python", "py", "python3", "")) return false
    return code.contains("plt.") ||
        code.contains("matplotlib") ||
        code.contains("patches.") ||
        code.contains("Circle(") ||
        code.contains("Polygon(") ||
        code.contains("Rectangle(") ||
        code.contains("Arc(") ||
        code.contains("Wedge(") ||
        code.contains("FancyArrowPatch(") ||
        code.contains("plot(") ||
        code.contains("scatter(") ||
        code.contains("bar(") ||
        code.contains("barh(") ||
        code.contains("hist(") ||
        code.contains("pie(")
}

internal fun stripPythonCodeBlocksForCopy(raw: String): String {
    val withoutTickets = Regex(
        "(?im)^[ \\t]*```[ \\t]*support_ticket[^\\n]*\\n[\\s\\S]*?(?:^[ \\t]*```[^\\n]*|\\z)"
    ).replace(raw.replace("\r\n", "\n"), "")
    val fenceRegex = Regex("(?im)^[ \\t]*```[ \\t]*(?:python3?|py|geo_map)?\\s*\\n([\\s\\S]*?)(?:^[ \\t]*```[^\\n]*|\\z)")
    return fenceRegex.replace(withoutTickets) { mr ->
        val body = mr.groupValues.getOrNull(1).orEmpty()
        val openingLine = mr.value.substringBefore('\n').lowercase()
        val isGeoMap = openingLine.contains("geo_map")
        val isExplicitPython = openingLine.contains("python") || Regex("```\\s*py\\b").containsMatchIn(openingLine)
        when {
            isGeoMap -> "[Географическая карта]"
            isExplicitPython || isPythonGraphicsBlock("", body) -> "[График / чертёж]"
            else -> mr.value
        }
    }.trim()
}

private fun preprocessAiRawText(raw: String): String {
    val normalized = raw.replace("\r\n", "\n")
    val savedCodeBlocks = mutableListOf<String>()
    val fenceRegex = Regex("(?m)^[ \\t]*```[\\s\\S]*?(?:^[ \\t]*```[^\\n]*|\\z)")
    var s = fenceRegex.replace(normalized) { mr ->
        val token = "\uE000CODE_BLK_${savedCodeBlocks.size}\uE000"
        savedCodeBlocks.add(mr.value)
        token
    }
    // Fix common LLM typo where derivative prime f'(x) is emitted with a backtick f`(x)
    s = Regex("([A-Za-zА-Яа-я])`+(?=\\s*[(=',;:])").replace(s) { mr ->
        val letter = mr.groupValues[1]
        val tickCount = mr.value.length - letter.length
        letter + if (tickCount >= 2) "″" else "′"
    }
    // Fix double-escaped \boxed / \fbox / \framebox / \mbox and unbraced forms so "boxed" never leaks into text
    s = Regex("(?<!\\\\)\\\\\\\\(boxed|fbox|framebox|mbox)\\b").replace(s) { "\\${it.groupValues[1]}" }
    s = Regex("\\\\(?:boxed|fbox|framebox|mbox)\\s+(?![{\\\\])").replace(s, "")
    s = Regex("(?<![A-Za-zА-Яа-я\\\\])boxed\\{([^{}]+)\\}").replace(s) { it.groupValues[1] }
    // Strip display alignment wrappers except `cases` (which is parsed into stacked system braces)
    s = Regex("\\\\begin\\{([^}]+)\\}").replace(s) { mr ->
        val env = mr.groupValues[1].trim()
        if (env.startsWith("cases")) mr.value else ""
    }
    s = Regex("\\\\end\\{([^}]+)\\}").replace(s) { mr ->
        val env = mr.groupValues[1].trim()
        if (env.startsWith("cases")) mr.value else ""
    }
    savedCodeBlocks.forEachIndexed { idx, original ->
        s = s.replace("\uE000CODE_BLK_$idx\uE000", original)
    }
    return s
}

private fun stripOuterMathDelimiters(text: String): String {
    var t = text.trim()
    if (t.startsWith("$$") && t.endsWith("$$") && t.length > 4) {
        t = t.substring(2, t.length - 2).trim()
    } else if (t.startsWith("$") && t.endsWith("$") && t.length > 2) {
        t = t.substring(1, t.length - 1).trim()
    } else if (t.startsWith("\\(") && t.endsWith("\\)") && t.length > 4) {
        t = t.substring(2, t.length - 2).trim()
    } else if (t.startsWith("\\[") && t.endsWith("\\]") && t.length > 4) {
        t = t.substring(2, t.length - 2).trim()
    }
    return t
}

private fun looksLikeMathExpression(text: String): Boolean {
    val clean = stripOuterMathDelimiters(text)
    if (clean.isBlank() || clean.length > 140) return false
    val hasMathCue = clean.contains('=') ||
        clean.contains("\\frac") ||
        clean.contains("\\dfrac") ||
        clean.contains("\\sqrt") ||
        clean.contains("\\cdot") ||
        clean.contains("\\times") ||
        clean.contains("\\div") ||
        clean.contains('≤') ||
        clean.contains('≥') ||
        clean.contains('≈') ||
        clean.contains('^') ||
        (clean.any { it.isDigit() } && clean.any { it in charArrayOf('+', '-', '*', '/', ':', '(', ')') })
    return hasMathCue
}

internal fun extractBriefFormulaSplit(rawItemText: String): Pair<String?, String>? {
    val trimmed = rawItemText.trim()
    if (trimmed.isEmpty()) return null

    // Case 1: entire item is a math expression ($...$ or plain equation)
    val stripped = stripOuterMathDelimiters(trimmed)
    if (looksLikeMathExpression(stripped)) {
        val cyrillicLetters = stripped.count { it in 'а'..'я' || it in 'А'..'Я' }
        if (cyrillicLetters <= 6) {
            return null to stripped
        }
    }

    // Case 2: "Короткое пояснение: $формула$" or "Пояснение: x = 5"
    val colonIdx = trimmed.indexOf(':')
    if (colonIdx in 1..48) {
        val label = trimmed.substring(0, colonIdx).replace("**", "").trim()
        val after = stripOuterMathDelimiters(trimmed.substring(colonIdx + 1))
        if (looksLikeMathExpression(after) && after.count { it in 'а'..'я' || it in 'А'..'Я' } <= 6) {
            return label to after
        }
    }
    return null
}

internal fun extractEnhancedAnswerBox(rawParagraph: String): String? {
    val clean = rawParagraph.replace("**", "").trim()
    val match = Regex("^Ответ\\s*[:\\-—]\\s*(.+)$", RegexOption.IGNORE_CASE).find(clean) ?: return null
    val expr = stripOuterMathDelimiters(match.groupValues[1])
    if (expr.isBlank() || expr.length > 120 || expr.contains('\n')) return null
    return expr
}

private fun splitLineWithEmbeddedDisplayMath(
    line: String,
    bulletPrefix: String?,
    blocks: MutableList<RichBlock>
) {
    val pattern = Regex("(\\$\\$.+?\\$\\$|\\\\\\[.+?\\\\\\])")
    val matches = pattern.findAll(line).toList()
    if (matches.isEmpty()) {
        if (bulletPrefix != null) {
            blocks.add(RichBlock.ListItem(bulletPrefix, line.trim()))
        } else {
            blocks.add(RichBlock.Paragraph(line.trim()))
        }
        return
    }
    var cursor = 0
    var usedBullet = false
    for (m in matches) {
        val before = line.substring(cursor, m.range.first).trim()
        if (before.isNotEmpty()) {
            if (bulletPrefix != null && !usedBullet) {
                blocks.add(RichBlock.ListItem(bulletPrefix, before))
                usedBullet = true
            } else {
                blocks.add(RichBlock.Paragraph(before))
            }
        }
        val token = m.value
        val inner = when {
            token.startsWith("$$") -> token.removePrefix("$$").removeSuffix("$$").trim()
            else -> token.removePrefix("\\[").removeSuffix("\\]").trim()
        }
        if (inner.isNotEmpty()) {
            blocks.add(RichBlock.MathBlock(inner))
        }
        cursor = m.range.last + 1
    }
    val after = line.substring(cursor).trim()
    if (after.isNotEmpty()) {
        if (bulletPrefix != null && !usedBullet) {
            blocks.add(RichBlock.ListItem(bulletPrefix, after))
        } else {
            blocks.add(RichBlock.Paragraph(after))
        }
    }
}

private fun extractStandaloneFormulaIfApplicable(trimmed: String): String? {
    val inner: String? = when {
        trimmed.startsWith("$$") || trimmed.startsWith("\\[") -> null
        trimmed.startsWith("$") && trimmed.endsWith("$") && trimmed.length > 2 -> {
            if (findClosingSingleDollar(trimmed, 1) == trimmed.length - 1) {
                trimmed.substring(1, trimmed.length - 1).trim()
            } else null
        }
        trimmed.startsWith("\\(") && trimmed.endsWith("\\)") && trimmed.length > 4 -> {
            val closeIdx = trimmed.indexOf("\\)", 2)
            if (closeIdx == trimmed.length - 2) {
                trimmed.substring(2, trimmed.length - 2).trim()
            } else null
        }
        else -> null
    }
    if (inner.isNullOrBlank()) return null
    val hasRichMath = inner.contains("\\frac") ||
        inner.contains("\\dfrac") ||
        inner.contains("\\tfrac") ||
        inner.contains("\\cfrac") ||
        inner.contains("\\sqrt") ||
        inner.contains("\\begin{cases}") ||
        inner.contains("\\sum") ||
        inner.contains("\\int") ||
        inner.contains("=")
    return if (hasRichMath) inner else null
}

internal fun parseRichBlocks(raw: String, enhancedBriefBoxes: Boolean = false): List<RichBlock> {
    if (raw.isBlank()) return emptyList()
    val lines = preprocessAiRawText(raw).split('\n')
    val blocks = mutableListOf<RichBlock>()
    var i = 0

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        if (trimmed.isEmpty()) {
            i++
            continue
        }

        // 1. Code block ```
        if (trimmed.startsWith("```")) {
            val lang = trimmed.removePrefix("```").trim()
            val sb = StringBuilder()
            i++
            var closed = false
            while (i < lines.size) {
                if (lines[i].trim().startsWith("```")) {
                    closed = true
                    i++ // consume closing ```
                    break
                }
                if (sb.isNotEmpty()) sb.append('\n')
                sb.append(lines[i])
                i++
            }
            if (!lang.equals("support_ticket", ignoreCase = true)) {
                blocks.add(RichBlock.CodeBlock(lang, sb.toString(), isClosed = closed))
            }
            continue
        }

        // 2. Display Math block $$...$$ or \[...\]
        if (trimmed.startsWith("$$") || trimmed.startsWith("\\[")) {
            val isBracket = trimmed.startsWith("\\[")
            val openToken = if (isBracket) "\\[" else "$$"
            val closeToken = if (isBracket) "\\]" else "$$"

            val afterOpen = trimmed.removePrefix(openToken)
            val closeIdx = afterOpen.indexOf(closeToken)
            if (closeIdx >= 0) {
                val mathContent = afterOpen.substring(0, closeIdx).trim()
                val trailing = afterOpen.substring(closeIdx + closeToken.length).trim()
                if (mathContent.isNotEmpty()) {
                    blocks.add(RichBlock.MathBlock(mathContent))
                }
                if (trailing.isNotEmpty()) {
                    splitLineWithEmbeddedDisplayMath(trailing, null, blocks)
                }
                i++
                continue
            } else {
                val sb = StringBuilder(afterOpen)
                i++
                while (i < lines.size) {
                    val cur = lines[i]
                    val cIdx = cur.indexOf(closeToken)
                    if (cIdx >= 0) {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(cur.substring(0, cIdx))
                        i++
                        break
                    } else {
                        if (sb.isNotEmpty()) sb.append(' ')
                        sb.append(cur.trim())
                        i++
                    }
                }
                val content = sb.toString().trim()
                if (content.isNotEmpty()) {
                    blocks.add(RichBlock.MathBlock(content))
                }
                continue
            }
        }

        // 2b. Standalone single-$ or \(...\) equation line -> render as MathFormulaCard
        val standaloneMath = extractStandaloneFormulaIfApplicable(trimmed)
        if (standaloneMath != null) {
            blocks.add(RichBlock.MathBlock(standaloneMath))
            i++
            continue
        }

        // 3. Divider --- or ***
        if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
            blocks.add(RichBlock.Divider)
            i++
            continue
        }

        // 4. Headings # ## ###
        val headingMatch = Regex("^(#{1,4})\\s+(.+)$").find(trimmed)
        if (headingMatch != null) {
            blocks.add(
                RichBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2].trim()
                )
            )
            i++
            continue
        }

        // 5. Markdown Table | a | b |
        if (trimmed.startsWith("|") && trimmed.endsWith("|")) {
            val tableRows = mutableListOf<List<String>>()
            while (i < lines.size) {
                val rowTrimmed = lines[i].trim()
                if (!rowTrimmed.startsWith("|") || !rowTrimmed.endsWith("|")) break
                val isSep = rowTrimmed.replace("|", "").replace("-", "").replace(":", "").isBlank()
                if (!isSep) {
                    val cells = rowTrimmed.trim('|').split('|').map { it.trim() }
                    tableRows.add(cells)
                }
                i++
            }
            if (tableRows.isNotEmpty()) {
                blocks.add(RichBlock.Table(tableRows))
            }
            continue
        }

        // 6. Bullet or Numbered List Item (also extracts embedded $$...$$ or \[...\])
        val bulletMatch = Regex("^[-*•]\\s+(.+)$").find(trimmed)
        if (bulletMatch != null) {
            splitLineWithEmbeddedDisplayMath(bulletMatch.groupValues[1].trim(), "•", blocks)
            i++
            continue
        }
        val numMatch = Regex("^(\\d+[.)])\\s+(.+)$").find(trimmed)
        if (numMatch != null) {
            splitLineWithEmbeddedDisplayMath(numMatch.groupValues[2].trim(), numMatch.groupValues[1], blocks)
            i++
            continue
        }

        // 7. Inline $$...$$ or \[...\] embedded inside a line -> split cleanly
        if (trimmed.contains("$$") || trimmed.contains("\\[")) {
            splitLineWithEmbeddedDisplayMath(trimmed, null, blocks)
            i++
            continue
        }

        // 8. Normal paragraph (merge consecutive normal lines until blank or special block)
        val paraSb = StringBuilder(trimmed)
        i++
        while (i < lines.size) {
            val nextTrimmed = lines[i].trim()
            if (nextTrimmed.isEmpty() ||
                nextTrimmed.startsWith("```") ||
                nextTrimmed.startsWith("$$") ||
                nextTrimmed.startsWith("\\[") ||
                extractStandaloneFormulaIfApplicable(nextTrimmed) != null ||
                nextTrimmed.startsWith("#") ||
                nextTrimmed.startsWith("|") ||
                nextTrimmed == "---" ||
                Regex("^[-*•]\\s+").containsMatchIn(nextTrimmed) ||
                Regex("^\\d+[.)]\\s+").containsMatchIn(nextTrimmed) ||
                nextTrimmed.contains("$$") ||
                nextTrimmed.contains("\\[")
            ) {
                break
            }
            paraSb.append('\n').append(nextTrimmed)
            i++
        }
        blocks.add(RichBlock.Paragraph(paraSb.toString()))
    }

    return blocks
}

internal data class RichAnnotatedResult(
    val text: AnnotatedString,
    val inlineFractions: Map<String, MathNode.Fraction>
)

internal fun buildRichAnnotatedString(rawInput: String, baseColor: Color): AnnotatedString {
    return buildRichAnnotatedResult(rawInput, baseColor).text
}

internal fun buildRichAnnotatedResult(rawInput: String, baseColor: Color): RichAnnotatedResult {
    val inlineFractions = LinkedHashMap<String, MathNode.Fraction>()
    val counter = intArrayOf(0)
    val annotated = buildRichAnnotatedInternal(rawInput, baseColor, inlineFractions, counter)
    return RichAnnotatedResult(annotated, inlineFractions)
}

private fun buildRichAnnotatedInternal(
    rawInput: String,
    baseColor: Color,
    inlineFractions: MutableMap<String, MathNode.Fraction>,
    counter: IntArray
): AnnotatedString {
    val raw = preprocessAiRawText(rawInput)
    return buildAnnotatedString {
        var idx = 0
        while (idx < raw.length) {
            // Escaped character like \$ or \% or \_
            if (raw[idx] == '\\' && idx + 1 < raw.length && raw[idx + 1] in charArrayOf('$', '%', '_', '{', '}', '*')) {
                append(raw[idx + 1])
                idx += 2
                continue
            }

            // Inline math \( ... \)
            if (raw.startsWith("\\(", idx)) {
                val end = raw.indexOf("\\)", idx + 2)
                if (end > idx + 2) {
                    val mathRaw = raw.substring(idx + 2, end)
                    appendInlineMath(mathRaw, inlineFractions, counter)
                    idx = end + 2
                    continue
                }
            }

            // Inline math $ ... $
            if (raw[idx] == '$' && (idx + 1 >= raw.length || raw[idx + 1] != '$')) {
                val end = findClosingSingleDollar(raw, idx + 1)
                if (end > idx + 1) {
                    val mathRaw = raw.substring(idx + 1, end)
                    appendInlineMath(mathRaw, inlineFractions, counter)
                    idx = end + 1
                    continue
                }
            }

            // Inline bold **...** or __...__
            if (raw.startsWith("**", idx) || raw.startsWith("__", idx)) {
                val delim = raw.substring(idx, idx + 2)
                val end = raw.indexOf(delim, idx + 2)
                if (end > idx + 2) {
                    val inner = raw.substring(idx + 2, end)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = baseColor))
                    append(buildRichAnnotatedInternal(inner, baseColor, inlineFractions, counter))
                    pop()
                    idx = end + 2
                    continue
                }
            }

            // Inline code `...` (ignore unmatched backticks so formulas never break)
            if (raw[idx] == '`') {
                val end = raw.indexOf('`', idx + 1)
                if (end > idx + 1 && !raw.substring(idx + 1, end).contains('\n')) {
                    val codeContent = raw.substring(idx + 1, end)
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = CyanGlow,
                            background = CardSurfaceDark
                        )
                    )
                    append(" ${convertLatexToReadableInlineIfFormula(codeContent)} ")
                    pop()
                    idx = end + 1
                    continue
                } else {
                    append('′')
                    idx++
                    continue
                }
            }

            // Inline italic *...* (only when not a lone multiplication sign like 2 * 2)
            if (raw[idx] == '*' && idx + 1 < raw.length && !raw[idx + 1].isWhitespace()) {
                val end = raw.indexOf('*', idx + 1)
                if (end > idx + 1 && !raw[end - 1].isWhitespace() && !raw.substring(idx + 1, end).contains('\n')) {
                    val inner = raw.substring(idx + 1, end)
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(buildRichAnnotatedInternal(inner, baseColor, inlineFractions, counter))
                    pop()
                    idx = end + 1
                    continue
                }
            }

            // Stray LaTeX command directly in normal text (e.g. \frac{1}{2}, \times, \pi)
            if (raw[idx] == '\\' && idx + 1 < raw.length && raw[idx + 1].isLetter()) {
                val cmdEnd = readCmdEnd(raw, idx)
                val cmd = raw.substring(idx + 1, cmdEnd)
                if (cmd in listOf("frac", "dfrac", "tfrac", "cfrac")) {
                    val afterNum = skipSpaces(raw, cmdEnd)
                    val (num, nextPos) = readBracedOrSingle(raw, afterNum)
                    val afterDen = skipSpaces(raw, nextPos)
                    val (den, endPos) = readBracedOrSingle(raw, afterDen)
                    val fracId = "frac_${counter[0]++}"
                    inlineFractions[fracId] = MathNode.Fraction(
                        parseLatexNodes(num),
                        parseLatexNodes(den)
                    )
                    appendInlineContent(fracId, "($num/$den)")
                    idx = endPos
                    continue
                }
                val (converted, nextPos) = consumeInlineLatexFragment(raw, idx)
                pushStyle(SpanStyle(color = Color(0xFFE0F2FE), fontWeight = FontWeight.Medium))
                append(converted)
                pop()
                idx = nextPos
                continue
            }

            append(raw[idx])
            idx++
        }
    }
}

private fun readCmdEnd(raw: String, start: Int): Int {
    var i = start + 1
    while (i < raw.length && raw[i].isLetter()) i++
    return i
}

private fun convertLatexToReadableInlineIfFormula(text: String): String {
    return if (text.contains('\\') || text.contains('^') || text.contains('_')) {
        convertLatexToReadableInline(text)
    } else {
        text
    }
}

private fun AnnotatedString.Builder.appendInlineMath(
    mathRaw: String,
    inlineFractions: MutableMap<String, MathNode.Fraction>,
    counter: IntArray
) {
    val cleanInput = preprocessAiRawText(mathRaw).trim()
    pushStyle(
        SpanStyle(
            color = Color(0xFFBAE6FD),
            fontWeight = FontWeight.SemiBold
        )
    )
    var i = 0
    while (i < cleanInput.length) {
        val ch = cleanInput[i]
        if (ch == '\\') {
            if (i + 1 < cleanInput.length && cleanInput[i + 1].isLetter()) {
                val cmdEnd = readCmdEnd(cleanInput, i)
                val cmd = cleanInput.substring(i + 1, cmdEnd)
                if (cmd in listOf("frac", "dfrac", "tfrac", "cfrac")) {
                    val afterNum = skipSpaces(cleanInput, cmdEnd)
                    val (num, nextPos) = readBracedOrSingle(cleanInput, afterNum)
                    val afterDen = skipSpaces(cleanInput, nextPos)
                    val (den, endPos) = readBracedOrSingle(cleanInput, afterDen)
                    val fracId = "frac_${counter[0]++}"
                    inlineFractions[fracId] = MathNode.Fraction(
                        parseLatexNodes(num),
                        parseLatexNodes(den)
                    )
                    appendInlineContent(fracId, "($num/$den)")
                    i = endPos
                    continue
                }
            }
            val (converted, nextPos) = consumeInlineLatexFragment(cleanInput, i)
            appendStyledInlineScripts(converted)
            i = nextPos
        } else if ((ch == '^' || ch == '_') && i + 1 < cleanInput.length) {
            val isSup = ch == '^'
            val shift = if (isSup) BaselineShift.Superscript else BaselineShift.Subscript
            val (content, endIdx) = readBracedOrSingle(cleanInput, i + 1)
            pushStyle(SpanStyle(baselineShift = shift, fontSize = 11.sp))
            append(convertLatexToReadableInline(content))
            pop()
            i = endIdx
        } else if (ch == '{' || ch == '}') {
            i++
        } else if (ch == '&') {
            append(' ')
            i++
        } else if (ch == '\'' || ch == '`') {
            append('′')
            i++
        } else {
            append(ch)
            i++
        }
    }
    pop()
}

private fun AnnotatedString.Builder.appendStyledInlineScripts(text: String) {
    var i = 0
    while (i < text.length) {
        if ((text[i] == '^' || text[i] == '_') && i + 1 < text.length) {
            val isSup = text[i] == '^'
            val shift = if (isSup) BaselineShift.Superscript else BaselineShift.Subscript
            val (content, endIdx) = readBracedOrSingle(text, i + 1)
            pushStyle(SpanStyle(baselineShift = shift, fontSize = 11.sp))
            append(content)
            pop()
            i = endIdx
        } else {
            append(text[i])
            i++
        }
    }
}

private fun findClosingSingleDollar(raw: String, start: Int): Int {
    if (start >= raw.length || raw[start].isWhitespace()) return -1
    var i = start
    while (i < raw.length) {
        if (raw[i] == '\n' && i + 1 < raw.length && raw[i + 1] == '\n') return -1
        if (raw[i] == '\\') {
            i += 2
            continue
        }
        if (raw[i] == '$' && (i + 1 >= raw.length || raw[i + 1] != '$')) {
            return if (i > start && !raw[i - 1].isWhitespace()) i else -1
        }
        i++
    }
    return -1
}

private fun readBracedOrSingle(text: String, pos: Int): Pair<String, Int> {
    if (pos >= text.length) return "" to pos
    if (text[pos] == '{') {
        var depth = 0
        var i = pos
        while (i < text.length) {
            if (text[i] == '{') depth++
            else if (text[i] == '}') {
                depth--
                if (depth == 0) {
                    return text.substring(pos + 1, i) to (i + 1)
                }
            }
            i++
        }
        return text.substring(pos + 1) to text.length
    }
    return text[pos].toString() to (pos + 1)
}

private fun consumeInlineLatexFragment(raw: String, start: Int): Pair<String, Int> {
    if (start + 1 >= raw.length) return "" to raw.length
    var i = start + 1
    if (!raw[i].isLetter()) {
        val ch = raw[i]
        val sym = when (ch) {
            ',', ';', ':', '!' -> " "
            '\\' -> " "
            else -> ch.toString()
        }
        return sym to (i + 1)
    }
    while (i < raw.length && raw[i].isLetter()) i++
    val cmd = raw.substring(start + 1, i)
    if (cmd in listOf("frac", "dfrac", "tfrac", "cfrac")) {
        val afterNum = skipSpaces(raw, i)
        val (num, nextPos) = readBracedOrSingle(raw, afterNum)
        val afterDen = skipSpaces(raw, nextPos)
        val (den, endPos) = readBracedOrSingle(raw, afterDen)
        return formatInlineFraction(convertLatexToReadableInline(num), convertLatexToReadableInline(den)) to endPos
    }
    if (cmd == "binom") {
        val afterN = skipSpaces(raw, i)
        val (n, nextPos) = readBracedOrSingle(raw, afterN)
        val afterK = skipSpaces(raw, nextPos)
        val (k, endPos) = readBracedOrSingle(raw, afterK)
        return "(${convertLatexToReadableInline(n)}; ${convertLatexToReadableInline(k)})" to endPos
    }
    if (cmd == "SI" || cmd == "qty") {
        val afterVal = skipSpaces(raw, i)
        val (valueStr, nextPos) = readBracedOrSingle(raw, afterVal)
        val afterUnit = skipSpaces(raw, nextPos)
        val (unitStr, endPos) = readBracedOrSingle(raw, afterUnit)
        return "${convertLatexToReadableInline(valueStr)} ${convertLatexToReadableInline(unitStr)}" to endPos
    }
    if (cmd == "unit") {
        val afterUnit = skipSpaces(raw, i)
        val (unitStr, endPos) = readBracedOrSingle(raw, afterUnit)
        return convertLatexToReadableInline(unitStr) to endPos
    }
    if (cmd == "begin") {
        val afterEnv = skipSpaces(raw, i)
        val (env, nextPos) = readBracedOrSingle(raw, afterEnv)
        if (env.trim().startsWith("cases")) {
            val endTag = "\\end{$env}"
            val endIdx = raw.indexOf(endTag, nextPos)
            if (endIdx >= nextPos) {
                val body = raw.substring(nextPos, endIdx)
                val rows = body.split("\\\\").map { convertLatexToReadableInline(it) }.filter { it.isNotEmpty() }
                return "{ ${rows.joinToString("; ")} }" to (endIdx + endTag.length)
            }
        }
        return "" to nextPos
    }
    if (cmd == "end") {
        val afterEnv = skipSpaces(raw, i)
        val (_, endPos) = readBracedOrSingle(raw, afterEnv)
        return "" to endPos
    }
    if (cmd == "sqrt") {
        var cur = skipSpaces(raw, i)
        var rootIdx: String? = null
        if (cur < raw.length && raw[cur] == '[') {
            val closeBracket = raw.indexOf(']', cur + 1)
            if (closeBracket > cur) {
                rootIdx = convertLatexToReadableInline(raw.substring(cur + 1, closeBracket))
                cur = skipSpaces(raw, closeBracket + 1)
            }
        }
        val (rad, endPos) = readBracedOrSingle(raw, cur)
        val cleanRad = convertLatexToReadableInline(rad)
        val prefix = when (rootIdx) {
            null, "", "2" -> "√"
            "3" -> "∛"
            "4" -> "∜"
            else -> "($rootIdx)√"
        }
        return "$prefix($cleanRad)" to endPos
    }
    if (cmd in listOf("text", "mathrm", "mathbf", "mathit", "mathsf", "mathtt", "operatorname", "boxed", "fbox", "framebox", "mbox", "textbf", "textit", "emph", "boldsymbol", "underline", "hat", "bar", "tilde", "vec", "overrightarrow", "overleftarrow", "overline")) {
        val after = skipSpaces(raw, i)
        val (inner, endPos) = readBracedOrSingle(raw, after)
        return convertLatexToReadableInline(inner) to endPos
    }
    if (cmd == "mathbb") {
        val after = skipSpaces(raw, i)
        val (inner, endPos) = readBracedOrSingle(raw, after)
        val bb = mapMathbb(inner)
        return bb to endPos
    }
    if (cmd in listOf("left", "right", "displaystyle", "textstyle", "scriptstyle", "limits", "nolimits")) {
        var next = i
        if ((cmd == "left" || cmd == "right") && next < raw.length && raw[next] == '.') next++
        return "" to next
    }
    val mapped = latexSymbolMap[cmd] ?: cmd
    var nextPos = i
    if (cmd in prefixSymbolCmds && nextPos + 1 < raw.length && raw[nextPos] == ' ' && raw[nextPos + 1].isLetterOrDigit()) {
        nextPos++
    }
    return mapped to nextPos
}

private val prefixSymbolCmds = setOf("Delta", "angle", "measuredangle", "triangle", "partial", "nabla", "hbar")

private fun mapMathbb(inner: String): String = when (inner.trim()) {
    "R" -> "ℝ"
    "N" -> "ℕ"
    "Z" -> "ℤ"
    "Q" -> "ℚ"
    "C" -> "ℂ"
    else -> inner
}

internal fun convertLatexToReadableInline(latex: String): String {
    var result = preprocessAiRawText(latex).trim()
    val sb = StringBuilder()
    var i = 0
    while (i < result.length) {
        if (result[i] == '\\') {
            val (converted, nextPos) = consumeInlineLatexFragment(result, i)
            sb.append(converted)
            i = nextPos
        } else if (result[i] == '{' || result[i] == '}') {
            val isScriptBrace = i > 0 && (result[i - 1] == '^' || result[i - 1] == '_')
            if (isScriptBrace) {
                val (inner, endIdx) = readBracedOrSingle(result, i)
                sb.append('{').append(convertLatexToReadableInline(inner)).append('}')
                i = endIdx
            } else {
                i++
            }
        } else if (result[i] == '&') {
            sb.append(' ')
            i++
        } else if (result[i] == '\'' || result[i] == '`') {
            sb.append('′')
            i++
        } else {
            sb.append(result[i])
            i++
        }
    }
    result = sb.toString()
    return result.replace(Regex("\\s+"), " ").trim()
}

private fun formatInlineFraction(num: String, den: String): String {
    val n = if (num.any { it in charArrayOf('+', '-', ' ') }) "($num)" else num
    val d = if (den.any { it in charArrayOf('+', '-', ' ') }) "($den)" else den
    return "$n⁄$d"
}

private fun skipSpaces(s: String, start: Int): Int {
    var i = start
    while (i < s.length && s[i].isWhitespace()) i++
    return i
}

// --- AST for Display MathFormulaCard & Inline Fractions ---

enum class OverlineStyle {
    VECTOR,
    BAR,
    HAT,
    TILDE
}

sealed class MathNode {
    data class Text(val value: String) : MathNode()
    data class Fraction(val numerator: List<MathNode>, val denominator: List<MathNode>) : MathNode()
    data class Sqrt(val index: List<MathNode>?, val radicand: List<MathNode>) : MathNode()
    data class Script(val base: MathNode?, val sup: List<MathNode>?, val sub: List<MathNode>?) : MathNode()
    data class Group(val children: List<MathNode>) : MathNode()
    data class Overline(val children: List<MathNode>, val style: OverlineStyle) : MathNode()
    data class Cases(val rows: List<List<MathNode>>) : MathNode()
}

internal fun parseLatexNodes(input: String): List<MathNode> {
    val clean = preprocessAiRawText(input)
    val (nodes, _) = parseLatexRange(clean, 0, stopChar = null)
    return nodes
}

private fun parseLatexRange(input: String, startPos: Int, stopChar: Char?): Pair<List<MathNode>, Int> {
    val nodes = mutableListOf<MathNode>()
    var i = startPos
    val textBuf = StringBuilder()

    fun flushText() {
        if (textBuf.isNotEmpty()) {
            nodes.add(MathNode.Text(textBuf.toString()))
            textBuf.clear()
        }
    }

    while (i < input.length) {
        val ch = input[i]
        if (stopChar != null && ch == stopChar) {
            flushText()
            return nodes to (i + 1)
        }

        if (ch == '{') {
            flushText()
            val (inner, nextIdx) = parseLatexRange(input, i + 1, '}')
            nodes.add(MathNode.Group(inner))
            i = nextIdx
            continue
        }

        if (ch == '^' || ch == '_') {
            flushText()
            val isSup = ch == '^'
            val prevNode = if (nodes.isNotEmpty()) nodes.removeAt(nodes.lastIndex) else null
            // If prevNode is a multi-char Text, split off only the last character as the script base
            val (basePrefix, scriptBase) = if (prevNode is MathNode.Text && prevNode.value.length > 1) {
                val trimmed = prevNode.value
                MathNode.Text(trimmed.dropLast(1)) to MathNode.Text(trimmed.takeLast(1))
            } else {
                null to prevNode
            }
            if (basePrefix != null) nodes.add(basePrefix)

            val nextPos = skipSpaces(input, i + 1)
            val (scriptNodes, afterScript) = parseSingleArgument(input, nextPos)

            if (scriptBase is MathNode.Script) {
                nodes.add(
                    if (isSup) scriptBase.copy(sup = scriptNodes)
                    else scriptBase.copy(sub = scriptNodes)
                )
            } else {
                nodes.add(
                    MathNode.Script(
                        base = scriptBase,
                        sup = if (isSup) scriptNodes else null,
                        sub = if (!isSup) scriptNodes else null
                    )
                )
            }
            i = afterScript
            continue
        }

        if (ch == '\\') {
            if (i + 1 < input.length && !input[i + 1].isLetter()) {
                val sym = input[i + 1]
                when (sym) {
                    ',', ';', ':', '!' -> textBuf.append(' ')
                    '\\' -> {
                        flushText()
                        nodes.add(MathNode.Text("  "))
                    }
                    else -> textBuf.append(sym)
                }
                i += 2
                continue
            }

            var endCmd = i + 1
            while (endCmd < input.length && input[endCmd].isLetter()) endCmd++
            val cmd = input.substring(i + 1, endCmd)

            when (cmd) {
                "frac", "dfrac", "tfrac", "cfrac" -> {
                    flushText()
                    val pos1 = skipSpaces(input, endCmd)
                    val (num, afterNum) = parseSingleArgument(input, pos1)
                    val pos2 = skipSpaces(input, afterNum)
                    val (den, afterDen) = parseSingleArgument(input, pos2)
                    nodes.add(MathNode.Fraction(num, den))
                    i = afterDen
                    continue
                }
                "binom" -> {
                    flushText()
                    val pos1 = skipSpaces(input, endCmd)
                    val (n, afterN) = parseSingleArgument(input, pos1)
                    val pos2 = skipSpaces(input, afterN)
                    val (k, afterK) = parseSingleArgument(input, pos2)
                    nodes.add(MathNode.Text("("))
                    nodes.addAll(n)
                    nodes.add(MathNode.Text("; "))
                    nodes.addAll(k)
                    nodes.add(MathNode.Text(")"))
                    i = afterK
                    continue
                }
                "SI", "qty" -> {
                    flushText()
                    val pos1 = skipSpaces(input, endCmd)
                    val (valNodes, afterVal) = parseSingleArgument(input, pos1)
                    val pos2 = skipSpaces(input, afterVal)
                    val (unitNodes, afterUnit) = parseSingleArgument(input, pos2)
                    nodes.addAll(valNodes)
                    nodes.add(MathNode.Text(" "))
                    nodes.addAll(unitNodes)
                    i = afterUnit
                    continue
                }
                "unit" -> {
                    flushText()
                    val pos1 = skipSpaces(input, endCmd)
                    val (unitNodes, afterUnit) = parseSingleArgument(input, pos1)
                    nodes.addAll(unitNodes)
                    i = afterUnit
                    continue
                }
                "begin" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (env, afterEnv) = readBracedOrSingle(input, pos)
                    if (env.trim().startsWith("cases")) {
                        val endTag = "\\end{$env}"
                        val endIdx = input.indexOf(endTag, afterEnv)
                        val body = if (endIdx >= afterEnv) {
                            input.substring(afterEnv, endIdx)
                        } else {
                            input.substring(afterEnv)
                        }
                        val rowRawList = splitCasesRows(body)
                        val parsedRows = rowRawList.map { parseLatexRange(it.trim(), 0, null).first }
                            .filter { it.isNotEmpty() }
                        if (parsedRows.isNotEmpty()) {
                            nodes.add(MathNode.Cases(parsedRows))
                        }
                        i = if (endIdx >= afterEnv) endIdx + endTag.length else input.length
                    } else {
                        i = afterEnv
                    }
                    continue
                }
                "end" -> {
                    val pos = skipSpaces(input, endCmd)
                    val (_, afterEnv) = readBracedOrSingle(input, pos)
                    i = afterEnv
                    continue
                }
                "sqrt" -> {
                    flushText()
                    var cur = skipSpaces(input, endCmd)
                    var indexNodes: List<MathNode>? = null
                    if (cur < input.length && input[cur] == '[') {
                        val (idxParsed, afterIdx) = parseLatexRange(input, cur + 1, ']')
                        indexNodes = idxParsed
                        cur = skipSpaces(input, afterIdx)
                    }
                    val (radicand, afterRad) = parseSingleArgument(input, cur)
                    nodes.add(MathNode.Sqrt(indexNodes, radicand))
                    i = afterRad
                    continue
                }
                "vec", "overrightarrow", "overleftarrow" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = parseSingleArgument(input, pos)
                    nodes.add(MathNode.Overline(inner, style = OverlineStyle.VECTOR))
                    i = after
                    continue
                }
                "overline", "bar" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = parseSingleArgument(input, pos)
                    nodes.add(MathNode.Overline(inner, style = OverlineStyle.BAR))
                    i = after
                    continue
                }
                "hat" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = parseSingleArgument(input, pos)
                    nodes.add(MathNode.Overline(inner, style = OverlineStyle.HAT))
                    i = after
                    continue
                }
                "tilde" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = parseSingleArgument(input, pos)
                    nodes.add(MathNode.Overline(inner, style = OverlineStyle.TILDE))
                    i = after
                    continue
                }
                "boxed", "fbox", "framebox", "mbox", "boldsymbol", "underline", "mathrm", "mathbf", "mathit", "mathsf", "mathtt", "operatorname", "textbf", "textit", "emph" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = parseSingleArgument(input, pos)
                    nodes.add(MathNode.Group(inner))
                    i = after
                    continue
                }
                "mathbb" -> {
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = readBracedOrSingle(input, pos)
                    textBuf.append(mapMathbb(inner))
                    i = after
                    continue
                }
                "text" -> {
                    flushText()
                    val pos = skipSpaces(input, endCmd)
                    val (inner, after) = readBracedOrSingle(input, pos)
                    textBuf.append(inner)
                    i = after
                    continue
                }
                "left", "right" -> {
                    // Skip \left / \right modifier and let the following (, ), [, ], | render directly
                    i = skipSpaces(input, endCmd)
                    if (i < input.length && input[i] == '.') i++
                    continue
                }
                "displaystyle", "textstyle", "scriptstyle", "limits", "nolimits" -> {
                    i = skipSpaces(input, endCmd)
                    continue
                }
                else -> {
                    val mapped = latexSymbolMap[cmd]
                    if (mapped != null) {
                        textBuf.append(mapped)
                    } else {
                        textBuf.append(cmd)
                    }
                    var nextPos = endCmd
                    if (cmd in prefixSymbolCmds && nextPos + 1 < input.length && input[nextPos] == ' ' && input[nextPos + 1].isLetterOrDigit()) {
                        nextPos++
                    }
                    i = nextPos
                    continue
                }
            }
        }

        if (ch == '\n' || ch == '\r' || ch == '&') {
            textBuf.append(' ')
            i++
            continue
        }

        if (ch == '\'' || ch == '`') {
            textBuf.append('′')
            i++
            continue
        }

        textBuf.append(ch)
        i++
    }

    flushText()
    return nodes to i
}

private fun splitCasesRows(body: String): List<String> {
    val rows = mutableListOf<String>()
    val cur = StringBuilder()
    var depth = 0
    var i = 0
    while (i < body.length) {
        val ch = body[i]
        if (ch == '{') {
            depth++
            cur.append(ch)
            i++
        } else if (ch == '}') {
            if (depth > 0) depth--
            cur.append(ch)
            i++
        } else if (depth == 0 && body.startsWith("\\\\", i)) {
            rows.add(cur.toString())
            cur.clear()
            i += 2
        } else {
            cur.append(ch)
            i++
        }
    }
    if (cur.isNotEmpty()) {
        rows.add(cur.toString())
    }
    return rows
}

private fun parseSingleArgument(input: String, pos: Int): Pair<List<MathNode>, Int> {
    if (pos >= input.length) return emptyList<MathNode>() to pos
    if (input[pos] == '{') {
        return parseLatexRange(input, pos + 1, '}')
    }
    if (input[pos] == '\\') {
        var endCmd = pos + 1
        while (endCmd < input.length && input[endCmd].isLetter()) endCmd++
        val cmd = input.substring(pos + 1, endCmd)
        if (cmd == "mathbb") {
            val next = skipSpaces(input, endCmd)
            val (inner, after) = readBracedOrSingle(input, next)
            return listOf(MathNode.Text(mapMathbb(inner))) to after
        }
        if (cmd in listOf("boxed", "fbox", "framebox", "mbox", "text", "mathrm", "mathbf", "mathit", "mathsf", "mathtt", "operatorname", "boldsymbol", "underline", "textbf", "textit", "emph")) {
            val next = skipSpaces(input, endCmd)
            return parseSingleArgument(input, next)
        }
        val mapped = latexSymbolMap[cmd] ?: cmd
        return listOf(MathNode.Text(mapped)) to endCmd
    }
    val rawCh = input[pos]
    val outCh = if (rawCh == '\'' || rawCh == '`') "′" else rawCh.toString()
    return listOf(MathNode.Text(outCh)) to (pos + 1)
}

private val latexSymbolMap = mapOf(
    "times" to "×",
    "cdot" to "·",
    "ast" to "·",
    "bullet" to "•",
    "div" to ":",
    "colon" to ":",
    "pm" to "±",
    "mp" to "∓",
    "neq" to "≠",
    "ne" to "≠",
    "leq" to "≤",
    "le" to "≤",
    "leqslant" to "≤",
    "geq" to "≥",
    "ge" to "≥",
    "geqslant" to "≥",
    "ll" to "≪",
    "gg" to "≫",
    "approx" to "≈",
    "simeq" to "≃",
    "cong" to "≅",
    "equiv" to "≡",
    "sim" to "~",
    "propto" to "∝",
    "infty" to "∞",
    "to" to "→",
    "rightarrow" to "→",
    "longrightarrow" to "→",
    "leftarrow" to "←",
    "longleftarrow" to "←",
    "leftrightarrow" to "↔",
    "longleftrightarrow" to "↔",
    "Rightarrow" to "⇒",
    "Leftarrow" to "⇐",
    "Leftrightarrow" to "⇔",
    "implies" to "⇒",
    "iff" to "⇔",
    "uparrow" to "↑",
    "downarrow" to "↓",
    "rightleftharpoons" to "⇌",
    "mapsto" to "↦",
    "prime" to "′",
    "degree" to "°",
    "circ" to "°",
    "textdegree" to "°",
    "celsius" to "°C",
    "ohm" to "Ω",
    "micro" to "μ",
    "hbar" to "ℏ",
    "ell" to "ℓ",
    "AA" to "Å",
    "angle" to "∠",
    "measuredangle" to "∡",
    "triangle" to "△",
    "perp" to "⊥",
    "parallel" to "∥",
    "nparallel" to "∦",
    "square" to "□",
    "odot" to "⊙",
    "sum" to "∑",
    "prod" to "∏",
    "int" to "∫",
    "iint" to "∬",
    "iiint" to "∭",
    "oint" to "∮",
    "partial" to "∂",
    "nabla" to "∇",
    "in" to "∈",
    "notin" to "∉",
    "ni" to "∋",
    "subset" to "⊂",
    "subseteq" to "⊆",
    "supset" to "⊃",
    "supseteq" to "⊇",
    "cup" to "∪",
    "cap" to "∩",
    "setminus" to "\\",
    "emptyset" to "∅",
    "varnothing" to "∅",
    "forall" to "∀",
    "exists" to "∃",
    "nexists" to "∄",
    "therefore" to "∴",
    "because" to "∵",
    "land" to "∧",
    "wedge" to "∧",
    "lor" to "∨",
    "vee" to "∨",
    "neg" to "¬",
    "lnot" to "¬",
    "mid" to "|",
    "dots" to "…",
    "ldots" to "…",
    "cdots" to "⋯",
    "quad" to "  ",
    "qquad" to "    ",
    "alpha" to "α",
    "beta" to "β",
    "gamma" to "γ",
    "delta" to "δ",
    "Delta" to "Δ",
    "epsilon" to "ε",
    "varepsilon" to "ε",
    "zeta" to "ζ",
    "eta" to "η",
    "theta" to "θ",
    "vartheta" to "θ",
    "Theta" to "Θ",
    "iota" to "ι",
    "kappa" to "κ",
    "lambda" to "λ",
    "Lambda" to "Λ",
    "mu" to "μ",
    "nu" to "ν",
    "xi" to "ξ",
    "pi" to "π",
    "Pi" to "Π",
    "rho" to "ρ",
    "varrho" to "ρ",
    "sigma" to "σ",
    "varsigma" to "ς",
    "Sigma" to "Σ",
    "tau" to "τ",
    "upsilon" to "υ",
    "phi" to "φ",
    "varphi" to "φ",
    "Phi" to "Φ",
    "chi" to "χ",
    "psi" to "ψ",
    "Psi" to "Ψ",
    "omega" to "ω",
    "Omega" to "Ω",
    "sin" to "sin",
    "cos" to "cos",
    "tan" to "tg",
    "tg" to "tg",
    "ctg" to "ctg",
    "cot" to "ctg",
    "arcsin" to "arcsin",
    "arccos" to "arccos",
    "arctan" to "arctg",
    "arctg" to "arctg",
    "sinh" to "sh",
    "cosh" to "ch",
    "tanh" to "th",
    "exp" to "exp",
    "det" to "det",
    "mod" to "mod",
    "gcd" to "НОД",
    "lcm" to "НОК",
    "log" to "log",
    "ln" to "ln",
    "lg" to "lg",
    "lim" to "lim",
    "max" to "max",
    "min" to "min",
    "const" to "const"
)
