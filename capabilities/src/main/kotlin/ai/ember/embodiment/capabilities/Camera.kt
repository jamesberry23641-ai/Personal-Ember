package ai.ember.embodiment.capabilities

import ai.ember.embodiment.bridge.ActionSpec
import ai.ember.embodiment.bridge.ParamSpec
import ai.ember.embodiment.bridge.int
import ai.ember.embodiment.bridge.str
import ai.ember.embodiment.bridge.bool
import ai.ember.embodiment.core.contracts.EmberState
import ai.ember.embodiment.core.contracts.Result
import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** camera.capture / camera.info via CameraX. Foreground only; camera is bound just for the shot, then released. */
class CameraCapability(deps: CapabilityDeps) : BaseCapability(deps) {
    override val name = "camera"
    override val requiredPermissions = listOf(Manifest.permission.CAMERA)
    override val actions = listOf(
        ActionSpec("camera.capture", "Take one photo with the device camera (app must be in the foreground). Saved in app-private storage; returns its path (and optionally a small inline JPEG).",
            listOf(
                ParamSpec("facing", "string", "Which camera.", false, listOf("back", "front")),
                ParamSpec("inline", "boolean", "Also return the photo as a downscaled base64 JPEG (max 1024 px)."),
                ParamSpec("quality", "integer", "JPEG quality 1-100 for the inline copy (default 80)."),
            ), state = EmberState.Seeing, timeoutMs = 20_000),
        ActionSpec("camera.info", "Which cameras exist (back/front) and whether the flash unit is present.", state = EmberState.Seeing),
    )
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var provider: ProcessCameraProvider? = null

    override fun stopAll() { main.post { runCatching { provider?.unbindAll() } } }

    private suspend fun provider(): ProcessCameraProvider {
        provider?.let { return it }
        return suspendCancellableCoroutine { c ->
            val fut = ProcessCameraProvider.getInstance(ctx)
            fut.addListener({ try { c.resume(fut.get().also { provider = it }) } catch (e: Exception) { c.resumeWithException(e) } }, ContextCompat.getMainExecutor(ctx))
        }
    }

    override suspend fun run(action: String, params: JsonObject): Result {
        val p = provider()
        val hasBack = p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
        val hasFront = p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
        if (action == "camera.info") return ok("back" to hasBack, "front" to hasFront, "flash" to ctx.packageManager.hasSystemFeature("android.hardware.camera.flash"))

        val front = params.str("facing") == "front"
        if (if (front) !hasFront else !hasBack) return err("unavailable:camera_" + (if (front) "front" else "back"))
        val owner = deps.lifecycleOwner() ?: return err("app_not_in_foreground")
        val dir = File(deps.storageRoot, "captures").apply { mkdirs() }
        val file = File(dir, "IMG_" + System.currentTimeMillis() + ".jpg")
        val indicator = deps.sensors.acquire("camera")
        try {
            val capture = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
            withContext(Dispatchers.Main) {
                p.unbindAll()
                p.bindToLifecycle(owner, if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA, capture)
            }
            suspendCancellableCoroutine<Unit> { c ->
                c.invokeOnCancellation { stopAll() }
                capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(ctx),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(o: ImageCapture.OutputFileResults) { c.resume(Unit) }
                        override fun onError(e: ImageCaptureException) { c.resumeWithException(e) }
                    })
            }
        } finally {
            withContext(Dispatchers.Main) { runCatching { p.unbindAll() } }
            indicator.close()
        }
        val data = mutableListOf<Pair<String, Any?>>("path" to relPath(file), "bytes" to file.length(), "facing" to (if (front) "front" else "back"))
        if (params.bool("inline") == true) {
            withContext(Dispatchers.Default) { inlineJpeg(file, (params.int("quality") ?: 80).coerceIn(1, 100)) }?.let { data += "jpegBase64" to it }
        }
        return ok(*data.toTypedArray())
    }

    private fun inlineJpeg(f: File, quality: Int): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = 1024f / maxOf(bmp.width, bmp.height)
        val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        val bos = ByteArrayOutputStream()
        out.compress(Bitmap.CompressFormat.JPEG, quality, bos)
        return Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
    }
}
