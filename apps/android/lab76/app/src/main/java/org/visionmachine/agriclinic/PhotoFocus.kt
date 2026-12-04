package org.visionmachine.agriclinic

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/** Native equivalent of the web thumbnail, grayscale and Laplacian variance. */
internal object PhotoFocus {
    const val threshold = 13.025873230132326
    const val warning = "사진의 초점이 약할 수 있어요. 잎이나 열매에 초점을 맞춰 다시 촬영해 주세요."
    const val explanation = "사진 선명도 안내입니다. 정상·이상 분석 결과는 별도로 표시합니다."
    fun isLow(score: Double) = score < threshold

    private data class Kernel(val start: Int, val weights: IntArray)
    private const val precision = 1 shl 22

    private fun kernels(input: Int, extent: Double, output: Int): Array<Kernel> {
        val scale = extent.toFloat().toDouble() / output
        val spread = maxOf(scale, 1.0)
        fun sinc(x: Double) = if (x == 0.0) 1.0 else sin(PI * x) / (PI * x)
        return Array(output) { i ->
            val center = (i + 0.5) * scale
            val first = maxOf(0, (center - 3 * spread + .5).toInt())
            val end = minOf(input, (center + 3 * spread + .5).toInt())
            val raw = DoubleArray(end - first) { j ->
                val x = (first + j + .5 - center) / spread
                if (x < -3 || x >= 3) 0.0 else sinc(x) * sinc(x / 3)
            }
            val total = raw.sum()
            Kernel(first, IntArray(raw.size) { j ->
                val value = raw[j] / total * precision
                (value + if (value < 0) -.5 else .5).toInt()
            })
        }
    }

    private fun filtered(input: IntArray, offset: Int, stride: Int, k: Kernel): Int {
        var r = precision / 2L
        var g = r
        var b = r
        var pos = offset + k.start * stride
        for (weight in k.weights) {
            val rgb = input[pos]
            r += ((rgb ushr 16) and 255) * weight.toLong()
            g += ((rgb ushr 8) and 255) * weight.toLong()
            b += (rgb and 255) * weight.toLong()
            pos += stride
        }
        fun clipped(value: Long) = (value shr 22).toInt().coerceIn(0, 255)
        return (clipped(r) shl 16) or (clipped(g) shl 8) or clipped(b)
    }

    /** Pillow thumbnail(..., LANCZOS) uses reducing_gap=2 and rounds dimensions by aspect error. */
    fun measure(width: Int, height: Int, readRow: (Int, IntArray) -> Unit): Double {
        val aspect = width.toDouble() / height
        fun choose(ideal: Double, error: (Int) -> Double): Int {
            val lower = floor(ideal).toInt().coerceAtLeast(1)
            val upper = ceil(ideal).toInt().coerceAtLeast(1)
            return if (error(lower) <= error(upper)) lower else upper
        }
        val w: Int
        val h: Int
        if (maxOf(width, height) <= 256) {
            w = width
            h = height
        } else if (width <= height) {
            h = 256
            w = choose(h * aspect) { abs(aspect - it.toDouble() / h) }
        } else {
            w = 256
            h = choose(w / aspect) { abs(aspect - w.toDouble() / it) }
        }
        if (minOf(w, h) < 3) return 0.0
        val fx = maxOf(1, width / (w * 2))
        val fy = maxOf(1, height / (h * 2))
        val rw = (width + fx - 1) / fx
        val rh = (height + fy - 1) / fy
        val reduced = IntArray(rw * rh)
        val row = IntArray(width)
        if (fx == 1 && fy == 1) {
            for (y in 0 until height) {
                readRow(y, row)
                row.copyInto(reduced, y * width)
            }
        } else {
            val sums = IntArray(rw * 3)
            for (oy in 0 until rh) {
                sums.fill(0)
                val rows = minOf(fy, height - oy * fy)
                for (dy in 0 until rows) {
                    readRow(oy * fy + dy, row)
                    for (x in row.indices) {
                        val slot = (x / fx) * 3
                        val pixel = row[x]
                        sums[slot] += (pixel ushr 16) and 255
                        sums[slot + 1] += (pixel ushr 8) and 255
                        sums[slot + 2] += pixel and 255
                    }
                }
                for (x in 0 until rw) {
                    val count = rows * minOf(fx, width - x * fx)
                    val multiplier = (16777216f / count).toLong()
                    fun channel(c: Int) = (((sums[3*x+c] + count/2) * multiplier) shr 24).toInt()
                    reduced[oy*rw+x] = (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
                }
            }
        }
        val horizontal = kernels(rw, width.toDouble()/fx, w)
        val intermediate = IntArray(w * rh)
        for (y in 0 until rh) {
            for (x in 0 until w) intermediate[y*w+x] = filtered(reduced, y*rw, 1, horizontal[x])
        }
        val vertical = kernels(rh, height.toDouble()/fy, h)
        val gray = IntArray(w*h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val rgb = filtered(intermediate, x, w, vertical[y])
                gray[y*w+x] = (19595*((rgb ushr 16) and 255) + 38470*((rgb ushr 8) and 255) +
                    7471*(rgb and 255) + 32768) ushr 16
            }
        }
        var sum = 0L
        var squares = 0L
        for (y in 1 until h-1) {
            for (x in 1 until w-1) {
                val i = y*w+x
                val value = gray[i-w] + gray[i+w] + gray[i-1] + gray[i+1] - 4*gray[i]
                sum += value
                squares += value * value
            }
        }
        val count = (w-2)*(h-2)
        val mean = sum.toDouble()/count
        return squares.toDouble()/count - mean*mean
    }
}
