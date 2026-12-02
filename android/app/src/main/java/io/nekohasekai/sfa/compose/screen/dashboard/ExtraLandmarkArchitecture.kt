package io.nekohasekai.sfa.compose.screen.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class PrintTone { Ink, Fine, Brass, Stone, Slate, Recess, Gilt }
private data class PlateMark(val path: Path, val fill: PrintTone?, val outline: PrintTone?, val stroke: Stroke)

/** Plates share the same drawing scale. Closed masses precede the finer incised lines on each face. */
private class Engraving {
    val marks = mutableListOf<PlateMark>()
    private var origin = Offset.Zero

    fun at(x: Int, y: Int = 0, block: Engraving.() -> Unit) {
        val previous = origin
        origin += Offset(x.toFloat(), y.toFloat())
        block()
        origin = previous
    }

    fun shape(data: String, fill: PrintTone = PrintTone.Stone, edge: PrintTone = PrintTone.Ink, width: Float = .85f) {
        add(data, fill, edge, width)
    }

    fun trace(data: String, tone: PrintTone = PrintTone.Fine, width: Float = .55f) {
        add(data, null, tone, width)
    }

    fun line(x1: Number, y1: Number, x2: Number, y2: Number, tone: PrintTone = PrintTone.Fine, width: Float = .55f) {
        trace("M$x1,$y1 L$x2,$y2", tone, width)
    }

    fun ellipse(x: Double, y: Double, rx: Double, ry: Double, fill: PrintTone, edge: PrintTone = PrintTone.Ink) {
        shape("M ${x-rx},$y a $rx,$ry 0 1,0 ${rx*2},0 a $rx,$ry 0 1,0 ${-rx*2},0 Z", fill, edge, .7f)
    }

    private fun add(data: String, fill: PrintTone?, outline: PrintTone, width: Float) {
        val path = PathParser().parsePathString(data).toPath()
        path.translate(origin)
        marks += PlateMark(path, fill, outline, Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ExtraLandmarkArchitecture(id: String, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    val dark = ink.luminance() > .5f
    val brass = if (dark) Color(0xffd7b97e) else Color(0xff826330)
    val slate = if (dark) Color(0xff95adb5) else Color(0xff46626d)
    val colors = remember(ink, dark) {
        mapOf(PrintTone.Ink to ink.copy(alpha = .94f), PrintTone.Fine to ink.copy(alpha = .65f),
            PrintTone.Brass to brass, PrintTone.Stone to ink.copy(alpha = .09f), PrintTone.Slate to slate.copy(alpha = .38f),
            PrintTone.Recess to slate.copy(alpha = .58f), PrintTone.Gilt to brass.copy(alpha = .23f))
    }
    val marks = remember(id) {
        Engraving().apply {
            when (id) {
                "marina-bay" -> marinaBay()
                "supertree" -> supertree()
                "big-ben" -> elizabethTower()
                "tower-bridge" -> towerBridge()
                "bank-of-china" -> bankOfChina()
                "clock-tower-hk" -> kowloonClock()
                "brandenburg" -> brandenburg()
                "berlin-tv" -> televisionTower()
                "n-seoul" -> namsanTower()
                "gyeongbokgung" -> throneHall()
            }
        }.marks
    }
    Canvas(modifier) {
        val ratio = minOf(size.width / 320f, size.height / 128f)
        withTransform({
            translate((size.width - 320f * ratio) / 2f, (size.height - 128f * ratio) / 2f)
            scale(ratio, ratio, Offset.Zero)
        }) {
            for (mark in marks) {
                mark.fill?.let { drawPath(mark.path, colors.getValue(it)) }
                mark.outline?.let { drawPath(mark.path, colors.getValue(it), style = mark.stroke) }
            }
        }
    }
}

private fun Engraving.dial(cx: Double, cy: Double, rx: Double, ry: Double) {
    ellipse(cx, cy, rx, ry, PrintTone.Gilt, PrintTone.Brass)
    for (i in 0 until 12) {
        val angle = i * PI / 6
        line(cx + cos(angle)*rx*.77, cy + sin(angle)*ry*.77,
            cx + cos(angle)*rx*.92, cy + sin(angle)*ry*.92, PrintTone.Ink, .65f)
    }
    trace("M${cx-rx*.43},${cy-ry*.30} L$cx,$cy L${cx+rx*.38},${cy-ry*.65}", PrintTone.Ink, .95f)
}

private fun Engraving.marinaBay() {
    // Three paired, splayed hotel towers carry one continuous cantilever.
    for ((index, x) in listOf(71, 129, 187).withIndex()) at(x, -index) {
        shape("M8,113 Q18,82 18,39 L36,36 Q37,81 31,112 Z")
        shape("M31,112 Q38,78 36,36 L47,40 Q48,81 43,114 Z", PrintTone.Recess)
        shape("M-1,113 Q6,82 16,40 L19,40 Q18,78 10,113 Z", PrintTone.Slate)
        for (i in 0..13) {
            val t = i / 14.0
            val y = 43 + t*69
            line(18-t*t*9, y, 35.5-t*t*5, y-2.4, PrintTone.Fine, .54f)
            line(36.7-t*t*5, y-2, 46-t*t*3, y+1, PrintTone.Fine, .44f)
        }
        trace("M22,42 Q23,80 16,111 M29,41 Q30,79 24,111", PrintTone.Brass, .65f)
    }
    shape("M59,36 Q110,31 190,27 Q230,25 257,27 Q248,36 219,38 L81,44 Q66,43 59,36 Z", PrintTone.Slate)
    trace("M65,36 Q147,30 247,28 M72,40 Q151,33 235,32", PrintTone.Brass, 1f)
    trace("M78,33 Q157,24 225,24 L241,26", PrintTone.Fine, .75f)
    for (x in 95..218 step 11) {
        val y = 30.9-(x-95)*.054
        trace("M$x,$y l0,-3.1 m-2.5,1.2 q2,-3.4 4.8,-1.1", PrintTone.Fine, .65f)
    }
    trace("M54,115 Q110,111 170,113 T260,112 M83,118 L123,117 M174,119 L220,117 M226,115 L243,115", PrintTone.Fine, .55f)
}

private fun Engraving.supertree() {
    shape("M148,117 Q151,105 151,82 Q148,58 135,50 Q153,58 161,53 Q167,60 183,50 Q169,64 168,81 Q166,105 172,117 Z", PrintTone.Slate)
    for (i in 0..7) {
        val x=150+i*2.6
        trace("M$x,115 Q${x+4},85 ${x-1},65 Q${x-3},52 ${129+i*9},45", if (i%3==0) PrintTone.Brass else PrintTone.Fine, .72f)
    }
    // The woven, open crown fans out from a narrow living trunk.
    for (i in -9..9) {
        val spread=i/9.0
        val x=160+spread*73
        val y=31+8*spread*spread
        trace("M${160+spread*8},79 Q${160+spread*15},61 ${160+spread*36},52 Q${x-spread*10},45 $x,$y",
            if (i%3==0) PrintTone.Brass else PrintTone.Ink, if (i%3==0) 1.15f else .7f)
        trace("M${160+spread*36},52 Q${x+3},41 ${x+spread*6+3},${y-4}", PrintTone.Fine, .48f)
    }
    trace("M84,34 C98,16 213,16 236,34 C231,47 108,51 84,34 Z M91,37 C127,23 202,23 230,37", PrintTone.Brass, .82f)
    trace("M99,42 C137,53 197,50 222,42 M114,49 C143,59 180,58 207,48 M132,57 C146,65 174,65 190,57", PrintTone.Fine)
    for (i in 0..15) {
        val a=i*2*PI/16
        val x=160+70*cos(a); val y=34+12*sin(a)
        trace("M$x,$y l-1.6,-4.0 m1.6,4 l2.4,-4.8", PrintTone.Fine, .5f)
    }
    trace("M136,118 Q162,114 181,118 M145,120 L174,119", PrintTone.Fine)
}

private fun Engraving.elizabethTower() {
    shape("M136,118 L136,66 L143,61 L171,61 L179,66 L179,118 Z")
    shape("M169,66 L179,61 L179,117 L169,119 Z", PrintTone.Slate)
    for (x in listOf(138,142,148,153,159,164,168,174,178)) line(x,76,x,117,PrintTone.Fine,.55f)
    for (x in listOf(146,154,162)) trace("M$x,111 V89 q2,-6 4,0 v22", PrintTone.Ink,.7f)
    shape("M133,69 L133,47 L168,47 L181,43 L181,65 L168,72 Z", PrintTone.Stone)
    shape("M168,47 L181,43 L181,65 L168,72 Z", PrintTone.Recess)
    dial(151.0,58.6,10.6,10.2); dial(174.2,56.8,4.7,8.3)
    trace("M134,46 L168,46 L181,42 M133,70 L168,73 L181,67 M138,77 L169,79 L177,75",PrintTone.Brass,.75f)
    shape("M134,45 L138,40 L140,29 L165,29 L169,39 L178,36 L181,42 L168,46 Z", PrintTone.Slate)
    for (x in 141..164 step 4) trace("M$x,40 v-7 q1.1,-3.5 2.2,0 v7",PrintTone.Ink,.65f)
    shape("M137,29 L147,18 L153,10 L161,21 L168,28 L155,32 Z",PrintTone.Recess)
    trace("M151,27 L153,11 L157,28 M134,46 L135,33 L137,43 M166,45 L168,29 L170,43 M176,42 L178,30 L180,40",PrintTone.Brass,.85f)
    trace("M151,12 L153,4 L155,12 M153,4 V1 M135,119 L169,121 L182,117",PrintTone.Ink,.75f)
}

private fun Engraving.bridgeTower(x: Int) = at(x) {
    shape("M-11,98 V50 L-7,45 L11,45 L15,50 V98 Z")
    shape("M8,96 V49 L15,47 V98 Z",PrintTone.Slate)
    shape("M-6,97 V85 Q0,71 6,85 V97 Z",PrintTone.Recess)
    shape("M-10,53 L-8,39 L-5,37 L-2,29 L6,37 L9,39 L12,50 Z",PrintTone.Slate)
    for (n in listOf(-10,8)) at(n) {
        shape("M-2,74 V45 L0,37 L2,45 V74 Z")
        trace("M-2.8,45 L0,33 L2.8,45 M0,33 V29",PrintTone.Brass,.7f)
    }
    for (n in listOf(-5,0,5)) trace("M$n,64 v-5 q1.2,-3.6 2.4,0 v5",PrintTone.Ink,.6f)
    trace("M-11,70 H13 M-11,73 H13 M-12,97 H16",PrintTone.Ink,.85f)
    shape("M-16,98 H18 L22,108 L17,112 H-20 L-22,109 Z",PrintTone.Slate)
}

private fun Engraving.towerBridge() {
    trace("M37,91 Q79,85 114,52 M41,92 Q79,90 115,57 M206,53 Q238,82 284,90 M206,58 Q245,90 281,93",PrintTone.Brass,1.1f)
    for (i in 1..8) {
        val t=i/9.0; val top=91-39*t*t
        line(38+76*t,top,38+76*t,94)
        line(284-77*t,top,284-77*t,94)
    }
    shape("M117,55 L205,55 V62 H117 Z",PrintTone.Slate)
    for (x in 121..198 step 8) trace("M$x,61 l4,-5 l4,5",PrintTone.Fine,.55f)
    shape("M32,92 L121,92 L121,96 H34 Z");shape("M200,92 H287 L285,96 H200 Z")
    shape("M120,92 L157,78 L158,80 L123,97 Z",PrintTone.Slate)
    shape("M199,92 L167,77 L165,79 L197,97 Z",PrintTone.Slate)
    bridgeTower(115);bridgeTower(205)
    trace("M33,111 Q75,109 94,112 M126,114 Q157,109 190,113 M221,113 Q248,110 283,112 M60,116 l24,-1 M144,117 l25,-1",PrintTone.Fine,.48f)
}

private fun Engraving.bankOfChina() {
    // Four triangular shafts stop at different heights; the exposed diagonals define the silhouette.
    shape("M117,117 V78 L133,64 V48 L148,32 V23 L164,13 L182,30 V49 L199,62 V117 Z",PrintTone.Slate)
    shape("M117,78 L145,95 L145,117 H117 Z",PrintTone.Recess)
    shape("M117,78 L146,57 L146,95 Z",PrintTone.Stone)
    shape("M146,95 L173,74 L173,117 L146,117 Z",PrintTone.Slate)
    shape("M146,57 L173,74 L146,95 Z",PrintTone.Recess)
    shape("M146,57 L164,39 L182,49 L173,74 Z",PrintTone.Stone)
    shape("M164,13 L182,30 V49 L164,39 Z",PrintTone.Recess)
    shape("M173,74 L199,62 V117 L173,117 Z",PrintTone.Slate)
    for (i in 1..12) {
        val y=46+i*5.3
        val left=when { y<66 -> 136; y<79 -> 122; else -> 118 }
        val right=if (y<62) 182 else 198
        line(left,y,right,y-3,PrintTone.Fine,.31f)
    }
    trace("M117,117 L145,95 L117,78 L146,57 L133,48 M145,117 L173,95 L146,76 M146,95 L173,74 L146,57 L164,39 L148,23 M173,74 L199,97 L174,116 M173,74 L199,62 L182,49 L164,39 L164,13",PrintTone.Ink,1.1f)
    trace("M160,15 V3 M166,15 V6 M118,119 L174,121 L202,117",PrintTone.Brass,.78f)
}

private fun Engraving.kowloonClock() {
    shape("M131,118 L131,108 L136,107 V52 L142,46 L169,46 L181,51 V109 L185,110 V117 L174,121 Z",PrintTone.Gilt)
    shape("M168,48 L181,45 L181,109 L169,114 Z",PrintTone.Recess)
    for (y in 56..105 step 4) {
        line(138,y,166,y+1,PrintTone.Fine,.39f);line(170,y+1,180,y-1,PrintTone.Fine,.35f)
        for (i in 0..2) {
            val x=141+i*8+(if (y%8==0) 2 else 0)
            line(x,y,x,y+2,PrintTone.Fine,.32f)
        }
    }
    shape("M145,109 V84 Q152,74 158,84 V110 Z",PrintTone.Recess)
    trace("M148,106 V86 Q151.5,81 155,86 V107 M152,85 V107 M138,107 V72 M165,110 V73",PrintTone.Ink,.73f)
    shape("M132,68 L132,43 L167,44 L182,40 V64 L168,71 Z")
    shape("M167,44 L182,40 V64 L167,71 Z",PrintTone.Slate)
    dial(150.2,55.5,8.6,8.5);dial(174.4,53.3,4.5,7.1)
    shape("M134,43 L137,39 L140,36 L140,28 L145,23 L164,23 L174,26 L174,36 L180,40 L167,46 Z",PrintTone.Slate)
    for (x in listOf(143,150,157,166)) trace("M$x,37 v-5 q1.7,-6 3.4,0 v5",PrintTone.Ink,.85f)
    trace("M134,42 Q139,44 142,35 M166,43 Q170,43 173,35 M137,70 L168,74 L182,67 M131,111 L170,116 L185,110",PrintTone.Brass,1f)
    shape("M139,27 Q141,17 152,16 L157,14 Q167,17 174,26 L168,29 Z",PrintTone.Gilt)
    trace("M149,24 Q151,18 155,16 M156,15 L156,2 M154,16 L158,16",PrintTone.Ink,.8f)
}

private fun Engraving.brandenburg() {
    // A view just off-axis reveals the back colonnade behind the six Doric columns.
    shape("M80,51 L224,51 L240,44 L240,53 L224,61 L80,61 Z",PrintTone.Slate)
    shape("M92,58 L225,57 L236,53 V103 L226,109 L92,106 Z",PrintTone.Recess,PrintTone.Fine,.6f)
    for (x in 94..225 step 25) {
        shape("M$x,59 h5 l1,47 h-7 Z",PrintTone.Slate)
    }
    shape("M51,80 L79,69 L88,71 V106 H48 V85 Z")
    shape("M228,72 L241,68 L271,79 V106 H231 Z",PrintTone.Slate)
    for (x in listOf(52,62,72,242,252,262)) trace("M$x,103 v-18 h4 v18",PrintTone.Ink,.75f)
    trace("M45,84 L77,72 L89,74 M230,75 L241,71 L274,82",PrintTone.Brass,.75f)
    for (i in 0..5) {
        val x=84+i*27
        at(x) {
            shape("M-5,60 H5 L4,64 L3,65 L4,106 H-4 L-3,65 L-5,64 Z")
            trace("M-1.8,66 L-2.5,104 M.5,66 L.6,104 M2.2,67 L2.8,104",PrintTone.Fine,.48f)
            trace("M-5,62 H5 M-4,106 H5",PrintTone.Brass,.8f)
        }
    }
    shape("M73,47 L222,47 L242,40 L242,46 L224,55 H73 Z")
    shape("M75,44 H224 V49 H75 Z",PrintTone.Gilt)
    shape("M80,38 L221,38 L235,34 V40 L222,45 H80 Z",PrintTone.Slate)
    trace("M82,40 H220 M75,53 H223 L241,46",PrintTone.Brass,.85f)
    for (x in 83..217 step 7) {
        trace("M$x,49 v3 m1.7,-3 v3",PrintTone.Fine,.56f)
    }
    shape("M137,37 V33 H169 L176,35 V37 Z",PrintTone.Stone)
    // Quadriga in profile: the driver stands above the spoked wheel and four horse heads.
    ellipse(144.0,29.6,3.5,3.5,PrintTone.Slate)
    trace("M141,27 L148,32 M141,32 L147,27 M144,26 V33 M140,26 L151,25 L152,28 L145,30",PrintTone.Ink,.7f)
    for (i in 0..3) at(i*4, -(i%2)) {
        shape("M147,27 Q148,24 152,24 L155,21 L156,18 L158,19 L158,21 L155,22 L154,27 L152,27 L151,31 L150,31 L150,27 L148,28 L147,31 L146,31 Z",PrintTone.Slate,PrintTone.Ink,.5f)
    }
    trace("M141,25 l1,-6 l2,-1 l2,7 M143,20 l4,2 l4,-2 M143,19 v-3 M146,23 l2,-12 M145,13 l3,-2 l3,1",PrintTone.Brass,1f)
    trace("M47,108 H228 L273,105 M62,111 H220 M90,114 H207",PrintTone.Fine,.53f)
}

private fun Engraving.televisionTower() {
    shape("M155,114 Q158,93 158,65 H166 Q165,93 170,114 Z")
    trace("M160,69 Q160,94 158,112 M164,68 Q163,96 166,112",PrintTone.Fine,.55f)
    ellipse(162.0,50.5,17.8,17.7,PrintTone.Slate)
    trace("M144.6,48 Q162,54 179.4,48 M144.7,52 Q162,59 179,52 M147,58 Q161,65 177,58",PrintTone.Ink,.78f)
    for (i in -3..3) {
        val x=162+i*4.4
        trace("M162,33 Q$x,37 ${x+i*1.3},47 M${x+i*1.2},56 Q$x,62 162,68",PrintTone.Fine,.43f)
    }
    for (x in 148..175 step 4) trace("M$x,49 l0,4",PrintTone.Brass,.72f)
    shape("M158,33 V28 H159 L160,15 H163 L165,28 H166 V33 Z",PrintTone.Stone)
    for (y in 17..29 step 3) line(160,y,163,y,PrintTone.Brass,1f)
    trace("M161.5,16 V2 M160,10 H163 M159,29 H165",PrintTone.Ink,.7f)
    shape("M135,116 L149,108 L156,110 L162,105 L169,110 L178,109 L191,116 L168,118 Z",PrintTone.Slate)
    trace("M128,119 L187,118 M147,113 L138,116 M170,111 L181,115",PrintTone.Fine,.56f)
}

private fun Engraving.namsanTower() {
    // A concrete shaft, the stacked glass observation drum and its exposed antenna truss.
    shape("M150,109 L156,61 L165,61 L168,110 Z")
    trace("M154,106 L158,62 M165,106 L163,63",PrintTone.Fine,.58f)
    shape("M145,45 Q159,41 175,45 V52 Q160,57 145,52 Z",PrintTone.Slate)
    shape("M143,50 Q159,54 177,50 L175,60 Q160,65 145,60 Z",PrintTone.Recess)
    shape("M146,59 Q160,63 175,59 L168,65 H153 Z",PrintTone.Slate)
    trace("M143,48 Q161,52 177,48 M143,54 Q160,59 177,54 M146,60 Q161,64 174,60",PrintTone.Brass,.82f)
    for (x in 147..173 step 4) line(x,53,x,58,PrintTone.Fine,.54f)
    shape("M153,45 L155,34 H164 L167,45 Z",PrintTone.Stone)
    shape("M157,35 L158,18 L160,6 L162,18 L164,35 Z",PrintTone.Slate)
    for (y in 18..32 step 4) trace("M158,$y l4,3.5 M162,$y l-4,3.5",PrintTone.Brass,.54f)
    trace("M160,10 V2 M156,35 H165 M154,38 H166 M149,43 Q160,39 172,43",PrintTone.Ink,.78f)
    shape("M120,111 L134,103 L145,106 L150,102 L168,105 L178,101 L190,106 L204,111 L184,114 L143,115 Z",PrintTone.Slate,PrintTone.Fine,.61f)
    trace("M94,117 Q119,108 132,111 T163,111 M119,119 Q144,114 152,116 T193,115 L217,116",PrintTone.Fine,.54f)
}

private fun Engraving.throneHall() {
    shape("M64,109 L209,109 L250,98 V106 L212,118 H64 Z")
    shape("M71,103 H207 L243,94 V99 L209,111 H71 Z",PrintTone.Slate)
    shape("M88,69 L202,69 L229,62 V94 L202,104 H88 Z",PrintTone.Gilt)
    shape("M202,69 L229,62 V94 L202,104 Z",PrintTone.Recess)
    for (x in 94..190 step 16) {
        shape("M$x,75 h9 v24 h-9 Z",PrintTone.Slate,PrintTone.Fine,.54f)
        for (dx in listOf(2,4,6)) line(x+dx,78,x+dx,92,PrintTone.Fine,.38f)
        for (y in 80..92 step 4) line(x+1,y,x+8,y,PrintTone.Fine,.36f)
    }
    for (x in 88..200 step 16) trace("M$x,72 v29 m2,-29 v29",PrintTone.Ink,.84f)
    for (i in 0..2) trace("M${209+i*7},69 v27",PrintTone.Fine,.76f)
    // Swept hips on both tiled roofs. The distant roof plane and timber brackets stay visible.
    shape("M62,64 Q88,69 113,48 L185,45 Q207,59 239,50 Q227,69 205,73 Q124,81 62,64 Z",PrintTone.Slate)
    trace("M62,64 Q106,78 203,69 Q226,65 239,50 M72,66 Q102,64 116,49 M195,49 Q211,60 231,54",PrintTone.Brass,.9f)
    for (i in 0..13) {
        val x=113+i*5.5
        trace("M$x,${49-i*.2} Q${x-3},60 ${96+i*8},69",PrintTone.Fine,.48f)
    }
    for (x in 89..196 step 8) trace("M$x,72 l1.2,3 l2.1,-3 M$x,75 h4",PrintTone.Brass,.55f)
    shape("M105,40 H191 L209,35 V51 L192,56 H105 Z",PrintTone.Gilt)
    for (x in 109..189 step 8) trace("M$x,42 v10 m2,-10 v10",PrintTone.Ink,.64f)
    shape("M83,39 Q103,43 123,27 L130,21 L178,20 Q193,34 221,25 Q215,41 194,46 Q129,55 83,39 Z",PrintTone.Slate)
    for (i in 0..10) {
        val x=128+i*4.6
        trace("M$x,24 Q${x-2},32 ${106+i*8},42",PrintTone.Fine,.49f)
    }
    trace("M83,39 Q122,51 192,43 Q208,41 221,25 M125,20 Q149,23 179,18 M128,18 L128,22 M177,17 L179,20",PrintTone.Brass,.9f)
    for (x in 75..201 step 10) trace("M$x,107 V100 m-1,-1 h2",PrintTone.Ink,.65f)
    trace("M70,100 H206 L239,91 M70,104 H206 L239,95",PrintTone.Fine,.6f)
    shape("M133,108 H151 L143,121 H120 Z",PrintTone.Stone)
    for (i in 1..4) line(133-i*2.5,108+i*2.5,151-i*1.6,108+i*2.5,PrintTone.Fine,.5f)
    trace("M59,117 H115 M150,119 H208 L254,106",PrintTone.Fine,.5f)
}
