package com.k.multicast.tools

import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.projection.MediaProjection
import android.util.Log
import java.lang.ref.WeakReference
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

object ScreenBroadcastUtils {
    private const val TAG = "ScreenBroadcast"
    private var weakContext:WeakReference<Context>? = null
    private var weakMediaProject: WeakReference<MediaProjection>? = null
    private var mediaCodec: MediaCodec? = null
    private var virtualDisplay: VirtualDisplay? = null
    private val runThread = Executors.newSingleThreadExecutor()
    private val isShouldRunning = AtomicBoolean(true)
    private var startNanoTime: Long = 0L


    const val REQ_MEDIA_PROJECTION_SERVICE = 0x2123

    fun with(context: Context): ScreenBroadcastUtils {
        weakContext?.clear()
        weakContext = WeakReference(context)
        return this
    }

    fun with(mediaProjection: MediaProjection): ScreenBroadcastUtils {
        weakMediaProject?.clear()
        weakMediaProject = WeakReference(mediaProjection)
        return this
    }

    fun start(width: Int, height: Int) {
        weakMediaProject?.get()?.let { mediaProject ->
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height);
            //COLOR_FormatSurface这里表明数据将是一个graphicbuffer元数据
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            format.setInteger(MediaFormat.KEY_BIT_RATE,  512 * 8 * 1024)
            format.setInteger(MediaFormat.KEY_FRAME_RATE, 15)
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
//            format.setInteger(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 1000000 / 15)
            format.setInteger(
                MediaFormat.KEY_BITRATE_MODE,
                MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
            )
            mediaCodec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            mediaCodec!!.setCallback(object : MediaCodec.Callback() {
                override fun onInputBufferAvailable(
                    codec: MediaCodec,
                    index: Int,
                ) {
                    i("onInputBufferAvailable")
                }

                override fun onOutputBufferAvailable(
                    codec: MediaCodec,
                    index: Int,
                    info: MediaCodec.BufferInfo,
                ) {
                    i("onOutputBufferAvailable $index")
                    if (index > -1) {
                        val byteBuffer = codec.getOutputBuffer(index)
                        if (byteBuffer != null) {
                            byteBuffer.position(info.offset)
                            byteBuffer.limit(info.offset + info.size)
                            val dataArray = ByteArray(byteBuffer.remaining())
                            byteBuffer.get(dataArray, 0, byteBuffer.remaining())
                            MulticastUtils.sendMultiPacket(dataArray, "224.0.3.231")
//                            i("${byteBuffer.remaining()}")
                            byteBuffer.mark()
                            byteBuffer.reset()
                        }
                    }
                    codec.releaseOutputBuffer(index, false)
                }

                override fun onError(
                    codec: MediaCodec,
                    e: MediaCodec.CodecException,
                ) {
                    e("onError")
                }

                override fun onOutputFormatChanged(
                    codec: MediaCodec,
                    format: MediaFormat,
                ) {
                    i("onOutputFormatChanged")
                }

            })
            mediaCodec!!.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
//            isShouldRunning.set(true)
            val surface = mediaCodec!!.createInputSurface()
            virtualDisplay = mediaProject.createVirtualDisplay("multi", width, height, 1, DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC, surface, null, null)
            mediaCodec!!.start()
        }
    }


    fun stop() {
        isShouldRunning.set(false)
        mediaCodec?.stop()
    }


    private fun i(str: String) {
        Log.i(TAG, str)
    }
    private fun e(str: String) {
        Log.e(TAG, str)
    }
}