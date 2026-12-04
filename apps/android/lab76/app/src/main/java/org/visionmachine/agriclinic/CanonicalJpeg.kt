package org.visionmachine.agriclinic

import android.graphics.Bitmap

/**
 * Canonical cross-platform JPEG decoder backed by verbatim r33/decoder/canonical.c + stb_image.h
 * compiled with STBI_ONLY_JPEG, STBI_NO_SIMD, STBI_MAX_DIMENSIONS=16384, and -ffp-contract=off.
 */
object CanonicalJpeg {
    const val DECODER_ID: String = "canonical_stb_jpeg_jni"
    const val NON_JPEG_DECODER_ID: String = "android_bitmap_factory_non_jpeg"

    init {
        System.loadLibrary("vmrgb")
    }

    external fun dims(data: ByteArray): IntArray?
    external fun fill(data: ByteArray, bitmap: Bitmap): Boolean

    fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
}
