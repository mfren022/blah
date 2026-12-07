package com.trophytracker.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trophytracker.app.data.model.Grade
import com.trophytracker.app.ui.theme.LocalViz
import com.trophytracker.app.ui.theme.VizColors

/*
 * Flat trophy icons, one per grade. Each grade adds detail to the one below it:
 * - bronze is a plain cup;
 * - silver adds handles and a rim;
 * - gold adds a star and a plaque;
 * - platinum adds a laurel wreath.
 * Shapes sit on a 24x24 grid. The widget draws the same shapes from res/drawable/ic_grade_*.xml.
 */

private enum class Tone { MAIN, SHADE, LIGHT }

/** One shape of an icon: filled, or stroked when [stroke] is above zero. */
private class Layer(val data: String, val tone: Tone, val stroke: Float = 0f) {
    val path: Path by lazy { PathParser().parsePathString(data).toPath() }
}

private class Tones(val main: Color, val shade: Color, val light: Color) {
    operator fun get(tone: Tone) = when (tone) {
        Tone.MAIN -> main
        Tone.SHADE -> shade
        Tone.LIGHT -> light
    }
}

/** Straight sRGB mix, matching the colours baked into the widget drawables. */
private fun mix(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
)

private fun tones(grade: Grade, earned: Boolean, viz: VizColors): Tones =
    if (earned) {
        val base = viz.grade(grade)
        Tones(base, mix(base, Color.Black, 0.28f), mix(base, Color.White, 0.62f))
    } else {
        // Greyed out: neutral steps between the card surface and secondary text.
        Tones(mix(viz.surface, viz.textSecondary, 0.45f), mix(viz.surface, viz.textSecondary, 0.32f), mix(viz.surface, viz.textSecondary, 0.65f))
    }

/** The grade's trophy icon, in colour when [earned], greyed out otherwise. */
@Composable
fun GradeIcon(
    grade: Grade,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    earned: Boolean = true,
    contentDescription: String? = grade.label,
) {
    val viz = LocalViz.current
    val tones = remember(grade, earned, viz) { tones(grade, earned, viz) }
    val layers = GRADE_LAYERS.getValue(grade)
    val semantics = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    Canvas(modifier.size(size).then(semantics)) {
        scale(this.size.minDimension / 24f, pivot = Offset.Zero) {
            layers.forEach { layer ->
                if (layer.stroke > 0f) {
                    drawPath(layer.path, tones[layer.tone], style = Stroke(width = layer.stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
                } else {
                    drawPath(layer.path, tones[layer.tone])
                }
            }
        }
    }
}

// Generated from the same geometry as res/drawable/ic_grade_*.xml; keep the two in step.
private val GRADE_LAYERS: Map<Grade, List<Layer>> = mapOf(
    Grade.BRONZE to listOf(
        Layer("M6.5 3.5H17.5V8C17.5 11.3 15 14 12 14C9 14 6.5 11.3 6.5 8Z", Tone.MAIN),
        Layer("M12 3.5H17.5V8C17.5 11.3 15 14 12 14Z", Tone.SHADE),
        Layer("M10.8 13.6H13.2V16.8H10.8Z", Tone.SHADE),
        Layer("M8 17.2Q8 16.5 8.7 16.5H15.3Q16 16.5 16 17.2V20.5H8Z", Tone.MAIN),
        Layer("M12 16.5H15.3Q16 16.5 16 17.2V20.5H12Z", Tone.SHADE),
    ),
    Grade.SILVER to listOf(
        Layer("M6.7 5.6H5.1Q4 5.6 4 6.7Q4 10 7.4 10.9", Tone.MAIN, stroke = 1.5f),
        Layer("M17.3 5.6H18.9Q20 5.6 20 6.7Q20 10 16.6 10.9", Tone.SHADE, stroke = 1.5f),
        Layer("M6.5 3.5H17.5V8C17.5 11.3 15 14 12 14C9 14 6.5 11.3 6.5 8Z", Tone.MAIN),
        Layer("M12 3.5H17.5V8C17.5 11.3 15 14 12 14Z", Tone.SHADE),
        Layer("M6.5 3.5H17.5V5.1H6.5Z", Tone.LIGHT),
        Layer("M10.8 13.6H13.2V16.8H10.8Z", Tone.SHADE),
        Layer("M8 17.2Q8 16.5 8.7 16.5H15.3Q16 16.5 16 17.2V20.5H8Z", Tone.MAIN),
        Layer("M12 16.5H15.3Q16 16.5 16 17.2V20.5H12Z", Tone.SHADE),
    ),
    Grade.GOLD to listOf(
        Layer("M6.7 5.6H5.1Q4 5.6 4 6.7Q4 10 7.4 10.9", Tone.MAIN, stroke = 1.5f),
        Layer("M17.3 5.6H18.9Q20 5.6 20 6.7Q20 10 16.6 10.9", Tone.SHADE, stroke = 1.5f),
        Layer("M6.5 3.5H17.5V8C17.5 11.3 15 14 12 14C9 14 6.5 11.3 6.5 8Z", Tone.MAIN),
        Layer("M12 3.5H17.5V8C17.5 11.3 15 14 12 14Z", Tone.SHADE),
        Layer("M6.5 3.5H17.5V5.1H6.5Z", Tone.LIGHT),
        Layer("M12 6.2 L12.68 7.97 L14.57 8.07 L13.09 9.26 L13.59 11.08 L12 10.05 L10.41 11.08 L10.91 9.26 L9.43 8.07 L11.32 7.97 Z", Tone.LIGHT),
        Layer("M10.8 13.6H13.2V16.8H10.8Z", Tone.SHADE),
        Layer("M8 17.2Q8 16.5 8.7 16.5H15.3Q16 16.5 16 17.2V20.5H8Z", Tone.MAIN),
        Layer("M12 16.5H15.3Q16 16.5 16 17.2V20.5H12Z", Tone.SHADE),
        Layer("M10 18.1H14V19.2H10Z", Tone.LIGHT),
    ),
    Grade.PLATINUM to listOf(
        Layer("M10.69 20.71 A9.4 9.4 0 0 1 2.81 9.45", Tone.MAIN, stroke = 1.1f),
        Layer("M8.48 20.12 Q9.12 18.02 7.02 17.38 Q6.38 19.47 8.48 20.12 Z", Tone.MAIN),
        Layer("M5.35 18.05 Q6.76 16.37 5.08 14.96 Q3.67 16.64 5.35 18.05 Z", Tone.MAIN),
        Layer("M3.28 14.92 Q5.24 13.93 4.24 11.97 Q2.29 12.97 3.28 14.92 Z", Tone.MAIN),
        Layer("M2.6 11.24 Q4.79 11.08 4.64 8.9 Q2.45 9.05 2.6 11.24 Z", Tone.MAIN),
        Layer("M6.74 19.19 Q5.52 18.18 4.45 19.35 Q5.67 20.37 6.74 19.19 Z", Tone.MAIN),
        Layer("M4.12 16.52 Q3.39 15.11 1.94 15.77 Q2.67 17.19 4.12 16.52 Z", Tone.MAIN),
        Layer("M2.74 13.03 Q2.62 11.45 1.03 11.49 Q1.15 13.08 2.74 13.03 Z", Tone.MAIN),
        Layer("M2.81 9.45 Q4.55 8.59 3.76 6.81 Q2.02 7.67 2.81 9.45 Z", Tone.MAIN),
        Layer("M13.31 20.71 A9.4 9.4 0 0 0 21.19 9.45", Tone.SHADE, stroke = 1.1f),
        Layer("M15.52 20.12 Q17.62 19.47 16.98 17.38 Q14.88 18.02 15.52 20.12 Z", Tone.SHADE),
        Layer("M18.65 18.05 Q20.33 16.64 18.92 14.96 Q17.24 16.37 18.65 18.05 Z", Tone.SHADE),
        Layer("M20.72 14.92 Q21.71 12.97 19.76 11.97 Q18.76 13.93 20.72 14.92 Z", Tone.SHADE),
        Layer("M21.4 11.24 Q21.55 9.05 19.36 8.9 Q19.21 11.08 21.4 11.24 Z", Tone.SHADE),
        Layer("M17.26 19.19 Q18.33 20.37 19.55 19.35 Q18.48 18.18 17.26 19.19 Z", Tone.SHADE),
        Layer("M19.88 16.52 Q21.33 17.19 22.06 15.77 Q20.61 15.11 19.88 16.52 Z", Tone.SHADE),
        Layer("M21.26 13.03 Q22.85 13.08 22.97 11.49 Q21.38 11.45 21.26 13.03 Z", Tone.SHADE),
        Layer("M21.19 9.45 Q21.98 7.67 20.24 6.81 Q19.45 8.59 21.19 9.45 Z", Tone.SHADE),
        Layer("M6.7 5.6H5.1Q4 5.6 4 6.7Q4 10 7.4 10.9", Tone.MAIN, stroke = 1.5f),
        Layer("M17.3 5.6H18.9Q20 5.6 20 6.7Q20 10 16.6 10.9", Tone.SHADE, stroke = 1.5f),
        Layer("M6.5 3.5H17.5V8C17.5 11.3 15 14 12 14C9 14 6.5 11.3 6.5 8Z", Tone.MAIN),
        Layer("M12 3.5H17.5V8C17.5 11.3 15 14 12 14Z", Tone.SHADE),
        Layer("M6.5 3.5H17.5V5.1H6.5Z", Tone.LIGHT),
        Layer("M12 6.2 L12.68 7.97 L14.57 8.07 L13.09 9.26 L13.59 11.08 L12 10.05 L10.41 11.08 L10.91 9.26 L9.43 8.07 L11.32 7.97 Z", Tone.LIGHT),
        Layer("M10.8 13.6H13.2V16.8H10.8Z", Tone.SHADE),
        Layer("M8 17.2Q8 16.5 8.7 16.5H15.3Q16 16.5 16 17.2V20.5H8Z", Tone.MAIN),
        Layer("M12 16.5H15.3Q16 16.5 16 17.2V20.5H12Z", Tone.SHADE),
        Layer("M10 18.1H14V19.2H10Z", Tone.LIGHT),
    ),
)
