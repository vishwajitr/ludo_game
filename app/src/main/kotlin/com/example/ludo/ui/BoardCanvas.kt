package com.example.ludo.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as UiColor
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import ludo.engine.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class Tk(val player: Int, val index: Int, val color: Color, val pos: Int, val point: P)

private fun describe(t: Tk, name: String, board: Board) = "$name token ${t.index + 1}, " + when {
    t.pos == YARD -> "in yard"
    t.pos == board.home -> "home"
    t.pos > board.lastTrack -> "in home column"
    else -> "${t.pos} steps from start"
}

@Composable
fun BoardCanvas(
    state: GameState,
    modifier: Modifier = Modifier,
    movable: Set<Int> = emptySet(),
    flash: Set<Pair<Int, Int>> = emptySet(),
    hopMs: Int = 120,
    colorblind: Boolean = false,
    onTokenTap: (Int) -> Unit = {},
) {
    val active = state.players[state.current].color
    val hex = state.board == Board.HEX
    // board size in cells: the 6-player hexagon is taller than wide
    val units = if (hex) HexGeometry.W else BoardGeometry.SIZE.toFloat()
    val tokens = state.players.flatMapIndexed { pi, p ->
        p.tokens.mapIndexed { ti, pos ->
            Tk(pi, ti, p.color, pos, if (hex) HexGeometry.tokenPoint(p.color, pos, ti) else BoardGeometry.tokenPoint(p.color, pos, ti))
        }
    }
    val c = Ludo.colors
    val aspect = if (hex) HexGeometry.W / HexGeometry.H else 1f
    Box(
        modifier
            // taps are mapped through the tilt here, outside it: Compose's own mapping for a 3D layer doesn't match what is drawn
            .pointerInput(tokens, movable) {
                detectTapGestures { tap ->
                    val w = size.width.toFloat()
                    val b = untilt(tap, w, w / aspect, size.height - w * LIFT)
                    val pad = if (hex) 0f else 9.dp.toPx()
                    val u = (w - 2 * pad) / units
                    tokens.filter { it.player == state.current && it.index in movable }
                        .map { it to hypot(b.x - pad - it.point.x * u, b.y - pad - it.point.y * u) }
                        .minByOrNull { it.second }?.takeIf { it.second < u * 1.1f }?.let { onTokenTap(it.first.index) }
                }
            }
            .tilted(aspect, slab = !hex)
            // the square board gets a rounded blue frame here; the hexagon draws its own hex-shaped frame
            .then(if (hex) Modifier else Modifier
                .background(Brush.verticalGradient(listOf(c.boardFrameTop, c.boardFrameBottom)), RoundedCornerShape(26.dp))
                .border(androidx.compose.foundation.BorderStroke(2.dp, Brush.verticalGradient(listOf(UiColor.White.copy(alpha = .45f), UiColor.Transparent))), RoundedCornerShape(26.dp))
                .padding(9.dp))
            .semantics { contentDescription = "Ludo board, ${active.label}'s turn" },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // static: kept as one picture (offscreen), so a moving pawn doesn't redraw every square under the tilt.
            // Only the picture is clipped to the round corners: pawns in the back row stand taller than the board's edge.
            val art = Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            if (hex) HexBackground(art, active, colorblind)
            else BoardBackground(art.clip(RoundedCornerShape(16.dp)), active, colorblind)
            TokenLayer(state, tokens, units, movable, flash, hopMs, colorblind, Modifier.fillMaxSize())
            // accessibility: one node per token, 48dp focus area, actionable when it can move (touches are handled by the canvas)
            val u = maxWidth / units
            for (t in tokens) {
                val canMove = t.player == state.current && t.index in movable
                Box(
                    Modifier.offset(u * t.point.x - 24.dp, u * t.point.y - 24.dp).size(48.dp).semantics {
                        contentDescription = describe(t, t.color.label, state.board) + if (canMove) ", can move" else ""
                        if (canMove) onClick("Move") { onTokenTap(t.index); true }
                    },
                )
            }
        }
    }
}

@Composable
private fun BoardBackground(modifier: Modifier, active: Color, colorblind: Boolean) {
    Canvas(modifier) {
        val pal = Ludo.colors
        val u = size.width / BoardGeometry.SIZE
        fun px(p: P) = Offset(p.x * u, p.y * u)
        // the design's tiles: a white face with a darker lip along the bottom, on grey grout
        fun tile(tl: Offset, s: Float, top: UiColor, bottom: UiColor, lip: UiColor) {
            val r = CornerRadius(u * .12f)
            drawRoundRect(lip, tl + Offset(0f, u * .07f), Size(s, s - u * .07f), r)
            drawRoundRect(Brush.verticalGradient(listOf(top, bottom), tl.y, tl.y + s), tl, Size(s, s - u * .07f), r)
            drawRect(UiColor.White.copy(alpha = .8f), tl + Offset(u * .1f, 0f), Size(s - u * .2f, u * .04f))
        }
        val white = UiColor(0xFFE9ECF3)
        fun cell(rc: Pair<Int, Int>, color: Color? = null) {
            val tl = Offset(rc.second * u + u * .05f, rc.first * u + u * .05f)
            if (color == null) tile(tl, u * .9f, UiColor.White, white, UiColor(0xFFC3C9D8))
            else tile(tl, u * .9f, color.light, color.ui, color.dark)
        }
        drawRect(pal.boardLine, Offset.Zero, size) // grout between the raised squares

        for (color in Board.CLASSIC.colors) {
            val (r0, c0) = BoardGeometry.yardOrigin(color)
            val tl = Offset(c0 * u + u * .08f, r0 * u + u * .08f)
            val sz = Size(6 * u - u * .16f, 6 * u - u * .16f)
            val corner = CornerRadius(u * .7f)
            // raised yard: dark bottom edge, lit top edge, then the coloured face
            drawRoundRect(color.dark, tl, sz, corner)
            drawRoundRect(UiColor.White.copy(alpha = .55f), tl, Size(sz.width, sz.height - u * .22f), corner)
            drawRoundRect(Brush.verticalGradient(listOf(color.light, color.ui), tl.y, tl.y + sz.height), tl + Offset(0f, u * .13f), Size(sz.width, sz.height - u * .35f), corner)
            yardTray(color, tl + Offset(u * .36f, u * .36f), Size(sz.width - u * .72f, sz.height - u * .72f), CornerRadius(u * .58f), u)
            if (colorblind) shape(color, px(P(c0 + 3f, r0 + 3f)), u * .5f, color.ui.copy(alpha = .35f)) // pattern marker in each yard
            if (color == active) // highlight the active player's yard
                drawRoundRect(pal.accent, tl, sz, corner, style = Stroke(u * .2f))
        }

        BoardGeometry.track.forEachIndexed { abs, rc ->
            cell(rc)
            // filled stars in the colour of the start square they belong to (a start, or 8 steps past one)
            val owner = Board.CLASSIC.colors.firstOrNull { it.start == abs || (it.start + 8) % Board.CLASSIC.trackLen == abs }
            if (abs in SAFE_SQUARES && owner != null) star(px(P(rc.second + .5f, rc.first + .45f)), u * .36f, owner.ui, filled = true)
        }
        for (color in Board.CLASSIC.colors) BoardGeometry.homeColumn(color).forEach { cell(it, color) }

        val c = px(P(7.5f, 7.5f))
        fun tri(a: P, b: P, color: UiColor) = drawPath(
            Path().apply { moveTo(px(a).x, px(a).y); lineTo(px(b).x, px(b).y); lineTo(c.x, c.y); close() }, color,
        )
        for (color in Board.CLASSIC.colors) when (BoardGeometry.seat(color)) {
            0 -> tri(P(6f, 6f), P(6f, 9f), lerp(color.ui, UiColor.White, .08f))
            1 -> tri(P(6f, 6f), P(9f, 6f), lerp(color.ui, UiColor.White, .2f))
            2 -> tri(P(9f, 6f), P(9f, 9f), lerp(color.ui, UiColor.Black, .12f))
            else -> tri(P(6f, 9f), P(9f, 9f), lerp(color.ui, UiColor.Black, .15f))
        }
    }
}

@Composable
private fun TokenLayer(
    state: GameState, tokens: List<Tk>, units: Float, movable: Set<Int>, flash: Set<Pair<Int, Int>>,
    hopMs: Int, colorblind: Boolean, modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    val sprites = remember { PawnSprites() }
    // hop between squares; slide back to the yard at a calmer pace. A hop lasts a little longer than the time to the next
    // one, so a walking pawn is still moving when its next square arrives instead of stopping on each.
    val anim = tokens.map {
        animateOffsetAsState(Offset(it.point.x, it.point.y), tween(if (it.pos == YARD) 350 else hopMs * 13 / 10, easing = LinearEasing), label = "token")
    }
    // runs only while there is a pawn to choose, so the board is not redrawn when nothing moves
    val pulsing = if (movable.isEmpty()) null else rememberInfiniteTransition(label = "pulse")
        .animateFloat(.9f, 1.3f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "pulse")
    val groups = remember(tokens) { tokens.indices.groupBy { tokens[it].point }.values.toList() }

    Canvas(modifier) {
        val u = size.width / units
        val pulse = pulsing?.value ?: .9f
        // draw back to front so nearer (lower) tokens overlap the ones behind them
        groups.sortedBy { anim[it.first()].value.y }.forEach { group ->
            group.forEachIndexed { i, ti ->
                val t = tokens[ti]
                val at = anim[ti].value * u + Offset(i * u * .12f, -i * u * .12f)
                if (t.player to t.index in flash) drawCircle(UiColor.White, u * .75f, at, style = Stroke(u * .15f))
                val big = t.pos == YARD
                val canMove = t.player == state.current && t.index in movable
                if (canMove) { // a glowing ring under the pawn's foot, and the pawn bobs
                    val foot = at + Offset(0f, u * (if (big) .5f - 4 * .085f * 1.43f else .42f - 4 * .058f * 1.43f)) // the middle of the pawn's base
                    val r = u * (if (big) .95f else .72f)
                    drawCircle(Ludo.colors.accentLight.copy(alpha = .6f), r, foot)
                    drawCircle(Ludo.colors.accent, r, foot, style = Stroke(u * .1f))
                    drawCircle(Ludo.colors.accent.copy(alpha = ((1.3f - pulse) / .4f).coerceIn(0f, 1f)), r * pulse, foot, style = Stroke(u * .1f))
                }
                sprites.draw(this, t.color, if (canMove) at - Offset(0f, u * .5f * (pulse - .9f)) else at, u, colorblind, big)
            }
            if (group.size > 1) {
                val at = anim[group.first()].value * u + Offset(u * .38f, -u * .38f) + Offset((group.size - 1) * u * .12f, -(group.size - 1) * u * .12f)
                drawCircle(Ludo.colors.ground, u * .22f, at)
                drawCircle(UiColor.White, u * .22f, at, style = Stroke(u * .04f))
                val layout = measurer.measure(group.size.toString(), TextStyle(UiColor.White, (u * .28f).toSp(), FontWeight.Bold))
                drawText(layout, topLeft = at - Offset(layout.size.width / 2f, layout.size.height / 2f))
            }
        }
    }
}

/** Each pawn drawn once into a small picture and then stamped: its gradients are too slow to rebuild for 16 pawns every frame. */
private class PawnSprites {
    private val cache = HashMap<List<Any>, ImageBitmap>()

    fun draw(scope: DrawScope, color: Color, at: Offset, u: Float, colorblind: Boolean, big: Boolean) {
        val side = kotlin.math.ceil(u * 4).toInt() // room for the tallest pawn above its square's centre
        val center = Offset(side / 2f, side * .75f)
        val img = cache.getOrPut(listOf(color, side, colorblind, big)) {
            ImageBitmap(side, side).also {
                CanvasDrawScope().draw(scope, scope.layoutDirection, androidx.compose.ui.graphics.Canvas(it), Size(side.toFloat(), side.toFloat())) { token(color, center, u, colorblind, big) }
            }
        }
        scope.drawImage(img, at - center)
    }
}

/**
 * A classic pawn: a round base, a cone body and a ball head, lit from the top left. [at] is the square's centre.
 * Drawn taller than wide because the board is tilted back, which squashes it to normal proportions.
 */
internal fun DrawScope.token(color: Color, at: Offset, u: Float, colorblind: Boolean, big: Boolean = false, stretch: Float = 1.43f) {
    val px = u * (if (big) .085f else .058f) // one pawn unit; the pawn is 18 x 24 units
    val py = px * stretch
    val foot = at + Offset(0f, u * (if (big) .5f else .42f))
    fun pt(x: Float, y: Float) = Offset(foot.x + x * px, foot.y - y * py)
    fun shade(c: Offset, r: Float, white: Boolean) = Brush.radialGradient(
        *((if (white) listOf(0f to UiColor.White, .2f to color.light) else listOf(0f to color.light)) + listOf(.5f to color.ui, 1f to color.dark)).toTypedArray(), center = c, radius = r,
    )
    // shadow and base
    drawOval(UiColor.Black.copy(alpha = .12f), pt(-10f, 7f) + Offset(0f, py * .8f), Size(20 * px, 8 * py)) // just a touch of contact shadow
    drawOval(shade(pt(-2f, 6f), 12 * px, false), pt(-10f, 8f), Size(20 * px, 8 * py))
    // body: a cone narrowing to the neck
    val body = Path().apply {
        moveTo(pt(-1.7f, 17f).x, pt(-1.7f, 17f).y); lineTo(pt(1.7f, 17f).x, pt(1.7f, 17f).y)
        lineTo(pt(6f, 5f).x, pt(6f, 5f).y)
        quadraticTo(pt(0f, 3f).x, pt(0f, 3f).y, pt(-6f, 5f).x, pt(-6f, 5f).y); close()
    }
    drawPath(body, shade(pt(-2.5f, 14f), 13 * px, true))
    // head
    val head = pt(0f, 18.5f)
    drawOval(shade(head - Offset(2f * px, 2f * py), 8 * px, true), Offset(head.x - 5.5f * px, head.y - 5.5f * py), Size(11 * px, 11 * py))
    if (colorblind) {
        shape(color, head, px * 3.2f, UiColor.Black)
        shape(color, head, px * 2.4f, UiColor.White)
    }
}

private const val TILT = 32f
private const val CAMERA = 1.67f // camera distance per unit of board width
private const val LIFT = .036f // gap between the board's bottom edge and the bottom of the slab, per unit of width

/**
 * Where a point seen on the tilted board lies on the flat board: undoes the rotation about the bottom edge
 * ([pivotY], in the outer box) and the perspective. Returns a position in the board's own (untilted) coordinates.
 */
internal fun untilt(p: Offset, w: Float, bh: Float, pivotY: Float): Offset {
    val d = w * CAMERA
    val t = Math.toRadians(TILT.toDouble())
    val cos = cos(t).toFloat(); val sin = sin(t).toFloat()
    val ys = p.y - pivotY
    val y = ys * d / (d * cos + ys * sin) // board-plane distance from the bottom edge (negative: towards the top)
    val s = d / (d - y * sin)
    return Offset(w / 2 + (p.x - w / 2) / s, bh + y)
}

/** The board tilted back from its bottom edge like the design, on a blue slab ([slab]); keeps the given aspect ratio unrotated. */
private fun Modifier.tilted(aspect: Float, slab: Boolean) = this
    .drawBehind {
        if (slab) {
            val h = size.width * .078f
            val tl = Offset(size.width * .008f, size.height - h)
            drawRoundRect(UiColor(0x73281400), tl + Offset(0f, size.width * .03f), Size(size.width * .984f, h), CornerRadius(h * .9f))
            drawRoundRect(Brush.verticalGradient(listOf(UiColor(0xFF2346C4), UiColor(0xFF142D86)), tl.y, tl.y + h), tl, Size(size.width * .984f, h), CornerRadius(h * .9f))
        } else drawOval(Brush.radialGradient(listOf(UiColor(0x80281400), UiColor.Transparent), Offset(size.width / 2, size.height - size.width * .02f), size.width * .4f),
            Offset(size.width * .1f, size.height - size.width * .07f), Size(size.width * .8f, size.width * .1f))
    }
    .layout { m, c ->
        // visible height of a board tilted 32deg back with this camera, per unit of its own height
        val k = .66f
        val lift = LIFT
        val w = minOf(c.maxWidth.toFloat(), if (c.hasBoundedHeight) c.maxHeight / (k / aspect + lift) else Float.MAX_VALUE).toInt()
        val bh = (w / aspect).toInt()
        val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, bh))
        val h = (bh * k + w * lift).toInt()
        layout(w, h) {
            p.placeWithLayer(0, (h - w * lift - bh).toInt()) {
                rotationX = TILT
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, 1f)
                cameraDistance = w * CAMERA / 72f // the layer camera works in 72ths; this gives the design's perspective (640px for a 384px board)
            }
        }
    }

/** Colorblind mode: circle (red), square (green), triangle (yellow), diamond (blue), hexagon (purple), down triangle (orange). Otherwise always a circle. */
internal fun DrawScope.shape(color: Color, at: Offset, r: Float, fill: UiColor) {
    when (color) {
        Color.RED -> drawCircle(fill, r, at)
        Color.GREEN -> drawRect(fill, at - Offset(r * .85f, r * .85f), Size(r * 1.7f, r * 1.7f))
        Color.YELLOW -> drawPath(poly(at, r, 3, -PI / 2), fill)
        Color.BLUE -> drawPath(poly(at, r, 4, -PI / 2), fill)
        Color.PURPLE -> drawPath(poly(at, r, 6, 0.0), fill)
        Color.ORANGE -> drawPath(poly(at, r, 3, PI / 2), fill)
    }
}

private fun poly(at: Offset, r: Float, n: Int, start: Double) = Path().apply {
    for (i in 0 until n) {
        val a = start + i * 2 * PI / n
        val x = at.x + (r * 1.1f * cos(a)).toFloat(); val y = at.y + (r * 1.1f * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Hollow safe-square star: an outline only. */
internal fun DrawScope.star(at: Offset, r: Float, color: UiColor, filled: Boolean = false) {
    val path = Path()
    for (i in 0 until 10) {
        val rad = if (i % 2 == 0) r else r * .45f
        val a = -PI / 2 + i * PI / 5
        val x = at.x + (rad * cos(a)).toFloat(); val y = at.y + (rad * sin(a)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(r * .14f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}

/** The design's sunken tray: a light rim around a colored floor, shadowed along its top edge. */
internal fun DrawScope.yardTray(color: Color, tl: Offset, size: Size, corner: CornerRadius, u: Float) {
    drawRoundRect(lerp(color.ui, UiColor.White, .35f), tl, size, corner)
    val o = u * .16f
    val inTl = tl + Offset(o, o)
    val inSize = Size(size.width - 2 * o, size.height - 2 * o)
    val inCorner = CornerRadius((corner.x - o).coerceAtLeast(0f))
    drawRoundRect(color.ui, inTl, inSize, inCorner)
    drawRoundRect(Brush.verticalGradient(listOf(UiColor(0x66000000), UiColor.Transparent), inTl.y, inTl.y + u * .55f), inTl, inSize, inCorner)
}
