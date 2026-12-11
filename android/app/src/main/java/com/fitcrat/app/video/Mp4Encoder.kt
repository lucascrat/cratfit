package com.fitcrat.app.video

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

/**
 * Reserva (mais lenta): grava quadros num MP4 H.264 convertendo as cores na CPU. Usada se o OpenGL falhar.
 * Cada quadro é convertido para YUV 4:2:0 e entra com o tempo exato (não depende da velocidade do desenho).
 */
class Mp4Encoder(output: File, private val width: Int, private val height: Int, private val fps: Int, bitrate: Int = 6_000_000) : FrameSink {

    private val codec: MediaCodec = MediaCodec.createEncoderByType(MIME)
    private val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    private var muxing = false
    private var frameIndex = 0L
    private val argb = IntArray(width * height)
    private val yRow = ByteArray(width)
    private val uRow = ByteArray(width / 2)
    private val vRow = ByteArray(width / 2)

    init {
        require(width % 2 == 0 && height % 2 == 0) { "dimensões precisam ser pares" }
        val format = MediaFormat.createVideoFormat(MIME, width, height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        codec.start()
    }

    override fun addFrame(frame: Bitmap) {
        frame.getPixels(argb, 0, width, 0, 0, width, height)
        val index = dequeueInput()
        val image = codec.getInputImage(index) ?: error("codificador sem imagem de entrada")
        val y = image.planes[0]; val u = image.planes[1]; val v = image.planes[2]
        val yBuf = y.buffer; val uBuf = u.buffer; val vBuf = v.buffer

        // Y: linha a linha (rápido)
        for (row in 0 until height) {
            val base = row * width
            for (col in 0 until width) {
                val c = argb[base + col]
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                yRow[col] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte()
            }
            if (y.pixelStride == 1) {
                yBuf.position(row * y.rowStride); yBuf.put(yRow, 0, width)
            } else {
                for (col in 0 until width) yBuf.put(row * y.rowStride + col * y.pixelStride, yRow[col])
            }
        }
        // U e V: 1 amostra por bloco 2x2. Planar (I420): linha inteira de uma vez; intercalado (NV12/NV21): ponto a ponto.
        val half = width / 2
        for (row in 0 until height / 2) {
            for (col in 0 until half) {
                val c = argb[(row * 2) * width + col * 2]
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                uRow[col] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).toByte()
                vRow[col] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).toByte()
            }
            if (u.pixelStride == 1 && v.pixelStride == 1) {
                uBuf.position(row * u.rowStride); uBuf.put(uRow, 0, half)
                vBuf.position(row * v.rowStride); vBuf.put(vRow, 0, half)
            } else {
                for (col in 0 until half) {
                    uBuf.put(row * u.rowStride + col * u.pixelStride, uRow[col])
                    vBuf.put(row * v.rowStride + col * v.pixelStride, vRow[col])
                }
            }
        }
        val pts = frameIndex * 1_000_000L / fps
        codec.queueInputBuffer(index, 0, width * height * 3 / 2, pts, 0)
        frameIndex++
        drain(false)
    }

    override fun finish() {
        try {
            val index = dequeueInput()
            codec.queueInputBuffer(index, 0, 0, frameIndex * 1_000_000L / fps, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(true)
        } finally {
            release()
        }
    }

    override fun release() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { if (muxing) muxer.stop() }
        runCatching { muxer.release() }
        muxing = false
    }

    private fun dequeueInput(): Int {
        while (true) {
            val index = codec.dequeueInputBuffer(10_000)
            if (index >= 0) return index
            drain(false)
        }
    }

    private fun drain(endOfStream: Boolean) {
        var waits = 0
        while (true) {
            val out = codec.dequeueOutputBuffer(info, if (endOfStream) 10_000 else 0)
            when {
                // no fim, espera no máximo ~5 s pelo último quadro para nunca travar
                out == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream || ++waits > 500) return
                out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxing = true
                }
                out >= 0 -> {
                    val buf = codec.getOutputBuffer(out)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && muxing && buf != null) {
                        buf.position(info.offset); buf.limit(info.offset + info.size)
                        muxer.writeSampleData(track, buf, info)
                    }
                    codec.releaseOutputBuffer(out, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    companion object { private const val MIME = MediaFormat.MIMETYPE_VIDEO_AVC }
}
