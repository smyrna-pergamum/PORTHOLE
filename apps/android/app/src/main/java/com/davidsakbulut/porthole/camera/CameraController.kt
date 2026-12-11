package com.davidsakbulut.porthole.camera

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Which lens streams to the PC; [wire] is what the agent sees. */
enum class Facing(val wire: String, val label: String) {
    FRONT("front", "Ön kamera"),
    BACK("back", "Arka kamera");

    val selector: CameraSelector
        get() = if (this == FRONT) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA

    companion object {
        fun fromWire(value: String?): Facing? = entries.firstOrNull { it.wire == value }
    }
}

/**
 * Streams the phone camera to the PC as JPEG frames and, while a screen is
 * open, shows the same picture on the phone. The camera has its own
 * lifecycle, so the PC can start it from any screen of the app.
 */
class CameraController(private val context: Context) {

    private val _frames = MutableSharedFlow<ByteArray>(
        extraBufferCapacity = 2,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val frames: SharedFlow<ByteArray> = _frames

    private val owner = object : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private val preview = Preview.Builder().build()
    private var analysisExecutor: ExecutorService? = null
    private var provider: ProcessCameraProvider? = null
    private var lastFrameAt = 0L

    /** Front and back cameras present on this phone. */
    fun available(onResult: (Set<Facing>) -> Unit) {
        withProvider({ onResult(emptySet()) }) { p ->
            onResult(Facing.entries.filter { runCatching { p.hasCamera(it.selector) }.getOrDefault(false) }.toSet())
        }
    }

    /**
     * Opens [facing]; [onError] gets a readable reason when the camera cannot
     * start (missing lens, held by another app…). Main thread only.
     */
    fun start(facing: Facing, onStarted: () -> Unit, onError: (String) -> Unit) {
        withProvider({ onError("Kamera servisi başlatılamadı: $it") }) { p ->
            if (!runCatching { p.hasCamera(facing.selector) }.getOrDefault(false)) {
                onError("${facing.label} bu telefonda yok")
                return@withProvider
            }
            val executor = analysisExecutor ?: Executors.newSingleThreadExecutor().also { analysisExecutor = it }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                android.util.Size(STREAM_WIDTH, STREAM_HEIGHT),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                            ),
                        )
                        .build(),
                )
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor) { proxy -> proxy.use { encode(it) } }
            try {
                p.unbindAll()
                owner.registry.currentState = Lifecycle.State.RESUMED
                p.bindToLifecycle(owner, facing.selector, preview, analysis)
                onStarted()
            } catch (e: Exception) {
                owner.registry.currentState = Lifecycle.State.CREATED
                onError("Kamera açılamadı: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    fun stop() {
        provider?.unbindAll()
        if (owner.registry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            owner.registry.currentState = Lifecycle.State.CREATED
        }
    }

    /** Shows the live picture in a PreviewView; null detaches it. */
    fun attachPreview(surface: Preview.SurfaceProvider?) {
        preview.setSurfaceProvider(surface)
    }

    fun release() {
        stop()
        analysisExecutor?.shutdown()
        analysisExecutor = null
    }

    private fun withProvider(onFail: (String) -> Unit, block: (ProcessCameraProvider) -> Unit) {
        provider?.let { return block(it) }
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching { future.get() }
                .onSuccess { provider = it; block(it) }
                .onFailure { onFail(it.message ?: it.javaClass.simpleName) }
        }, ContextCompat.getMainExecutor(context))
    }

    /** Upright, downscaled JPEG at most [MAX_FPS] times a second. */
    private fun encode(proxy: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFrameAt < 1000L / MAX_FPS) return
        lastFrameAt = now
        val jpeg = runCatching {
            val source = proxy.toBitmap()
            val rotation = proxy.imageInfo.rotationDegrees
            val scale = minOf(1f, STREAM_WIDTH.toFloat() / maxOf(source.width, source.height))
            val upright = if (rotation != 0 || scale < 1f) {
                val m = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
                    .also { if (it !== source) source.recycle() }
            } else {
                source
            }
            ByteArrayOutputStream().use { out ->
                upright.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                upright.recycle()
                out.toByteArray()
            }
        }.getOrNull() ?: return
        _frames.tryEmit(jpeg)
    }

    private companion object {
        const val STREAM_WIDTH = 960
        const val STREAM_HEIGHT = 720
        const val MAX_FPS = 15
        const val JPEG_QUALITY = 70
    }
}
