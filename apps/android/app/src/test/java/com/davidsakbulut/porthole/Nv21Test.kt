package com.davidsakbulut.porthole

import com.davidsakbulut.porthole.camera.Nv21
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class Nv21Test {

    /** A 4×2 picture whose luma counts 0..7 and whose single chroma pair is (V=10, U=20). */
    private fun sample() = Nv21(4, 2, byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 10, 20, 11, 21))

    @Test
    fun packs_padded_rows_and_interleaved_chroma() {
        // Rows padded to 6 bytes; U and V share one buffer with pixel stride 2, as many phones do.
        val y = ByteBuffer.wrap(byteArrayOf(0, 1, 2, 3, 9, 9, 4, 5, 6, 7, 9, 9))
        val u = ByteBuffer.wrap(byteArrayOf(20, 10, 21, 11))
        val v = ByteBuffer.wrap(byteArrayOf(10, 20, 11, 21))
        val nv21 = Nv21.fromPlanes(4, 2, y, 6, u, v, uvRowStride = 4, uvPixelStride = 2)
        assertArrayEquals(sample().data, nv21.data)
    }

    @Test
    fun planar_chroma_with_pixel_stride_one() {
        val y = ByteBuffer.wrap(byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7))
        val nv21 = Nv21.fromPlanes(
            4, 2, y, 4,
            ByteBuffer.wrap(byteArrayOf(20, 21)), ByteBuffer.wrap(byteArrayOf(10, 11)),
            uvRowStride = 2, uvPixelStride = 1,
        )
        assertArrayEquals(sample().data, nv21.data)
    }

    @Test
    fun quarter_turn_clockwise_moves_the_top_left_corner_to_the_top_right() {
        val turned = sample().rotated(90)
        assertEquals(2, turned.width)
        assertEquals(4, turned.height)
        // Columns read bottom-up become rows.
        assertArrayEquals(byteArrayOf(4, 0, 5, 1, 6, 2, 7, 3), turned.data.copyOf(8))
        // Chroma pairs stay together: (10,20) then (11,21) down the new column.
        assertArrayEquals(byteArrayOf(10, 20, 11, 21), turned.data.copyOfRange(8, 12))
    }

    @Test
    fun half_turn_and_back_is_the_same_picture() {
        val original = sample()
        assertArrayEquals(original.data, original.rotated(180).rotated(180).data)
        assertArrayEquals(original.data, original.rotated(90).rotated(270).data)
        assertArrayEquals(byteArrayOf(7, 6, 5, 4, 3, 2, 1, 0), original.rotated(180).data.copyOf(8))
    }

    @Test
    fun empty_buffers_look_blank_but_a_real_picture_does_not() {
        assertTrue(Nv21(4, 2, ByteArray(12)).looksBlank())
        val grey = ByteArray(12) { if (it < 8) 60 else 128.toByte() }
        assertFalse(Nv21(4, 2, grey).looksBlank())
    }
}
