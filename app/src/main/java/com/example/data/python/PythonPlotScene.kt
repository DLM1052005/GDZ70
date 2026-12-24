package com.example.data.python

sealed class PlotCommand {
    data class LineSeries(
        val xs: DoubleArray,
        val ys: DoubleArray,
        val color: String? = null,
        val strokeWidth: Float = 2.4f,
        val lineStyle: String = "-",
        val marker: String? = null,
        val markerSize: Float = 6f,
        val label: String? = null,
        val alpha: Float = 1f
    ) : PlotCommand()

    data class ScatterSeries(
        val xs: DoubleArray,
        val ys: DoubleArray,
        val sizes: DoubleArray? = null,
        val color: String? = null,
        val marker: String = "o",
        val label: String? = null,
        val alpha: Float = 0.92f
    ) : PlotCommand()

    data class BarSeries(
        val positions: DoubleArray,
        val lengths: DoubleArray,
        val widths: DoubleArray,
        val baseOffsets: DoubleArray,
        val horizontal: Boolean = false,
        val facecolor: String? = null,
        val edgecolor: String? = null,
        val label: String? = null,
        val alpha: Float = 0.88f
    ) : PlotCommand()

    data class FillPolygon(
        val xs: DoubleArray,
        val ys: DoubleArray,
        val facecolor: String? = null,
        val edgecolor: String? = null,
        val strokeWidth: Float = 1.8f,
        val closed: Boolean = true,
        val lineStyle: String = "-",
        val label: String? = null,
        val alpha: Float = 0.35f
    ) : PlotCommand()

    data class CirclePatch(
        val cx: Double,
        val cy: Double,
        val radius: Double,
        val facecolor: String? = null,
        val edgecolor: String? = null,
        val strokeWidth: Float = 2.2f,
        val fill: Boolean = true,
        val lineStyle: String = "-",
        val label: String? = null,
        val alpha: Float = 1f
    ) : PlotCommand()

    data class RectPatch(
        val x: Double,
        val y: Double,
        val width: Double,
        val height: Double,
        val facecolor: String? = null,
        val edgecolor: String? = null,
        val strokeWidth: Float = 2.0f,
        val fill: Boolean = true,
        val lineStyle: String = "-",
        val label: String? = null,
        val alpha: Float = 1f
    ) : PlotCommand()

    data class ArcPatch(
        val cx: Double,
        val cy: Double,
        val width: Double,
        val height: Double,
        val angleDeg: Double = 0.0,
        val theta1Deg: Double = 0.0,
        val theta2Deg: Double = 360.0,
        val edgecolor: String? = null,
        val strokeWidth: Float = 2.0f,
        val lineStyle: String = "-",
        val alpha: Float = 1f
    ) : PlotCommand()

    data class WedgePatch(
        val cx: Double,
        val cy: Double,
        val radius: Double,
        val theta1Deg: Double = 0.0,
        val theta2Deg: Double = 90.0,
        val facecolor: String? = null,
        val edgecolor: String? = null,
        val strokeWidth: Float = 1.8f,
        val alpha: Float = 0.45f
    ) : PlotCommand()

    data class ArrowCommand(
        val x1: Double,
        val y1: Double,
        val x2: Double,
        val y2: Double,
        val color: String? = null,
        val strokeWidth: Float = 2.2f,
        val headSize: Float = 12f,
        val doubleHeaded: Boolean = false,
        val label: String? = null,
        val alpha: Float = 1f
    ) : PlotCommand()

    data class TextLabel(
        val x: Double,
        val y: Double,
        val text: String,
        val color: String? = null,
        val fontSize: Float = 13f,
        val ha: String = "left",
        val va: String = "baseline",
        val bold: Boolean = false,
        val boxed: Boolean = false
    ) : PlotCommand()

    data class RefLine(
        val isHorizontal: Boolean,
        val position: Double,
        val color: String? = null,
        val strokeWidth: Float = 1.6f,
        val lineStyle: String = "--",
        val label: String? = null,
        val alpha: Float = 0.85f
    ) : PlotCommand()

    data class PieChart(
        val values: DoubleArray,
        val labels: List<String> = emptyList(),
        val colors: List<String> = emptyList(),
        val autopct: String? = null,
        val startAngleDeg: Double = 0.0,
        val explode: DoubleArray = DoubleArray(0)
    ) : PlotCommand()
}

data class LegendEntry(
    val label: String,
    val color: Int
)

class PlotCanvasState {
    var figWidthInches: Double = 6.8
    var figHeightInches: Double = 4.8
    var facecolor: String? = null
    var title: String = ""
    var xLabel: String = ""
    var yLabel: String = ""
    var xMin: Double? = null
    var xMax: Double? = null
    var yMin: Double? = null
    var yMax: Double? = null
    var equalAspect: Boolean = false
    var axisOff: Boolean = false
    var showGrid: Boolean = false
    var gridAlpha: Float = 0.25f
    var centerSpines: Boolean = false
    var hideTopRightSpines: Boolean = false
    var showLegend: Boolean = false
    var customXTicks: DoubleArray? = null
    var customXTickLabels: List<String>? = null
    var customYTicks: DoubleArray? = null
    var customYTickLabels: List<String>? = null
    val commands: MutableList<PlotCommand> = mutableListOf()
    val stdoutLines: MutableList<String> = mutableListOf()
    var nextPaletteIdx: Int = 0

    fun hasVisuals(): Boolean = commands.isNotEmpty() || title.isNotBlank()
}
