package com.example.data.python

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class PythonMatplotlibAdapter(val state: PlotCanvasState = PlotCanvasState()) {

    private fun parseColorArg(v: PyValue?): String? {
        if (v == null || v is PyNone) return null
        if (v is PyString) return v.value
        return null
    }

    private fun parseFloatArg(v: PyValue?, defaultVal: Float): Float {
        if (v == null || v is PyNone) return defaultVal
        return PyStdlib.asDouble(v).toFloat()
    }

    private fun parseTuple2(v: PyValue): Pair<Double, Double> {
        val seq = PyStdlib.asIterable(v)
        if (seq.size < 2) throw PythonRuntimeException("Ожидалась пара координат (x, y)")
        return PyStdlib.asDouble(seq[0]) to PyStdlib.asDouble(seq[1])
    }

    private fun parseFormatString(fmt: String): Triple<String?, String?, String?> {
        // Returns (color, lineStyle, marker)
        var color: String? = null
        var lineStyle: String? = null
        var marker: String? = null

        var i = 0
        while (i < fmt.length) {
            when {
                fmt.startsWith("--", i) -> { lineStyle = "--"; i += 2 }
                fmt.startsWith("-.", i) -> { lineStyle = "-."; i += 2 }
                fmt[i] == '-' -> { lineStyle = "-"; i++ }
                fmt[i] == ':' -> { lineStyle = ":"; i++ }
                fmt[i] in charArrayOf('b', 'g', 'r', 'c', 'm', 'y', 'k', 'w') -> {
                    color = fmt[i].toString(); i++
                }
                fmt[i] in charArrayOf('o', 's', '^', 'x', '+', '.', '*', 'v', 'd', 'D') -> {
                    marker = when (fmt[i]) {
                        '.', '*', 'v', 'd', 'D' -> "o"
                        else -> fmt[i].toString()
                    }
                    i++
                }
                else -> i++
            }
        }
        if (marker != null && lineStyle == null) {
            lineStyle = "none"
        }
        return Triple(color, lineStyle, marker)
    }

    private fun parseLineSeriesCall(pos: List<PyValue>, kw: Map<String, PyValue>): PlotCommand.LineSeries {
        var fmtColor: String? = null
        var fmtLs: String? = null
        var fmtMarker: String? = null

        val xs: DoubleArray
        val ys: DoubleArray
        var nextPosIdx = 0

        if (pos.size >= 2 && pos[1] !is PyString) {
            xs = PyStdlib.asDoubleArray(pos[0])
            ys = PyStdlib.asDoubleArray(pos[1])
            nextPosIdx = 2
        } else if (pos.isNotEmpty()) {
            ys = PyStdlib.asDoubleArray(pos[0])
            xs = DoubleArray(ys.size) { it.toDouble() }
            nextPosIdx = 1
        } else {
            xs = doubleArrayOf()
            ys = doubleArrayOf()
        }

        if (nextPosIdx < pos.size && pos[nextPosIdx] is PyString) {
            val parsed = parseFormatString((pos[nextPosIdx] as PyString).value)
            fmtColor = parsed.first
            fmtLs = parsed.second
            fmtMarker = parsed.third
        }

        val color = parseColorArg(kw["color"] ?: kw["c"]) ?: fmtColor
        val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: fmtLs ?: "-"
        val marker = (kw["marker"])?.let { PyStdlib.reprString(it) } ?: fmtMarker
        val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.4f)
        val ms = parseFloatArg(kw["markersize"] ?: kw["ms"], 6f)
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        val alpha = parseFloatArg(kw["alpha"], 1f)
        if (!label.isNullOrBlank()) state.showLegend = true

        return PlotCommand.LineSeries(
            xs = xs,
            ys = ys,
            color = color,
            strokeWidth = lw,
            lineStyle = ls,
            marker = marker,
            markerSize = ms,
            label = label,
            alpha = alpha
        )
    }

    private fun addScatter(pos: List<PyValue>, kw: Map<String, PyValue>) {
        val xs = PyStdlib.asDoubleArray(pos[0])
        val ys = PyStdlib.asDoubleArray(pos[1])
        val sArg = kw["s"] ?: pos.getOrNull(2)
        val sizes = sArg?.let {
            if (it is PyArray || it is PyList) PyStdlib.asDoubleArray(it)
            else DoubleArray(xs.size) { _ -> PyStdlib.asDouble(it) }
        }
        val color = parseColorArg(kw["color"] ?: kw["c"])
        val marker = kw["marker"]?.let { PyStdlib.reprString(it) } ?: "o"
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        val alpha = parseFloatArg(kw["alpha"], 0.92f)
        if (!label.isNullOrBlank()) state.showLegend = true
        state.commands.add(PlotCommand.ScatterSeries(xs, ys, sizes, color, marker, label, alpha))
    }

    private fun addBar(pos: List<PyValue>, kw: Map<String, PyValue>, horizontal: Boolean) {
        val rawCat = PyStdlib.asIterable(pos[0])
        val lengths = PyStdlib.asDoubleArray(pos[1])
        val allStrings = rawCat.any { it is PyString }
        val positions: DoubleArray
        if (allStrings) {
            val labels = rawCat.map { PyStdlib.reprString(it) }
            positions = DoubleArray(labels.size) { it.toDouble() }
            if (horizontal) {
                state.customYTicks = positions
                state.customYTickLabels = labels
            } else {
                state.customXTicks = positions
                state.customXTickLabels = labels
            }
        } else {
            positions = DoubleArray(rawCat.size) { PyStdlib.asDouble(rawCat[it]) }
        }

        val widthVal = (kw["width"] ?: kw["height"] ?: pos.getOrNull(2))?.let { PyStdlib.asDoubleArray(it) }
        val widths = DoubleArray(positions.size) { i -> widthVal?.getOrNull(i) ?: widthVal?.firstOrNull() ?: 0.72 }
        val baseArg = (if (horizontal) kw["left"] else kw["bottom"])?.let { PyStdlib.asDoubleArray(it) }
        val bases = DoubleArray(positions.size) { i -> baseArg?.getOrNull(i) ?: baseArg?.firstOrNull() ?: 0.0 }
        val face = parseColorArg(kw["color"] ?: kw["facecolor"])
        val edge = parseColorArg(kw["edgecolor"])
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        val alpha = parseFloatArg(kw["alpha"], 0.88f)
        if (!label.isNullOrBlank()) state.showLegend = true

        state.commands.add(
            PlotCommand.BarSeries(
                positions = positions,
                lengths = lengths,
                widths = widths,
                baseOffsets = bases,
                horizontal = horizontal,
                facecolor = face,
                edgecolor = edge,
                label = label,
                alpha = alpha
            )
        )
    }

    private fun addHist(pos: List<PyValue>, kw: Map<String, PyValue>) {
        val data = PyStdlib.asDoubleArray(pos[0]).filter { it.isFinite() }
        if (data.isEmpty()) return
        val bins = (kw["bins"] ?: pos.getOrNull(1))?.let { PyStdlib.asInt(it).coerceIn(2, 60) } ?: 10
        val lo = data.minOrNull() ?: 0.0
        val hi = data.maxOrNull() ?: 1.0
        val span = max(1e-9, hi - lo)
        val step = span / bins
        val counts = DoubleArray(bins)
        val centers = DoubleArray(bins) { b -> lo + (b + 0.5) * step }
        val widths = DoubleArray(bins) { step * 0.92 }
        for (v in data) {
            val idx = ((v - lo) / step).toInt().coerceIn(0, bins - 1)
            counts[idx] += 1.0
        }
        val color = parseColorArg(kw["color"] ?: kw["facecolor"])
        val edge = parseColorArg(kw["edgecolor"]) ?: "#0F172A"
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        val alpha = parseFloatArg(kw["alpha"], 0.86f)
        if (!label.isNullOrBlank()) state.showLegend = true
        state.commands.add(
            PlotCommand.BarSeries(
                positions = centers,
                lengths = counts,
                widths = widths,
                baseOffsets = DoubleArray(bins),
                horizontal = false,
                facecolor = color,
                edgecolor = edge,
                label = label,
                alpha = alpha
            )
        )
    }

    private fun addPie(pos: List<PyValue>, kw: Map<String, PyValue>) {
        val values = PyStdlib.asDoubleArray(pos[0])
        val labels = kw["labels"]?.takeIf { it !is PyNone }?.let { PyStdlib.asStringList(it) } ?: emptyList()
        val colors = kw["colors"]?.takeIf { it !is PyNone }?.let { PyStdlib.asStringList(it) } ?: emptyList()
        val autopct = kw["autopct"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        val startAngle = kw["startangle"]?.let { PyStdlib.asDouble(it) } ?: 0.0
        val explode = kw["explode"]?.takeIf { it !is PyNone }?.let { PyStdlib.asDoubleArray(it) } ?: DoubleArray(0)
        state.commands.add(PlotCommand.PieChart(values, labels, colors, autopct, startAngle, explode))
    }

    private fun addFill(pos: List<PyValue>, kw: Map<String, PyValue>) {
        if (pos.size < 2) return
        val xs = PyStdlib.asDoubleArray(pos[0])
        val ys = PyStdlib.asDoubleArray(pos[1])
        val color = parseColorArg(kw["color"] ?: kw["facecolor"] ?: kw["fc"])
        val edge = parseColorArg(kw["edgecolor"] ?: kw["ec"])
        val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 1.8f)
        val alpha = parseFloatArg(kw["alpha"], 0.35f)
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        if (!label.isNullOrBlank()) state.showLegend = true
        state.commands.add(PlotCommand.FillPolygon(xs, ys, color, edge, lw, closed = true, label = label, alpha = alpha))
    }

    private fun addFillBetween(pos: List<PyValue>, kw: Map<String, PyValue>) {
        if (pos.size < 2) return
        val xs = PyStdlib.asDoubleArray(pos[0])
        val y1 = PyStdlib.asDoubleArray(pos[1])
        val y2Raw = pos.getOrNull(2) ?: kw["y2"]
        val y2 = if (y2Raw == null) DoubleArray(xs.size) { 0.0 }
        else {
            val arr = PyStdlib.asDoubleArray(y2Raw)
            if (arr.size == 1) DoubleArray(xs.size) { arr[0] } else arr
        }
        val n = minOf(xs.size, y1.size, y2.size)
        val polyX = DoubleArray(n * 2)
        val polyY = DoubleArray(n * 2)
        for (i in 0 until n) {
            polyX[i] = xs[i]
            polyY[i] = y1[i]
            polyX[n * 2 - 1 - i] = xs[i]
            polyY[n * 2 - 1 - i] = y2[i]
        }
        val color = parseColorArg(kw["color"] ?: kw["facecolor"])
        val alpha = parseFloatArg(kw["alpha"], 0.30f)
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        if (!label.isNullOrBlank()) state.showLegend = true
        state.commands.add(
            PlotCommand.FillPolygon(
                xs = polyX,
                ys = polyY,
                facecolor = color,
                edgecolor = "none",
                closed = true,
                label = label,
                alpha = alpha
            )
        )
    }

    private fun addArrow(pos: List<PyValue>, kw: Map<String, PyValue>) {
        val x = PyStdlib.asDouble(pos[0])
        val y = PyStdlib.asDouble(pos[1])
        val dx = PyStdlib.asDouble(pos[2])
        val dy = PyStdlib.asDouble(pos[3])
        val color = parseColorArg(kw["color"] ?: kw["fc"] ?: kw["facecolor"] ?: kw["ec"])
        val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"] ?: kw["width"], 2.2f)
        val alpha = parseFloatArg(kw["alpha"], 1f)
        val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
        state.commands.add(
            PlotCommand.ArrowCommand(
                x1 = x,
                y1 = y,
                x2 = x + dx,
                y2 = y + dy,
                color = color,
                strokeWidth = lw.coerceAtLeast(1.8f),
                label = label,
                alpha = alpha
            )
        )
    }

    private fun addText(pos: List<PyValue>, kw: Map<String, PyValue>) {
        val x = PyStdlib.asDouble(pos[0])
        val y = PyStdlib.asDouble(pos[1])
        val txt = PyStdlib.reprString(pos[2])
        val color = parseColorArg(kw["color"] ?: kw["c"])
        val fs = parseFloatArg(kw["fontsize"] ?: kw["size"], 13f)
        val ha = (kw["ha"] ?: kw["horizontalalignment"])?.let { PyStdlib.reprString(it) } ?: "left"
        val va = (kw["va"] ?: kw["verticalalignment"])?.let { PyStdlib.reprString(it) } ?: "baseline"
        val weight = (kw["fontweight"] ?: kw["weight"])?.let { PyStdlib.reprString(it).lowercase() }
        val bold = weight == "bold" || weight == "semibold"
        val boxed = kw.containsKey("bbox") && kw["bbox"] !is PyNone
        state.commands.add(PlotCommand.TextLabel(x, y, txt, color, fs, ha, va, bold, boxed))
    }

    private fun addAnnotate(pos: List<PyValue>, kw: Map<String, PyValue>) {
        val text = PyStdlib.reprString(pos[0])
        val xy = parseTuple2(kw["xy"] ?: pos[1])
        val xytext = (kw["xytext"] ?: pos.getOrNull(2))?.let { parseTuple2(it) } ?: xy

        val arrowProps = kw["arrowprops"] as? PyDict
        if (arrowProps != null) {
            val col = arrowProps.map.entries.firstOrNull { (k, _) ->
                PyStdlib.reprString(k) in listOf("color", "facecolor", "fc", "edgecolor", "ec")
            }?.value?.let { PyStdlib.reprString(it) } ?: parseColorArg(kw["color"])
            val style = arrowProps.map.entries.firstOrNull { (k, _) ->
                PyStdlib.reprString(k) == "arrowstyle"
            }?.value?.let { PyStdlib.reprString(it) } ?: "->"
            val doubleHeaded = "<->" in style
            val lw = arrowProps.map.entries.firstOrNull { (k, _) ->
                PyStdlib.reprString(k) in listOf("lw", "linewidth")
            }?.value?.let { PyStdlib.asDouble(it).toFloat() } ?: 2.2f
            state.commands.add(
                PlotCommand.ArrowCommand(
                    x1 = xytext.first,
                    y1 = xytext.second,
                    x2 = xy.first,
                    y2 = xy.second,
                    color = col,
                    strokeWidth = lw,
                    doubleHeaded = doubleHeaded
                )
            )
        }

        if (text.isNotEmpty()) {
            val color = parseColorArg(kw["color"] ?: kw["c"])
            val fs = parseFloatArg(kw["fontsize"] ?: kw["size"], 13f)
            val ha = (kw["ha"] ?: kw["horizontalalignment"])?.let { PyStdlib.reprString(it) } ?: "center"
            val va = (kw["va"] ?: kw["verticalalignment"])?.let { PyStdlib.reprString(it) } ?: "center"
            val weight = (kw["fontweight"] ?: kw["weight"])?.let { PyStdlib.reprString(it).lowercase() }
            val bold = weight == "bold" || weight == "semibold"
            val boxed = kw.containsKey("bbox") && kw["bbox"] !is PyNone
            state.commands.add(
                PlotCommand.TextLabel(
                    x = xytext.first,
                    y = xytext.second,
                    text = text,
                    color = color,
                    fontSize = fs,
                    ha = ha,
                    va = va,
                    bold = bold,
                    boxed = boxed
                )
            )
        }
    }

    private fun buildPatchObject(cmd: PlotCommand): PyObject {
        val obj = PyObject("Patch")
        obj.attrs["_cmd"] = PyObject("PlotCommandHolder").apply {
            // store command via lambda getter
        }
        patchRegistry[obj] = cmd
        return obj
    }

    private val patchRegistry = LinkedHashMap<PyObject, PlotCommand>()

    private fun buildAxesObject(): PyObject {
        val ax = PyObject("Axes")
        ax.attrs["plot"] = PyCallable("plot") { p, kw -> state.commands.add(parseLineSeriesCall(p, kw)); PyList() }
        ax.attrs["scatter"] = PyCallable("scatter") { p, kw -> addScatter(p, kw); PyNone }
        ax.attrs["bar"] = PyCallable("bar") { p, kw -> addBar(p, kw, horizontal = false); PyNone }
        ax.attrs["barh"] = PyCallable("barh") { p, kw -> addBar(p, kw, horizontal = true); PyNone }
        ax.attrs["hist"] = PyCallable("hist") { p, kw -> addHist(p, kw); PyNone }
        ax.attrs["pie"] = PyCallable("pie") { p, kw -> addPie(p, kw); PyNone }
        ax.attrs["fill"] = PyCallable("fill") { p, kw -> addFill(p, kw); PyNone }
        ax.attrs["fill_between"] = PyCallable("fill_between") { p, kw -> addFillBetween(p, kw); PyNone }
        ax.attrs["arrow"] = PyCallable("arrow") { p, kw -> addArrow(p, kw); PyNone }
        ax.attrs["text"] = PyCallable("text") { p, kw -> addText(p, kw); PyNone }
        ax.attrs["annotate"] = PyCallable("annotate") { p, kw -> addAnnotate(p, kw); PyNone }
        ax.attrs["axhline"] = PyCallable("axhline") { p, kw ->
            val y = (p.getOrNull(0) ?: kw["y"])?.let { PyStdlib.asDouble(it) } ?: 0.0
            val col = parseColorArg(kw["color"] ?: kw["c"])
            val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "--"
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 1.6f)
            val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
            if (!label.isNullOrBlank()) state.showLegend = true
            state.commands.add(PlotCommand.RefLine(true, y, col, lw, ls, label))
            PyNone
        }
        ax.attrs["axvline"] = PyCallable("axvline") { p, kw ->
            val x = (p.getOrNull(0) ?: kw["x"])?.let { PyStdlib.asDouble(it) } ?: 0.0
            val col = parseColorArg(kw["color"] ?: kw["c"])
            val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "--"
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 1.6f)
            val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
            if (!label.isNullOrBlank()) state.showLegend = true
            state.commands.add(PlotCommand.RefLine(false, x, col, lw, ls, label))
            PyNone
        }
        ax.attrs["hlines"] = PyCallable("hlines") { p, kw ->
            val y = PyStdlib.asDouble(p[0])
            val x1 = PyStdlib.asDouble(p[1])
            val x2 = PyStdlib.asDouble(p[2])
            val col = parseColorArg(kw["colors"] ?: kw["color"])
            val ls = (kw["linestyles"] ?: kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "-"
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.0f)
            state.commands.add(PlotCommand.LineSeries(doubleArrayOf(x1, x2), doubleArrayOf(y, y), col, lw, ls))
            PyNone
        }
        ax.attrs["vlines"] = PyCallable("vlines") { p, kw ->
            val x = PyStdlib.asDouble(p[0])
            val y1 = PyStdlib.asDouble(p[1])
            val y2 = PyStdlib.asDouble(p[2])
            val col = parseColorArg(kw["colors"] ?: kw["color"])
            val ls = (kw["linestyles"] ?: kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "-"
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.0f)
            state.commands.add(PlotCommand.LineSeries(doubleArrayOf(x, x), doubleArrayOf(y1, y2), col, lw, ls))
            PyNone
        }
        ax.attrs["add_patch"] = PyCallable("add_patch") { p, _ ->
            val obj = p.firstOrNull() as? PyObject
            if (obj != null) {
                patchRegistry[obj]?.let { state.commands.add(it) }
            }
            PyNone
        }
        ax.attrs["set_xlim"] = PyCallable("set_xlim") { p, _ ->
            if (p.size >= 2) {
                state.xMin = PyStdlib.asDouble(p[0])
                state.xMax = PyStdlib.asDouble(p[1])
            } else if (p.size == 1) {
                val pair = parseTuple2(p[0])
                state.xMin = pair.first
                state.xMax = pair.second
            }
            PyNone
        }
        ax.attrs["set_ylim"] = PyCallable("set_ylim") { p, _ ->
            if (p.size >= 2) {
                state.yMin = PyStdlib.asDouble(p[0])
                state.yMax = PyStdlib.asDouble(p[1])
            } else if (p.size == 1) {
                val pair = parseTuple2(p[0])
                state.yMin = pair.first
                state.yMax = pair.second
            }
            PyNone
        }
        ax.attrs["set_title"] = PyCallable("set_title") { p, _ ->
            if (p.isNotEmpty()) state.title = PyStdlib.reprString(p[0])
            PyNone
        }
        ax.attrs["set_xlabel"] = PyCallable("set_xlabel") { p, _ ->
            if (p.isNotEmpty()) state.xLabel = PyStdlib.reprString(p[0])
            PyNone
        }
        ax.attrs["set_ylabel"] = PyCallable("set_ylabel") { p, _ ->
            if (p.isNotEmpty()) state.yLabel = PyStdlib.reprString(p[0])
            PyNone
        }
        ax.attrs["set_xticks"] = PyCallable("set_xticks") { p, _ ->
            if (p.isNotEmpty()) state.customXTicks = PyStdlib.asDoubleArray(p[0])
            if (p.size >= 2) state.customXTickLabels = PyStdlib.asStringList(p[1])
            PyNone
        }
        ax.attrs["set_yticks"] = PyCallable("set_yticks") { p, _ ->
            if (p.isNotEmpty()) state.customYTicks = PyStdlib.asDoubleArray(p[0])
            if (p.size >= 2) state.customYTickLabels = PyStdlib.asStringList(p[1])
            PyNone
        }
        ax.attrs["set_xticklabels"] = PyCallable("set_xticklabels") { p, _ ->
            if (p.isNotEmpty()) state.customXTickLabels = PyStdlib.asStringList(p[0])
            PyNone
        }
        ax.attrs["set_yticklabels"] = PyCallable("set_yticklabels") { p, _ ->
            if (p.isNotEmpty()) state.customYTickLabels = PyStdlib.asStringList(p[0])
            PyNone
        }
        ax.attrs["tick_params"] = PyCallable("tick_params") { _, _ -> PyNone }
        ax.attrs["grid"] = PyCallable("grid") { p, kw ->
            val enabled = if (p.isNotEmpty()) PyStdlib.isTruthy(p[0])
            else kw["visible"]?.let { PyStdlib.isTruthy(it) } ?: true
            state.showGrid = enabled
            kw["alpha"]?.let { state.gridAlpha = PyStdlib.asDouble(it).toFloat() }
            PyNone
        }
        ax.attrs["axis"] = PyCallable("axis") { p, _ ->
            val first = p.firstOrNull()
            if (first is PyString) {
                when (first.value.lowercase()) {
                    "equal", "scaled" -> state.equalAspect = true
                    "off" -> state.axisOff = true
                    "on" -> state.axisOff = false
                }
            } else if (first is PyList || first is PyTuple) {
                val arr = PyStdlib.asDoubleArray(first)
                if (arr.size >= 4) {
                    state.xMin = arr[0]; state.xMax = arr[1]
                    state.yMin = arr[2]; state.yMax = arr[3]
                }
            }
            PyNone
        }
        ax.attrs["set_aspect"] = PyCallable("set_aspect") { p, _ ->
            val arg = p.firstOrNull()?.let { PyStdlib.reprString(it).lowercase() }
            if (arg == "equal" || arg == "1" || arg == "1.0") state.equalAspect = true
            PyNone
        }
        ax.attrs["set_facecolor"] = PyCallable("set_facecolor") { p, _ ->
            state.facecolor = parseColorArg(p.firstOrNull())
            PyNone
        }
        ax.attrs["legend"] = PyCallable("legend") { _, _ -> state.showLegend = true; PyNone }
        ax.attrs["set"] = PyCallable("set") { _, kw ->
            kw["title"]?.let { state.title = PyStdlib.reprString(it) }
            kw["xlabel"]?.let { state.xLabel = PyStdlib.reprString(it) }
            kw["ylabel"]?.let { state.yLabel = PyStdlib.reprString(it) }
            kw["xlim"]?.let {
                val pair = parseTuple2(it); state.xMin = pair.first; state.xMax = pair.second
            }
            kw["ylim"]?.let {
                val pair = parseTuple2(it); state.yMin = pair.first; state.yMax = pair.second
            }
            kw["aspect"]?.let {
                if (PyStdlib.reprString(it).lowercase() == "equal") state.equalAspect = true
            }
            PyNone
        }

        // Support ax.spines['top'].set_visible(False) and ax.spines['left'].set_position('center')
        val spines = LinkedHashMap<String, PyObject>()
        for (side in listOf("top", "right", "bottom", "left")) {
            val sp = PyObject("Spine")
            sp.attrs["set_visible"] = PyCallable("set_visible") { p, _ ->
                if ((side == "top" || side == "right") && p.isNotEmpty() && !PyStdlib.isTruthy(p[0])) {
                    state.hideTopRightSpines = true
                }
                PyNone
            }
            sp.attrs["set_position"] = PyCallable("set_position") { p, _ ->
                val posArg = p.firstOrNull()?.let { PyStdlib.reprString(it).lowercase() }
                if (posArg == "center" || posArg == "zero") state.centerSpines = true
                PyNone
            }
            sp.attrs["set_color"] = PyCallable("set_color") { p, _ ->
                if ((side == "top" || side == "right") && PyStdlib.reprString(p[0]).equals("none", true)) {
                    state.hideTopRightSpines = true
                }
                PyNone
            }
            spines[side] = sp
        }
        ax.attrs["spines"] = PyObject(
            typeName = "SpinesDict",
            onSubscriptGet = { key -> spines[PyStdlib.reprString(key)] ?: PyObject("Spine") }
        )
        return ax
    }

    private fun buildFigureObject(): PyObject {
        val fig = PyObject("Figure")
        val patch = PyObject("Patch")
        patch.attrs["set_facecolor"] = PyCallable("set_facecolor") { p, _ ->
            state.facecolor = parseColorArg(p.firstOrNull())
            PyNone
        }
        fig.attrs["patch"] = patch
        fig.attrs["set_facecolor"] = patch.attrs["set_facecolor"]!!
        fig.attrs["suptitle"] = PyCallable("suptitle") { p, _ ->
            if (p.isNotEmpty()) state.title = PyStdlib.reprString(p[0])
            PyNone
        }
        fig.attrs["tight_layout"] = PyCallable("tight_layout") { _, _ -> PyNone }
        return fig
    }

    fun buildPatchesModule(): PyModule {
        val mod = PyModule("matplotlib.patches")

        mod.attrs["Circle"] = PyCallable("Circle") { p, kw ->
            val (cx, cy) = parseTuple2(p[0])
            val r = (kw["radius"] ?: p.getOrNull(1))?.let { PyStdlib.asDouble(it) } ?: 1.0
            val fill = kw["fill"]?.let { PyStdlib.isTruthy(it) } ?: true
            val face = parseColorArg(kw["facecolor"] ?: kw["fc"] ?: kw["color"])
            val edge = parseColorArg(kw["edgecolor"] ?: kw["ec"] ?: kw["color"])
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.2f)
            val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "-"
            val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
            val alpha = parseFloatArg(kw["alpha"], if (face != null) 0.45f else 1f)
            if (!label.isNullOrBlank()) state.showLegend = true
            buildPatchObject(PlotCommand.CirclePatch(cx, cy, r, face, edge, lw, fill, ls, label, alpha))
        }

        mod.attrs["Polygon"] = PyCallable("Polygon") { p, kw ->
            val pts = PyStdlib.asIterable(p[0])
            val xs = DoubleArray(pts.size)
            val ys = DoubleArray(pts.size)
            pts.forEachIndexed { idx, pt ->
                val pair = parseTuple2(pt)
                xs[idx] = pair.first
                ys[idx] = pair.second
            }
            val closed = (kw["closed"] ?: p.getOrNull(1))?.let { PyStdlib.isTruthy(it) } ?: true
            val fillFlag = kw["fill"]?.let { PyStdlib.isTruthy(it) } ?: true
            val face = if (!fillFlag) "none" else parseColorArg(kw["facecolor"] ?: kw["fc"] ?: kw["color"])
            val edge = parseColorArg(kw["edgecolor"] ?: kw["ec"] ?: kw["color"])
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.0f)
            val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "-"
            val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
            val alpha = parseFloatArg(kw["alpha"], 0.35f)
            if (!label.isNullOrBlank()) state.showLegend = true
            buildPatchObject(PlotCommand.FillPolygon(xs, ys, face, edge, lw, closed, ls, label, alpha))
        }

        mod.attrs["Rectangle"] = PyCallable("Rectangle") { p, kw ->
            val (x, y) = parseTuple2(p[0])
            val w = PyStdlib.asDouble(p[1])
            val h = PyStdlib.asDouble(p[2])
            val fill = kw["fill"]?.let { PyStdlib.isTruthy(it) } ?: true
            val face = parseColorArg(kw["facecolor"] ?: kw["fc"] ?: kw["color"])
            val edge = parseColorArg(kw["edgecolor"] ?: kw["ec"] ?: kw["color"])
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.0f)
            val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "-"
            val label = kw["label"]?.takeIf { it !is PyNone }?.let { PyStdlib.reprString(it) }
            val alpha = parseFloatArg(kw["alpha"], 0.45f)
            buildPatchObject(PlotCommand.RectPatch(x, y, w, h, face, edge, lw, fill, ls, label, alpha))
        }

        mod.attrs["Arc"] = PyCallable("Arc") { p, kw ->
            val (cx, cy) = parseTuple2(p[0])
            val w = PyStdlib.asDouble(p[1])
            val h = PyStdlib.asDouble(p[2])
            val angle = (kw["angle"] ?: p.getOrNull(3))?.let { PyStdlib.asDouble(it) } ?: 0.0
            val theta1 = (kw["theta1"] ?: p.getOrNull(4))?.let { PyStdlib.asDouble(it) } ?: 0.0
            val theta2 = (kw["theta2"] ?: p.getOrNull(5))?.let { PyStdlib.asDouble(it) } ?: 360.0
            val edge = parseColorArg(kw["edgecolor"] ?: kw["ec"] ?: kw["color"])
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.0f)
            val ls = (kw["linestyle"] ?: kw["ls"])?.let { PyStdlib.reprString(it) } ?: "-"
            val alpha = parseFloatArg(kw["alpha"], 1f)
            buildPatchObject(PlotCommand.ArcPatch(cx, cy, w, h, angle, theta1, theta2, edge, lw, ls, alpha))
        }

        mod.attrs["Wedge"] = PyCallable("Wedge") { p, kw ->
            val (cx, cy) = parseTuple2(p[0])
            val r = PyStdlib.asDouble(p[1])
            val theta1 = PyStdlib.asDouble(p[2])
            val theta2 = PyStdlib.asDouble(p[3])
            val face = parseColorArg(kw["facecolor"] ?: kw["fc"] ?: kw["color"])
            val edge = parseColorArg(kw["edgecolor"] ?: kw["ec"])
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 1.8f)
            val alpha = parseFloatArg(kw["alpha"], 0.45f)
            buildPatchObject(PlotCommand.WedgePatch(cx, cy, r, theta1, theta2, face, edge, lw, alpha))
        }

        mod.attrs["FancyArrowPatch"] = PyCallable("FancyArrowPatch") { p, kw ->
            val p1 = parseTuple2(p[0])
            val p2 = parseTuple2(p[1])
            val col = parseColorArg(kw["color"] ?: kw["edgecolor"] ?: kw["facecolor"])
            val lw = parseFloatArg(kw["linewidth"] ?: kw["lw"], 2.2f)
            val style = kw["arrowstyle"]?.let { PyStdlib.reprString(it) } ?: "->"
            val doubleHead = "<->" in style
            val alpha = parseFloatArg(kw["alpha"], 1f)
            buildPatchObject(PlotCommand.ArrowCommand(p1.first, p1.second, p2.first, p2.second, col, lw, doubleHeaded = doubleHead, alpha = alpha))
        }
        return mod
    }

    fun buildPyplotModule(): PyModule {
        val ax = buildAxesObject()
        val fig = buildFigureObject()
        val patchesMod = buildPatchesModule()
        val plt = PyModule("matplotlib.pyplot")

        plt.attrs["figure"] = PyCallable("figure") { _, kw ->
            kw["figsize"]?.let {
                val (w, h) = parseTuple2(it)
                state.figWidthInches = w.coerceIn(2.0, 16.0)
                state.figHeightInches = h.coerceIn(2.0, 16.0)
            }
            kw["facecolor"]?.let { state.facecolor = parseColorArg(it) }
            fig
        }
        plt.attrs["subplots"] = PyCallable("subplots") { _, kw ->
            kw["figsize"]?.let {
                val (w, h) = parseTuple2(it)
                state.figWidthInches = w.coerceIn(2.0, 16.0)
                state.figHeightInches = h.coerceIn(2.0, 16.0)
            }
            kw["facecolor"]?.let { state.facecolor = parseColorArg(it) }
            PyTuple(listOf(fig, ax))
        }
        plt.attrs["subplot"] = PyCallable("subplot") { _, _ -> ax }
        plt.attrs["gca"] = PyCallable("gca") { _, _ -> ax }
        plt.attrs["gcf"] = PyCallable("gcf") { _, _ -> fig }

        plt.attrs["plot"] = ax.attrs["plot"]!!
        plt.attrs["scatter"] = ax.attrs["scatter"]!!
        plt.attrs["bar"] = ax.attrs["bar"]!!
        plt.attrs["barh"] = ax.attrs["barh"]!!
        plt.attrs["hist"] = ax.attrs["hist"]!!
        plt.attrs["pie"] = ax.attrs["pie"]!!
        plt.attrs["fill"] = ax.attrs["fill"]!!
        plt.attrs["fill_between"] = ax.attrs["fill_between"]!!
        plt.attrs["arrow"] = ax.attrs["arrow"]!!
        plt.attrs["text"] = ax.attrs["text"]!!
        plt.attrs["annotate"] = ax.attrs["annotate"]!!
        plt.attrs["axhline"] = ax.attrs["axhline"]!!
        plt.attrs["axvline"] = ax.attrs["axvline"]!!
        plt.attrs["hlines"] = ax.attrs["hlines"]!!
        plt.attrs["vlines"] = ax.attrs["vlines"]!!
        plt.attrs["xlim"] = ax.attrs["set_xlim"]!!
        plt.attrs["ylim"] = ax.attrs["set_ylim"]!!
        plt.attrs["title"] = ax.attrs["set_title"]!!
        plt.attrs["suptitle"] = fig.attrs["suptitle"]!!
        plt.attrs["xlabel"] = ax.attrs["set_xlabel"]!!
        plt.attrs["ylabel"] = ax.attrs["set_ylabel"]!!
        plt.attrs["xticks"] = ax.attrs["set_xticks"]!!
        plt.attrs["yticks"] = ax.attrs["set_yticks"]!!
        plt.attrs["grid"] = ax.attrs["grid"]!!
        plt.attrs["axis"] = ax.attrs["axis"]!!
        plt.attrs["legend"] = ax.attrs["legend"]!!
        plt.attrs["tight_layout"] = PyCallable("tight_layout") { _, _ -> PyNone }
        plt.attrs["savefig"] = PyCallable("savefig") { _, _ -> PyNone }
        plt.attrs["show"] = PyCallable("show") { _, _ -> PyNone }
        plt.attrs["close"] = PyCallable("close") { _, _ -> PyNone }
        plt.attrs["style"] = PyModule("matplotlib.style").apply {
            attrs["use"] = PyCallable("use") { _, _ -> PyNone }
        }
        plt.attrs["rcParams"] = PyDict()

        // Also expose Circle/Polygon directly in patches submodule if accessed via plt
        patchesMod.attrs.forEach { (k, v) ->
            if (!plt.attrs.containsKey(k)) plt.attrs[k] = v
        }
        return plt
    }

    fun buildMatplotlibRootModule(plt: PyModule, patchesMod: PyModule): PyModule {
        val mpl = PyModule("matplotlib")
        mpl.attrs["pyplot"] = plt
        mpl.attrs["patches"] = patchesMod
        mpl.attrs["use"] = PyCallable("use") { _, _ -> PyNone }
        mpl.attrs["rcParams"] = PyDict()
        return mpl
    }
}
