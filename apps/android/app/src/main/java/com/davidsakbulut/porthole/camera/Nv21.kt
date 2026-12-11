package com.davidsakbulut.porthole.camera

import java.nio.ByteBuffer

/**
 * One camera picture in NV21 (a Y plane, then interleaved V and U at half
 * resolution), the layout [android.graphics.YuvImage] turns into JPEG.
 */
class Nv21(val width: Int, val height: Int, val data: ByteArray) {

    init {
        require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0) { "even size needed: ${width}x$height" }
        require(data.size == sizeFor(width, height)) { "NV21 ${width}x$height needs ${sizeFor(width, height)} bytes, got ${data.size}" }
    }

    /**
     * True when the chroma is all near zero: a saturated green picture that no
     * real scene gives. Some phones hand out such empty buffers when the camera
     * is muted or the app lost camera access in the background.
     */
    fun looksBlank(): Boolean {
        val chroma = width * height
        val step = maxOf(2, (data.size - chroma) / SAMPLES) and 1.inv()
        var i = chroma
        var sum = 0L
        var n = 0
        while (i + 1 < data.size) {
            sum += (data[i].toInt() and 0xFF) + (data[i + 1].toInt() and 0xFF)
            n += 2
            i += step
        }
        return n > 0 && sum / n < BLANK_CHROMA
    }

    /** This picture turned clockwise by [degrees] (0, 90, 180 or 270). */
    fun rotated(degrees: Int): Nv21 = when (((degrees % 360) + 360) % 360) {
        0 -> this
        90 -> turn(quarter = 1)
        180 -> turn(quarter = 2)
        270 -> turn(quarter = 3)
        else -> throw IllegalArgumentException("rotation must be a multiple of 90, got $degrees")
    }

    private fun turn(quarter: Int): Nv21 {
        val w = width
        val h = height
        val (ow, oh) = if (quarter == 2) w to h else h to w
        val out = ByteArray(data.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                out[target(x, y, w, h, quarter) { tx, ty -> ty * ow + tx }] = data[row + x]
            }
        }
        val cw = w / 2
        val ch = h / 2
        val ocw = ow / 2
        val src = w * h
        val dst = ow * oh
        for (y in 0 until ch) {
            for (x in 0 until cw) {
                val from = src + (y * cw + x) * 2
                val to = dst + target(x, y, cw, ch, quarter) { tx, ty -> ty * ocw + tx } * 2
                out[to] = data[from]
                out[to + 1] = data[from + 1]
            }
        }
        return Nv21(ow, oh, out)
    }

    companion object {
        private const val SAMPLES = 4096
        private const val BLANK_CHROMA = 24

        fun sizeFor(width: Int, height: Int) = width * height * 3 / 2

        /** Where pixel ([x], [y]) of a [w]×[h] plane lands after [quarter] clockwise turns. */
        private inline fun target(x: Int, y: Int, w: Int, h: Int, quarter: Int, index: (Int, Int) -> Int): Int =
            when (quarter) {
                1 -> index(h - 1 - y, x)
                2 -> index(w - 1 - x, h - 1 - y)
                else -> index(y, w - 1 - x)
            }

        /**
         * Packs the three planes of a YUV_420_888 image, whatever their row and
         * pixel strides, into NV21. Odd sizes lose their last row or column.
         */
        fun fromPlanes(
            width: Int,
            height: Int,
            y: ByteBuffer, yRowStride: Int,
            u: ByteBuffer, v: ByteBuffer, uvRowStride: Int, uvPixelStride: Int,
        ): Nv21 {
            val w = width and 1.inv()
            val h = height and 1.inv()
            val out = ByteArray(sizeFor(w, h))
            if (yRowStride == w && y.capacity() >= w * h) {
                y.duplicate().apply { position(0) }.get(out, 0, w * h)
            } else {
                for (row in 0 until h) {
                    val dup = y.duplicate().apply { position(row * yRowStride) }
                    dup.get(out, row * w, w)
                }
            }
            var o = w * h
            for (row in 0 until h / 2) {
                val base = row * uvRowStride
                for (col in 0 until w / 2) {
                    val at = base + col * uvPixelStride
                    out[o++] = v.get(at)
                    out[o++] = u.get(at)
                }
            }
            return Nv21(w, h, out)
        }
    }
}
