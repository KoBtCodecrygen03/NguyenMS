// the welcome girl's layers and her idle loop, like an animated wallpaper: breathing, flowing hair, small easy sways

package com.nguyenms.music.ui.screens.setup.welcome

import com.nguyenms.music.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// one layer of the art, placed by its top-left corner in the 896 x 1200 canvas
internal class GirlLayer(val res: Int, val x: Float, val y: Float, val w: Float, val h: Float) {
    val right get() = x + w
    val bottom get() = y + h
}

internal object GirlArt {
    const val FrameLeft = 0f
    const val FrameTop = 0f
    const val FrameWidth = 896f
    const val FrameHeight = 1200f

    // keeps her well framed on both phones and tablets
    const val FingertipsAcross = 0.86f

    val Portrait = GirlLayer(R.drawable.onboarding_girl_v2, 0f, 0f, 896f, 1200f)

    // pivot at her neck/shoulders for subtle head & hair sway
    const val NeckX = 435f
    const val NeckY = 470f
}

// everything that moves this frame, filled in place so drawing never allocates
internal class GirlPose {
    var breath = 0f
    var pulse = 0f
    var headDeg = 0f
    val mesh = FloatArray((Cols + 1) * (Rows + 1) * 2)

    companion object {
        const val Cols = 28
        const val Rows = 38
    }
}

private const val TwoPi = (2 * PI).toFloat()
private const val LoopSeconds = 8f

private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

private class PortraitWeights(
    val index: Int,
    val head: Float,
    val hairFlow: Float,
    val hairSide: Float,
    val breathLift: Float,
)

internal class GirlMotion(@Suppress("UNUSED_PARAMETER") seed: Long = System.nanoTime()) {
    val pose = GirlPose()

    private val rest = restGrid(GirlArt.Portrait, GirlPose.Cols, GirlPose.Rows)
    private val weights = computeWeights()

    init {
        rest.copyInto(pose.mesh)
    }

    fun update(t: Float) {
        val p = pose
        val loop = t / LoopSeconds
        val turn = TwoPi * loop
        p.breath = sin(turn * 2f)
        p.pulse = 0.5f + 0.5f * sin(turn * 2f - 0.5f)
        p.headDeg = 0.9f * sin(turn) + 0.25f * sin(turn * 2f + 0.8f)
        fillMesh(p, turn)
    }

    private fun fillMesh(p: GirlPose, turn: Float) {
        val out = p.mesh
        for (w in weights) {
            val i = w.index
            var x = rest[2 * i]
            var y = rest[2 * i + 1]

            // gentle head tilt around the neck
            if (w.head > 0f) {
                val a = Math.toRadians((p.headDeg * w.head).toDouble())
                val c = cos(a).toFloat()
                val s = sin(a).toFloat()
                val dx = x - GirlArt.NeckX
                val dy = y - GirlArt.NeckY
                x = GirlArt.NeckX + dx * c - dy * s
                y = GirlArt.NeckY + dx * s + dy * c
            }

            // flowing hair wave on the lower/outer strands
            if (w.hairFlow > 0f) {
                val phase = turn * 2f - 2.2f * w.hairFlow + 0.6f * w.hairSide
                val dx = 6.5f * w.hairFlow * sin(phase) + 2.0f * w.hairFlow * sin(2f * phase + 0.7f)
                x += dx
                y -= 0.28f * abs(dx) * w.hairFlow
            }

            // subtle shoulder/chest breathing lift
            if (w.breathLift > 0f) {
                y -= 3.2f * w.breathLift * p.breath
            }

            out[2 * i] = x
            out[2 * i + 1] = y
        }
    }

    private fun computeWeights(): Array<PortraitWeights> {
        val list = ArrayList<PortraitWeights>()
        for (i in 0 until rest.size / 2) {
            val x = rest[2 * i]
            val y = rest[2 * i + 1]
            val head = ellipseWeight(x, y, 445f, 295f, 185f, 200f, 1.3f)

            // hair strands flow outside the central face ellipse between y=260..760
            val distFromFace = hypot((x - 445f) / 150f, (y - 310f) / 160f)
            val inHairBand = smoothstep(220f, 340f, y) * (1f - smoothstep(680f, 820f, y))
            val hairFlow = inHairBand * smoothstep(0.95f, 1.45f, distFromFace) * ((y - 220f) / 560f).coerceIn(0f, 1f).pow(1.2f)
            val hairSide = ((x - 445f) / 300f).coerceIn(-1f, 1f)

            val breathLift = smoothstep(460f, 650f, y) * (1f - smoothstep(1050f, 1200f, y))

            if (head > 0f || hairFlow > 0f || breathLift > 0f) {
                list += PortraitWeights(i, head, hairFlow, hairSide, breathLift)
            }
        }
        return list.toTypedArray()
    }

    private companion object {
        fun restGrid(layer: GirlLayer, cols: Int, rows: Int) = FloatArray((cols + 1) * (rows + 1) * 2).also { out ->
            var i = 0
            for (r in 0..rows) for (c in 0..cols) {
                out[i++] = layer.x + layer.w * c / cols
                out[i++] = layer.y + layer.h * r / rows
            }
        }

        fun ellipseWeight(x: Float, y: Float, cx: Float, cy: Float, rx: Float, ry: Float, fadeTo: Float): Float {
            val nx = (x - cx) / rx
            val ny = (y - cy) / ry
            return 1f - smoothstep(1f, fadeTo, sqrt(nx * nx + ny * ny))
        }
    }
}
