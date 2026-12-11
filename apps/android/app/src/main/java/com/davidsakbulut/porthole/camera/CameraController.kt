package com.davidsakbulut.porthole.camera

import android.graphics.ImageFormat
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import android.content.Context
import java.io.ByteArrayOutputStream
import android.graphics.YuvImage
import android.graphics.Rect

class CameraController(private val context: Context) {

    private val _frames = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 2,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val frames: SharedFlow<ByteArray> = _frames

    private var provider: ProcessCameraProvider? = null

    fun start(lifecycleOwner: LifecycleOwner, scope: CoroutineScope) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            provider = future.get()
            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(ContextCompat.getMainExecutor(context)) { proxy ->
                val jpeg = proxy.toJpeg()
                proxy.close()
                if (jpeg != null) scope.launch { _frames.emit(jpeg) }
            }
            provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, analysis)
        }, ContextCompat.getMainExecutor(context))
    }

    fun stop() {
        provider?.unbindAll()
        provider = null
    }

    private fun ImageProxy.toJpeg(): ByteArray? {
        val plane = planes[0]
        val yuvBytes = plane.buffer.let { buf ->
            ByteArray(buf.remaining()).also { buf.get(it) }
        }
        return runCatching {
            if (format == ImageFormat.JPEG) return yuvBytes
            val nv21 = yuv420ToNv21(this)
            val yuv = YuvImage(nv21, ImageFormat.NV21, width, height, null)
            ByteArrayOutputStream().also { out ->
                yuv.compressToJpeg(Rect(0, 0, width, height), 70, out)
            }.toByteArray()
        }.getOrNull()
    }

    private fun yuv420ToNv21(proxy: ImageProxy): ByteArray {
        val yPlane = proxy.planes[0]
        val uPlane = proxy.planes[1]
        val vPlane = proxy.planes[2]
        val w = proxy.width
        val h = proxy.height
        val nv21 = ByteArray(w * h * 3 / 2)
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val ySize = yBuf.remaining()
        yBuf.get(nv21, 0, ySize)
        val vb = ByteArray(vBuf.remaining()).also { vBuf.get(it) }
        val ub = ByteArray(uBuf.remaining()).also { uBuf.get(it) }
        val uvStride = uPlane.pixelStride
        var pos = ySize
        var i = 0
        while (pos < nv21.size - 1 && i < vb.size) {
            nv21[pos++] = vb[i]
            nv21[pos++] = ub[i]
            i += uvStride
        }
        return nv21
    }
}
