"""Generates the grade icons from one set of shapes on a 24x24 grid.

Writes:
- app/src/main/java/com/trophytracker/app/ui/components/GradeIcon.kt (drawn in Compose with theme colours)
- app/src/main/res/drawable/ic_grade_*.xml (vector drawables for the home-screen widget)

Run from the TrophyTracker folder:  python3 tools/grade_icons.py
"""
import math
import os


def f(v): return ('%.2f' % v).rstrip('0').rstrip('.')

def star(cx, cy, ro, ri, rot=-90):
    pts = []
    for i in range(10):
        r = ro if i % 2 == 0 else ri
        a = math.radians(rot + i * 36)
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return 'M' + ' L'.join(f'{f(x)} {f(y)}' for x, y in pts) + ' Z'

def leaf(px, py, ang, length=2.9, width=1.25):
    """Lens-shaped leaf starting at (px,py) pointing along ang (degrees)."""
    a = math.radians(ang)
    dx, dy = math.cos(a), math.sin(a)
    nx, ny = -dy, dx
    ex, ey = px + dx * length, py + dy * length
    mx, my = px + dx * length / 2, py + dy * length / 2
    c1 = (mx + nx * width, my + ny * width)
    c2 = (mx - nx * width, my - ny * width)
    return f'M{f(px)} {f(py)} Q{f(c1[0])} {f(c1[1])} {f(ex)} {f(ey)} Q{f(c2[0])} {f(c2[1])} {f(px)} {f(py)} Z'

def laurel(side):
    """side=-1 left, +1 right. A curved branch with broad leaves on its outer side."""
    cx, cy, r = 12, 11.4, 9.4
    def pt(a):
        rad = math.radians(a)
        x, y = cx + r * math.cos(rad), cy + r * math.sin(rad)
        return (x, y) if side < 0 else (24 - x, y)
    def mirror(ang):
        return ang if side < 0 else 180 - ang
    a0, a1 = 98, 192
    p0, p1 = pt(a0), pt(a1)
    sweep = 1 if side < 0 else 0
    stem = f'M{f(p0[0])} {f(p0[1])} A{f(r)} {f(r)} 0 0 {sweep} {f(p1[0])} {f(p1[1])}'
    leaves = []
    for a in (112, 135, 158, 181):
        x, y = pt(a)
        leaves.append(leaf(x, y, mirror(a + 90 + 40), length=3.1, width=1.55))
    for a in (124, 147, 170):
        x, y = pt(a)
        leaves.append(leaf(x, y, mirror(a + 90 - 38), length=2.3, width=1.1))
    leaves.append(leaf(p1[0], p1[1], mirror(a1 + 90 + 8), length=2.8, width=1.35))
    return stem, leaves

BOWL = 'M6.5 3.5H17.5V8C17.5 11.3 15 14 12 14C9 14 6.5 11.3 6.5 8Z'
BOWL_R = 'M12 3.5H17.5V8C17.5 11.3 15 14 12 14Z'
STEM = 'M10.8 13.6H13.2V16.8H10.8Z'
BASE = 'M8 17.2Q8 16.5 8.7 16.5H15.3Q16 16.5 16 17.2V20.5H8Z'
BASE_R = 'M12 16.5H15.3Q16 16.5 16 17.2V20.5H12Z'
H_L = 'M6.7 5.6H5.1Q4 5.6 4 6.7Q4 10 7.4 10.9'
H_R = 'M17.3 5.6H18.9Q20 5.6 20 6.7Q20 10 16.6 10.9'
RIM = 'M6.5 3.5H17.5V5.1H6.5Z'
PLAQUE = 'M10 18.1H14V19.2H10Z'

def build(grade):
    L = []
    if grade == 'platinum':
        for side, role in ((-1, 'main'), (1, 'shade')):
            stem, leaves = laurel(side)
            L.append([stem, role, 1.1])
            for lf in leaves: L.append([lf, role, 0])
    if grade in ('silver', 'gold', 'platinum'):
        L += [[H_L, 'main', 1.5], [H_R, 'shade', 1.5]]
    L += [[BOWL, 'main', 0], [BOWL_R, 'shade', 0]]
    if grade in ('silver', 'gold', 'platinum'):
        L.append([RIM, 'light', 0])
    if grade in ('gold', 'platinum'):
        L.append([star(12, 8.9, 2.7, 1.15), 'light', 0])
    L += [[STEM, 'shade', 0], [BASE, 'main', 0], [BASE_R, 'shade', 0]]
    if grade in ('gold', 'platinum'):
        L.append([PLAQUE, 'light', 0])
    return L


GRADES = ['bronze', 'silver', 'gold', 'platinum']
# Each grade is drawn a step larger than the one below it, centred in the icon's box.
SCALE = {'bronze': 0.7, 'silver': 0.8, 'gold': 0.9, 'platinum': 1.0}
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
layers = {g: build(g) for g in GRADES}

# ---- Kotlin source ----
kt = []
kt.append('''package com.trophytracker.app.ui.components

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
import androidx.compose.ui.graphics.graphicsLayer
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
 * Each grade is also drawn a step larger: bronze fills 70% of the icon's box, platinum all of it.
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

private fun tones(base: Color) = Tones(base, mix(base, Color.Black, 0.28f), mix(base, Color.White, 0.62f))

/** Moves [c] [amount] of the way to the grey of the same luminance (Rec. 709 weights, as ColorMatrix.setToSaturation uses). */
private fun desaturate(c: Color, amount: Float): Color {
    val grey = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
    return mix(c, Color(grey, grey, grey), amount)
}

/** The grade's colour; for an unearned trophy, [UNEARNED_DESATURATION] of its saturation is taken away. */
private fun tones(grade: Grade, earned: Boolean, viz: VizColors): Tones =
    tones(if (earned) viz.grade(grade) else desaturate(viz.grade(grade), UNEARNED_DESATURATION))

private const val UNEARNED_DESATURATION = 0.5f
private const val UNEARNED_ALPHA = 0.5f

/** The grade's trophy icon: in full colour when [earned]; otherwise half desaturated at 50% opacity. */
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
    val gradeScale = GRADE_SCALE.getValue(grade)
    val semantics = if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier
    // The layer's alpha fades the icon as a whole, so overlapping shapes don't show through each other.
    val fade = if (earned) Modifier else Modifier.graphicsLayer { alpha = UNEARNED_ALPHA }
    Canvas(modifier.size(size).then(fade).then(semantics)) {
        scale(this.size.minDimension / 24f, pivot = Offset.Zero) {
            scale(gradeScale, pivot = Offset(12f, 12f)) {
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
}

// Generated by tools/grade_icons.py, which also writes res/drawable/ic_grade_*.xml.
private val GRADE_SCALE: Map<Grade, Float> = mapOf(''' + ', '.join(f'Grade.{g.upper()} to {SCALE[g]}f' for g in GRADES) + ''')

private val GRADE_LAYERS: Map<Grade, List<Layer>> = mapOf(''')
for g in GRADES:
    kt.append(f'    Grade.{g.upper()} to listOf(')
    for d, role, sw in layers[g]:
        tone = 'Tone.' + role.upper()
        if sw:
            kt.append(f'        Layer("{d}", {tone}, stroke = {sw}f),')
        else:
            kt.append(f'        Layer("{d}", {tone}),')
    kt.append('    ),')
kt.append(')\n')
open(f'{root}/app/src/main/java/com/trophytracker/app/ui/components/GradeIcon.kt', 'w').write('\n'.join(kt))

# ---- Widget vector drawables (the widget is always dark, so dark-theme grade colours) ----
DARK = {'platinum': '#9B8CF2', 'gold': '#D28E05', 'silver': '#8B9EB1', 'bronze': '#C46536'}
def mix(a, b, t):
    pa = [int(a[i:i+2], 16) for i in (1, 3, 5)]
    pb = [int(b[i:i+2], 16) for i in (1, 3, 5)]
    return '#' + ''.join('%02X' % round(x + (y - x) * t) for x, y in zip(pa, pb))
for g in GRADES:
    base = DARK[g]
    tone = {'main': base, 'shade': mix(base, '#000000', 0.28), 'light': mix(base, '#FFFFFF', 0.62)}
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             f'<!-- {g.capitalize()} grade icon. Same shapes as GradeIcon.kt; keep the two in step. -->',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="24dp"', '    android:height="24dp"',
             '    android:viewportWidth="24"', '    android:viewportHeight="24">']
    k = SCALE[g]
    lines.append(f'    <group android:pivotX="12" android:pivotY="12" android:scaleX="{k}" android:scaleY="{k}">')
    for d, role, sw in layers[g]:
        if sw:
            lines.append(f'        <path android:pathData="{d}" android:strokeColor="{tone[role]}" android:strokeWidth="{sw}"'
                         ' android:strokeLineCap="round" android:strokeLineJoin="round" />')
        else:
            lines.append(f'        <path android:pathData="{d}" android:fillColor="{tone[role]}" />')
    lines.append('    </group>')
    lines.append('</vector>\n')
    open(f'{root}/app/src/main/res/drawable/ic_grade_{g}.xml', 'w').write('\n'.join(lines))
print('written')
