package com.example.ludo.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as UiColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import ludo.engine.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Layout of the 6-player board: a centre hexagon (side 3) with a 3-wide, 6-long arm on each side and the
 * yards in the wedges between arms. Units are cells; seat k is color ordinal k, arms go clockwise.
 * Each arm is the classic one: inward column (holding the start square), middle home column, outward column.
 */
object HexGeometry {
    private val A = (3 * sqrt(3.0) / 2).toFloat()            // apothem of the centre hexagon
    private const val ARM = 6
    private val R_OUT = (A + ARM) / cos(PI / 6).toFloat()      // corner radius of the outer hexagon
    private const val M = .3f                                  // margin around the outer hexagon
    val W = 2 * (A + ARM + M)
    val H = 2 * (R_OUT + M)
    private val C = P(W / 2, H / 2)

    /** Arm direction of seat [k]: Red points up-right, then clockwise (screen y grows downward). */
    fun angle(k: Int): Double = (300.0 + 60 * k) * PI / 180
    private fun at(k: Int, along: Float, across: Float, turn: Double = 0.0): P {
        val a = angle(k) + turn
        val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
        return P(C.x + dx * along - dy * across, C.y + dy * along + dx * across)
    }

    /** A track/home square: which arm it lies on (for its rotation) and its centre. */
    data class Cell(val arm: Int, val center: P)
    private fun cell(k: Int, i: Int, col: Int) = Cell(k % 6, at(k % 6, A + i + .5f, col.toFloat()))

    /** The 78 main-track squares by absolute index: per seat 13 squares, as on the classic board. */
    val track: List<Cell> = (0 until 6).flatMap { k ->
        (4 downTo 0).map { cell(k, it, 1) } + (0..5).map { cell(k + 1, it, -1) } + cell(k + 1, 5, 0) + cell(k + 1, 5, 1)
    }

    fun homeColumn(color: Color): List<Cell> = (4 downTo 0).map { cell(color.ordinal, it, 0) }
    fun arrowCell(color: Color): Cell = cell(color.ordinal, 5, 0)

    /** Corners of a square on arm [k] centred at [c], half-size [h]. */
    fun square(k: Int, c: P, h: Float): List<P> {
        val a = angle(k); val dx = cos(a).toFloat(); val dy = sin(a).toFloat()
        return listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).map { (s, t) -> P(c.x + (dx * s - dy * t) * h, c.y + (dy * s + dx * t) * h) }
    }

    private val YARD_D = 7.39f // from the centre along the wedge bisector: the largest circle clear of both arms
    const val YARD_R = 1.95f
    fun yardCenter(color: Color): P = at(color.ordinal, YARD_D, 0f, PI / 6)
    fun yardSlot(color: Color, i: Int): P = yardCenter(color).let { P(it.x + if (i % 2 == 0) -.75f else .75f, it.y + if (i < 2) -.75f else .75f) }

    /** The yard: the wedge between this seat's arm and the next one, out to the board edge. */
    fun yardShape(color: Color): List<P> {
        val k = color.ordinal
        return listOf(at(k, 3f, 0f, PI / 6), at(k, A + ARM, 1.5f), at(k, R_OUT, 0f, PI / 6), at(k + 1, A + ARM, -1.5f))
    }

    /** Centre-hexagon corners, clockwise from the one before seat 0's arm. */
    val centre: List<P> = (0 until 6).map { at(it, 3f, 0f, -PI / 6) }
    val outline: List<P> = (0 until 6).map { at(it, R_OUT, 0f, PI / 6) }
    val middle: P get() = C

    fun tokenPoint(color: Color, pos: Int, index: Int): P = when {
        pos == YARD -> yardSlot(color, index)
        pos <= Board.HEX.lastTrack -> track[(color.start + pos) % Board.HEX.trackLen].center
        pos < Board.HEX.home -> homeColumn(color)[pos - Board.HEX.lastTrack - 1].center
        else -> at(color.ordinal, A * .58f, (index - 1.5f) * .38f)
    }
}

private fun poly(pts: List<P>, u: Float, d: Offset = Offset.Zero) = Path().apply {
    pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x * u + d.x, p.y * u + d.y) else lineTo(p.x * u + d.x, p.y * u + d.y) }
    close()
}

/** Static hex board, in the same raised style as the classic board: light from the top left. */
@Composable
internal fun HexBackground(modifier: Modifier, active: Color, colorblind: Boolean) {
    Canvas(modifier) {
        val pal = Ludo.colors
        val u = size.width / HexGeometry.W
        fun px(p: P) = Offset(p.x * u, p.y * u)
        // the design's tiles: white (or the home colour) with a darker lip below
        fun raised(k: Int, c: P, color: Color?) {
            val sq = HexGeometry.square(k, c, .44f)
            val top = poly(sq, u)
            val ys = sq.map { it.y * u }
            drawPath(poly(sq, u, Offset(0f, u * .07f)), color?.dark ?: UiColor(0xFFC3C9D8))
            drawPath(top, Brush.verticalGradient(listOf(color?.light ?: UiColor.White, color?.ui ?: UiColor(0xFFE9ECF3)), ys.min(), ys.max()))
        }

        // blue hex frame like the square board's: a dark side edge, then the lit frame, then the slab
        val m = HexGeometry.middle
        val frame = HexGeometry.outline.map { P(m.x + (it.x - m.x) * 1.03f, m.y + (it.y - m.y) * 1.03f) }
        drawPath(poly(frame, u, Offset(0f, u * .22f)), lerp(pal.boardFrameBottom, UiColor.Black, .45f))
        drawPath(poly(frame, u), Brush.verticalGradient(listOf(lerp(pal.boardFrameTop, UiColor.White, .12f), pal.boardFrameBottom)))
        drawPath(poly(HexGeometry.outline, u), pal.boardLine)

        for (color in Board.HEX.colors) {
            val shape = HexGeometry.yardShape(color)
            val yc = px(HexGeometry.yardCenter(color))
            drawPath(poly(shape, u), Brush.verticalGradient(listOf(lerp(color.ui, UiColor.White, .3f), color.ui), yc.y - 3 * u, yc.y + 3 * u))
            // the design's rounded-square tray: the largest that clears both arms
            val side = 3.45f * u
            yardTray(color, yc - Offset(side / 2, side / 2), Size(side, side), CornerRadius(u * .62f), u)
            if (colorblind) shape(color, yc, u * .45f, color.ui.copy(alpha = .35f))
            if (color == active) drawPath(poly(shape, u), pal.accent, style = Stroke(u * .2f, join = StrokeJoin.Round))
        }

        HexGeometry.track.forEachIndexed { abs, cell ->
            raised(cell.arm, cell.center, null)
            val owner = Board.HEX.colors.firstOrNull { it.start == abs || (it.start + 8) % Board.HEX.trackLen == abs }
            if (abs in Board.HEX.safe && owner != null) star(px(cell.center), u * .36f, owner.ui, filled = true)
        }
        for (color in Board.HEX.colors) HexGeometry.homeColumn(color).forEach { raised(it.arm, it.center, color) }

        // centre pyramid: one triangle per colour, shaded by which way it faces
        val c = HexGeometry.middle
        for (color in Board.HEX.colors) {
            val k = color.ordinal
            val a = HexGeometry.angle(k)
            val lit = (-(cos(a) + sin(a)) / sqrt(2.0)).toFloat() // +1 facing the top-left light
            val fill = if (lit > 0) lerp(color.ui, UiColor.White, .2f * lit) else lerp(color.ui, UiColor.Black, -.15f * lit)
            drawPath(poly(listOf(HexGeometry.centre[k], HexGeometry.centre[(k + 1) % 6], c), u), fill)
        }
    }
}
