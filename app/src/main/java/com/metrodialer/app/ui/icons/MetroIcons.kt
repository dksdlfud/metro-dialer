package com.metrodialer.app.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrodialer.app.ui.theme.DesignStyle
import com.metrodialer.app.ui.theme.LocalDesignStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom Windows Phone 8 Geometric Metro Icons:
 * Inspired by WP8 App Bar Icon Guidelines & NewSwipe's MetroIcons.java.
 * - Sharp StrokeCap.Butt & StrokeJoin.Miter (zero rounded line caps!)
 * - Pure 24x24 geometric coordinate space with uniform stroke width
 * - Authentic WP8 quirks (e.g., Search handle pointing bottom-left, sharp pentagon Backspace,
 *   flat angled Paintbrush, exact WP8 SDK CheckMark path, square dots).
 */
enum class MetroIconType {
    PHONE,
    PHONE_END,
    DIALPAD,
    BACKSPACE,
    SEARCH,
    PERSON_ADD,
    PERSON,
    PALETTE,
    THEME_MODE,
    SPEAKER,
    MIC_OFF,
    PAUSE,
    BLUETOOTH,
    CALL_MADE,
    CALL_RECEIVED,
    CALL_MISSED,
    VOICEMAIL,
    STAR,
    MESSAGE,
    CLOSE,
    CHECK,
    TRASH,
    ADD,
    CLOCK,
    MORE_VERT
}

@Composable
fun MetroIcon(
    type: MetroIconType,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    strokeWidth: Float = 2.0f
) {
    val isHarmony = LocalDesignStyle.current == DesignStyle.HARMONY
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        scale(scaleX = s, scaleY = s, pivot = Offset.Zero) {
            val stroke = Stroke(
                width = strokeWidth,
                cap = if (isHarmony) StrokeCap.Round else StrokeCap.Butt,
                join = if (isHarmony) StrokeJoin.Round else StrokeJoin.Miter,
                miter = 4f
            )
            drawMetroGlyph(type, tint, stroke, isHarmony)
        }
    }
}

private fun DrawScope.drawMetroGlyph(
    type: MetroIconType,
    color: Color,
    stroke: Stroke,
    isHarmony: Boolean
) {
    when (type) {
        MetroIconType.PHONE -> {
            // Crisp WP8 solid handset silhouette
            val p = Path().apply {
                moveTo(5.6f, 3.2f)
                lineTo(9.4f, 3.2f)
                lineTo(10.8f, 8.6f)
                lineTo(8.1f, 10.2f)
                cubicTo(9.4f, 12.9f, 11.1f, 14.6f, 13.8f, 15.9f)
                lineTo(15.4f, 13.2f)
                lineTo(20.8f, 14.6f)
                lineTo(20.8f, 18.4f)
                cubicTo(20.8f, 20.0f, 19.4f, 21.0f, 17.6f, 20.8f)
                cubicTo(9.8f, 20.0f, 4.0f, 14.2f, 3.2f, 6.4f)
                cubicTo(3.0f, 4.6f, 4.0f, 3.2f, 5.6f, 3.2f)
                close()
            }
            drawPath(p, color = color, style = Fill)
        }

        MetroIconType.PHONE_END -> {
            // Wide horizontal WP8 hang-up handset
            val p = Path().apply {
                moveTo(2.0f, 13.6f)
                cubicTo(5.5f, 8.4f, 18.5f, 8.4f, 22.0f, 13.6f)
                lineTo(19.6f, 16.4f)
                lineTo(15.4f, 14.6f)
                lineTo(15.4f, 12.3f)
                cubicTo(13.2f, 11.7f, 10.8f, 11.7f, 8.6f, 12.3f)
                lineTo(8.6f, 14.6f)
                lineTo(4.4f, 16.4f)
                close()
            }
            drawPath(p, color = color, style = Fill)
        }

        MetroIconType.DIALPAD -> {
            // Sharp square WP8 keypad dots vs soft circular HarmonyOS keypad dots
            val d = 3.1f
            val xs = floatArrayOf(4.2f, 10.45f, 16.7f)
            val ys = floatArrayOf(3.0f, 8.5f, 14.0f)
            if (isHarmony) {
                val r = 1.85f
                for (y in ys) {
                    for (x in xs) {
                        drawCircle(color, radius = r, center = Offset(x + d / 2f, y + d / 2f))
                    }
                }
                drawCircle(color, radius = r, center = Offset(10.45f + d / 2f, 19.3f + d / 2f))
            } else {
                for (y in ys) {
                    for (x in xs) {
                        drawRect(color, topLeft = Offset(x, y), size = Size(d, d))
                    }
                }
                drawRect(color, topLeft = Offset(10.45f, 19.3f), size = Size(d, d))
            }
        }

        MetroIconType.BACKSPACE -> {
            // Sharp WP8 pentagon + crisp X
            val p = Path().apply {
                moveTo(8.0f, 5.0f)
                lineTo(21.5f, 5.0f)
                lineTo(21.5f, 19.0f)
                lineTo(8.0f, 19.0f)
                lineTo(1.8f, 12.0f)
                close()
            }
            drawPath(p, color = color, style = stroke)
            drawLine(color, Offset(11.5f, 8.6f), Offset(18.0f, 15.4f), strokeWidth = stroke.width, cap = StrokeCap.Butt)
            drawLine(color, Offset(18.0f, 8.6f), Offset(11.5f, 15.4f), strokeWidth = stroke.width, cap = StrokeCap.Butt)
        }

        MetroIconType.SEARCH -> {
            // Authentic WP8 magnifying glass: lens top-right, handle bottom-left!
            drawCircle(color, radius = 6.4f, center = Offset(14.0f, 10.0f), style = stroke)
            drawLine(color, Offset(9.4f, 14.6f), Offset(3.5f, 20.5f), strokeWidth = stroke.width + 0.3f, cap = StrokeCap.Butt)
        }

        MetroIconType.PERSON -> {
            drawCircle(color, radius = 4.1f, center = Offset(12f, 7.5f), style = Fill)
            val body = Path().apply {
                moveTo(4.0f, 20.5f)
                cubicTo(4.0f, 15.6f, 7.6f, 13.4f, 12.0f, 13.4f)
                cubicTo(16.4f, 13.4f, 20.0f, 15.6f, 20.0f, 20.5f)
                close()
            }
            drawPath(body, color = color, style = Fill)
        }

        MetroIconType.PERSON_ADD -> {
            drawCircle(color, radius = 3.6f, center = Offset(9.5f, 7.6f), style = stroke)
            val body = Path().apply {
                moveTo(3.0f, 20.2f)
                cubicTo(3.2f, 15.8f, 6.0f, 13.8f, 9.5f, 13.8f)
                cubicTo(13.0f, 13.8f, 15.8f, 15.8f, 16.0f, 20.2f)
            }
            drawPath(body, color = color, style = stroke)
            // Sharp + sign on right
            drawLine(color, Offset(18.2f, 7.0f), Offset(18.2f, 14.6f), strokeWidth = stroke.width, cap = StrokeCap.Butt)
            drawLine(color, Offset(14.4f, 10.8f), Offset(22.0f, 10.8f), strokeWidth = stroke.width, cap = StrokeCap.Butt)
        }

        MetroIconType.PALETTE -> {
            // WP8 angled flat paintbrush (inspired by NewSwipe MetroIcons.MENU_THEME)
            rotate(degrees = 45f, pivot = Offset(12f, 12f)) {
                val brush = Path().apply {
                    moveTo(7f, 1.5f)
                    lineTo(10.8f, 1.5f)
                    lineTo(12.2f, 4.1f)
                    lineTo(13.8f, 1.5f)
                    lineTo(17f, 1.5f)
                    lineTo(17f, 9.5f)
                    lineTo(7f, 9.5f)
                    close()
                    moveTo(7f, 10.9f)
                    lineTo(17f, 10.9f)
                    lineTo(17f, 13.6f)
                    lineTo(14.2f, 15.8f)
                    lineTo(14.2f, 22.5f)
                    lineTo(9.8f, 22.5f)
                    lineTo(9.8f, 15.8f)
                    lineTo(7f, 13.6f)
                    close()
                    addOval(androidx.compose.ui.geometry.Rect(10.8f, 19.0f, 13.2f, 21.4f))
                    fillType = PathFillType.EvenOdd
                }
                drawPath(brush, color = color, style = Fill)
            }
        }

        MetroIconType.THEME_MODE -> {
            // Geometric half-filled contrast circle (Dark/Light WP8 toggle)
            drawCircle(color, radius = 8.4f, center = Offset(12f, 12f), style = stroke)
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(3.6f, 3.6f),
                size = Size(16.8f, 16.8f),
                style = Fill
            )
        }

        MetroIconType.SPEAKER -> {
            // Solid WP8 speaker cone + sharp arcs
            val cone = Path().apply {
                moveTo(2.8f, 9.0f)
                lineTo(7.2f, 9.0f)
                lineTo(12.2f, 4.4f)
                lineTo(12.2f, 19.6f)
                lineTo(7.2f, 15.0f)
                lineTo(2.8f, 15.0f)
                close()
            }
            drawPath(cone, color = color, style = Fill)
            drawArc(
                color = color,
                startAngle = -48f,
                sweepAngle = 96f,
                useCenter = false,
                topLeft = Offset(9.5f, 7.6f),
                size = Size(8.8f, 8.8f),
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = -46f,
                sweepAngle = 92f,
                useCenter = false,
                topLeft = Offset(6.5f, 3.8f),
                size = Size(15.6f, 16.4f),
                style = stroke
            )
        }

        MetroIconType.MIC_OFF -> {
            drawRect(color, topLeft = Offset(9.2f, 3.2f), size = Size(5.6f, 10.6f), style = stroke)
            drawArc(
                color = color,
                startAngle = 0f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(5.8f, 6.8f),
                size = Size(12.4f, 10.6f),
                style = stroke
            )
            drawLine(color, Offset(12f, 17.4f), Offset(12f, 21f), strokeWidth = stroke.width)
            drawLine(color, Offset(8.5f, 21f), Offset(15.5f, 21f), strokeWidth = stroke.width)
            drawLine(color, Offset(3.5f, 3.5f), Offset(20.5f, 20.5f), strokeWidth = stroke.width + 0.3f)
        }

        MetroIconType.PAUSE -> {
            drawRect(color, topLeft = Offset(6.2f, 4.5f), size = Size(3.6f, 15.0f))
            drawRect(color, topLeft = Offset(14.2f, 4.5f), size = Size(3.6f, 15.0f))
        }

        MetroIconType.BLUETOOTH -> {
            val p = Path().apply {
                moveTo(6.5f, 7.2f)
                lineTo(17.2f, 16.5f)
                lineTo(11.8f, 21.0f)
                lineTo(11.8f, 3.0f)
                lineTo(17.2f, 7.5f)
                lineTo(6.5f, 16.8f)
            }
            drawPath(p, color = color, style = stroke)
        }

        MetroIconType.CALL_MADE -> {
            drawLine(color, Offset(5.5f, 18.5f), Offset(18.0f, 6.0f), strokeWidth = stroke.width)
            val head = Path().apply {
                moveTo(9.5f, 6.0f)
                lineTo(18.0f, 6.0f)
                lineTo(18.0f, 14.5f)
            }
            drawPath(head, color = color, style = stroke)
        }

        MetroIconType.CALL_RECEIVED -> {
            drawLine(color, Offset(18.5f, 5.5f), Offset(6.0f, 18.0f), strokeWidth = stroke.width)
            val head = Path().apply {
                moveTo(14.5f, 18.0f)
                lineTo(6.0f, 18.0f)
                lineTo(6.0f, 9.5f)
            }
            drawPath(head, color = color, style = stroke)
        }

        MetroIconType.CALL_MISSED -> {
            val p = Path().apply {
                moveTo(19.5f, 7.0f)
                lineTo(12.0f, 15.5f)
                lineTo(5.0f, 8.5f)
            }
            drawPath(p, color = color, style = stroke)
            val head = Path().apply {
                moveTo(5.0f, 15.0f)
                lineTo(5.0f, 8.5f)
                lineTo(11.5f, 8.5f)
            }
            drawPath(head, color = color, style = stroke)
        }

        MetroIconType.VOICEMAIL -> {
            drawCircle(color, radius = 3.8f, center = Offset(6.6f, 12f), style = stroke)
            drawCircle(color, radius = 3.8f, center = Offset(17.4f, 12f), style = stroke)
            drawLine(color, Offset(6.6f, 15.8f), Offset(17.4f, 15.8f), strokeWidth = stroke.width)
        }

        MetroIconType.STAR -> {
            val star = Path()
            val outer = 9.5f
            val inner = 4.0f
            for (i in 0 until 10) {
                val r = if (i % 2 == 0) outer else inner
                val rad = Math.toRadians((i * 36 - 90).toDouble())
                val x = 12f + (r * cos(rad)).toFloat()
                val y = 12f + (r * sin(rad)).toFloat()
                if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
            }
            star.close()
            drawPath(star, color = color, style = Fill)
        }

        MetroIconType.MESSAGE -> {
            // Sharp WP8 Messaging speech tile
            val p = Path().apply {
                moveTo(3.0f, 4.5f)
                lineTo(21.0f, 4.5f)
                lineTo(21.0f, 16.5f)
                lineTo(10.5f, 16.5f)
                lineTo(6.0f, 20.8f)
                lineTo(6.0f, 16.5f)
                lineTo(3.0f, 16.5f)
                close()
            }
            drawPath(p, color = color, style = stroke)
        }

        MetroIconType.CLOSE -> {
            drawLine(color, Offset(5.0f, 5.0f), Offset(19.0f, 19.0f), strokeWidth = stroke.width)
            drawLine(color, Offset(19.0f, 5.0f), Offset(5.0f, 19.0f), strokeWidth = stroke.width)
        }

        MetroIconType.CHECK -> {
            // Official WP8 SDK CheckMark path scaled to 24x24:
            // "M0,123 L39,93 L124,164 L256,18 L295,49 L124,240 z"
            val sx = 18f / 295f
            val sy = 16f / 240f
            val ox = 3f
            val oy = 4f
            val p = Path().apply {
                moveTo(ox + 0f * sx, oy + 123f * sy)
                lineTo(ox + 39f * sx, oy + 93f * sy)
                lineTo(ox + 124f * sx, oy + 164f * sy)
                lineTo(ox + 256f * sx, oy + 18f * sy)
                lineTo(ox + 295f * sx, oy + 49f * sy)
                lineTo(ox + 124f * sx, oy + 240f * sy)
                close()
            }
            drawPath(p, color = color, style = Fill)
        }

        MetroIconType.TRASH -> {
            drawLine(color, Offset(3.5f, 6.5f), Offset(20.5f, 6.5f), strokeWidth = stroke.width)
            val p = Path().apply {
                moveTo(9f, 6.5f)
                lineTo(9f, 3.5f)
                lineTo(15f, 3.5f)
                lineTo(15f, 6.5f)
                moveTo(6f, 6.5f)
                lineTo(6f, 20.5f)
                lineTo(18f, 20.5f)
                lineTo(18f, 6.5f)
            }
            drawPath(p, color = color, style = stroke)
            drawLine(color, Offset(10f, 10f), Offset(10f, 17f), strokeWidth = stroke.width)
            drawLine(color, Offset(14f, 10f), Offset(14f, 17f), strokeWidth = stroke.width)
        }

        MetroIconType.ADD -> {
            drawLine(color, Offset(12f, 4.5f), Offset(12f, 19.5f), strokeWidth = stroke.width, cap = stroke.cap)
            drawLine(color, Offset(4.5f, 12f), Offset(19.5f, 12f), strokeWidth = stroke.width, cap = stroke.cap)
        }

        MetroIconType.CLOCK -> {
            drawCircle(color, radius = 8.6f, center = Offset(12f, 12f), style = stroke)
            drawLine(color, Offset(12f, 7.2f), Offset(12f, 12.2f), strokeWidth = stroke.width, cap = stroke.cap)
            drawLine(color, Offset(12f, 12.2f), Offset(15.6f, 14.6f), strokeWidth = stroke.width, cap = stroke.cap)
        }

        MetroIconType.MORE_VERT -> {
            val r = 1.65f
            drawCircle(color, radius = r, center = Offset(12f, 5.5f))
            drawCircle(color, radius = r, center = Offset(12f, 12f))
            drawCircle(color, radius = r, center = Offset(12f, 18.5f))
        }
    }
}
