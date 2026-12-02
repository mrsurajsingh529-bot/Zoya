package com.example.system

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.provider.MediaStore
import android.util.Size
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

data class IntruderPhotoResult(
    val appFilePath: String,
    val galleryUri: String
)

object IntruderCameraHelper {

    fun hasCameraPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    suspend fun captureSilentFrontPhoto(context: Context): IntruderPhotoResult? {
        if (!hasCameraPermission(context)) return null
        val jpegBytes = withTimeoutOrNull(7_000L) {
            captureSingleFrontJpegBytes(context.applicationContext)
        } ?: return null
        return withContext(Dispatchers.IO) {
            saveToAppAndGallery(context.applicationContext, jpegBytes)
        }
    }

    @Suppress("MissingPermission")
    private suspend fun captureSingleFrontJpegBytes(context: Context): ByteArray? =
        suspendCancellableCoroutine { cont ->
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            if (manager == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }

            val cameraId = selectFrontCameraId(manager)
            if (cameraId == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }

            val characteristics = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()
            val sensorOrientation = characteristics?.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 270
            val lensFacing = characteristics?.get(CameraCharacteristics.LENS_FACING)
                ?: CameraCharacteristics.LENS_FACING_FRONT
            val chosenSize = pickJpegSize(characteristics)

            val thread = HandlerThread("ZoyaIntruderCam_${System.currentTimeMillis()}").apply { start() }
            val handler = Handler(thread.looper)
            val finished = AtomicBoolean(false)

            var cameraDevice: CameraDevice? = null
            var captureSession: CameraCaptureSession? = null
            var imageReader: ImageReader? = null

            fun cleanupAndFinish(result: ByteArray?) {
                if (!finished.compareAndSet(false, true)) return
                runCatching { captureSession?.close() }
                runCatching { cameraDevice?.close() }
                runCatching { imageReader?.close() }
                runCatching { thread.quitSafely() }
                if (cont.isActive) {
                    cont.resume(result)
                }
            }

            cont.invokeOnCancellation {
                cleanupAndFinish(null)
            }

            try {
                imageReader = ImageReader.newInstance(
                    chosenSize.width,
                    chosenSize.height,
                    ImageFormat.JPEG,
                    2
                )
                imageReader.setOnImageAvailableListener({ reader ->
                    val image = runCatching { reader.acquireLatestImage() }.getOrNull()
                    if (image == null) {
                        cleanupAndFinish(null)
                        return@setOnImageAvailableListener
                    }
                    val rawBytes = try {
                        val buffer = image.planes[0].buffer
                        ByteArray(buffer.remaining()).also { buffer.get(it) }
                    } finally {
                        image.close()
                    }
                    val orientedBytes = rotateJpegIfNeeded(
                        rawBytes = rawBytes,
                        sensorOrientation = sensorOrientation,
                        isFrontFacing = lensFacing == CameraCharacteristics.LENS_FACING_FRONT
                    )
                    cleanupAndFinish(orientedBytes)
                }, handler)

                manager.openCamera(
                    cameraId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            cameraDevice = camera
                            val surface = imageReader?.surface
                            if (surface == null) {
                                cleanupAndFinish(null)
                                return
                            }
                            runCatching {
                                @Suppress("DEPRECATION")
                                camera.createCaptureSession(
                                    listOf(surface),
                                    object : CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(session: CameraCaptureSession) {
                                            captureSession = session
                                            runCatching {
                                                val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                                                    addTarget(surface)
                                                    set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                                    set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                                    set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                                                    set(CaptureRequest.JPEG_QUALITY, 88.toByte())
                                                }.build()
                                                // Small delay lets auto-exposure settle cleanly without preview
                                                handler.postDelayed({
                                                    if (!finished.get()) {
                                                        runCatching {
                                                            session.capture(req, null, handler)
                                                        }.onFailure { cleanupAndFinish(null) }
                                                    }
                                                }, 250L)
                                            }.onFailure {
                                                cleanupAndFinish(null)
                                            }
                                        }

                                        override fun onConfigureFailed(session: CameraCaptureSession) {
                                            cleanupAndFinish(null)
                                        }
                                    },
                                    handler
                                )
                            }.onFailure {
                                cleanupAndFinish(null)
                            }
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            cleanupAndFinish(null)
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            cleanupAndFinish(null)
                        }
                    },
                    handler
                )
            } catch (_: Throwable) {
                cleanupAndFinish(null)
            }
        }

    private fun selectFrontCameraId(manager: CameraManager): String? {
        val ids = runCatching { manager.cameraIdList }.getOrNull() ?: return null
        val front = ids.firstOrNull { id ->
            runCatching {
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_FRONT
            }.getOrDefault(false)
        }
        return front ?: ids.firstOrNull()
    }

    private fun pickJpegSize(characteristics: CameraCharacteristics?): Size {
        val map = characteristics?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val sizes = map?.getOutputSizes(ImageFormat.JPEG)?.toList().orEmpty()
        if (sizes.isEmpty()) return Size(1280, 960)
        return sizes
            .filter { it.width >= 720 && it.height >= 480 }
            .minByOrNull { kotlin.math.abs(it.width * it.height - 1280 * 960) }
            ?: sizes.maxByOrNull { it.width * it.height }
            ?: Size(1280, 960)
    }

    private fun rotateJpegIfNeeded(
        rawBytes: ByteArray,
        sensorOrientation: Int,
        isFrontFacing: Boolean
    ): ByteArray {
        return runCatching {
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return rawBytes
            val matrix = Matrix()
            if (sensorOrientation != 0) {
                matrix.postRotate(sensorOrientation.toFloat())
            }
            if (isFrontFacing) {
                matrix.postScale(-1f, 1f)
            }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            val out = ByteArrayOutputStream()
            rotated.compress(Bitmap.CompressFormat.JPEG, 88, out)
            rotated.recycle()
            out.toByteArray()
        }.getOrDefault(rawBytes)
    }

    private fun saveToAppAndGallery(context: Context, jpegBytes: ByteArray): IntruderPhotoResult {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "intruder_${stamp}_${System.currentTimeMillis() % 1000}.jpg"

        // A) Save inside app storage: /Zoya/Intruder/intruder_...jpg
        val appDir = File(context.filesDir, "Zoya/Intruder").apply {
            if (!exists()) mkdirs()
        }
        val appFile = File(appDir, fileName)
        runCatching {
            FileOutputStream(appFile).use { it.write(jpegBytes) }
        }

        // B) Save in Gallery: /DCIM/Zoya Guard/intruder_...jpg via MediaStore
        var galleryUriStr = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/Zoya Guard")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = runCatching {
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                runCatching {
                    resolver.openOutputStream(uri)?.use { it.write(jpegBytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    galleryUriStr = uri.toString()
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val dcimDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    "Zoya Guard"
                ).apply {
                    if (!exists()) mkdirs()
                }
                val galleryFile = File(dcimDir, fileName)
                FileOutputStream(galleryFile).use { it.write(jpegBytes) }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(galleryFile.absolutePath),
                    arrayOf("image/jpeg"),
                    null
                )
                galleryUriStr = galleryFile.absolutePath
            }
        }

        return IntruderPhotoResult(
            appFilePath = appFile.absolutePath,
            galleryUri = galleryUriStr
        )
    }

    fun saveUserPhotoToGallery(context: Context, jpegBytes: ByteArray): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Zoya_${stamp}_${System.currentTimeMillis() % 1000}.jpg"
        var galleryUriStr = ""

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/Zoya Camera")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = runCatching {
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                runCatching {
                    resolver.openOutputStream(uri)?.use { it.write(jpegBytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    galleryUriStr = uri.toString()
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val dcimDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    "Zoya Camera"
                ).apply {
                    if (!exists()) mkdirs()
                }
                val galleryFile = File(dcimDir, fileName)
                FileOutputStream(galleryFile).use { it.write(jpegBytes) }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(galleryFile.absolutePath),
                    arrayOf("image/jpeg"),
                    null
                )
                galleryUriStr = android.net.Uri.fromFile(galleryFile).toString()
            }
        }
        return galleryUriStr
    }

    fun saveScreenshotToGallery(context: Context, bitmap: Bitmap): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Zoya_Screenshot_${stamp}_${System.currentTimeMillis() % 1000}.png"
        val pngBytes = runCatching {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }.getOrNull() ?: return ""

        var galleryUriStr = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_DCIM}/Zoya Screenshots")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = runCatching {
                resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                runCatching {
                    resolver.openOutputStream(uri)?.use { it.write(pngBytes) }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    galleryUriStr = uri.toString()
                }
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val dcimDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM),
                    "Zoya Screenshots"
                ).apply {
                    if (!exists()) mkdirs()
                }
                val galleryFile = File(dcimDir, fileName)
                FileOutputStream(galleryFile).use { it.write(pngBytes) }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(galleryFile.absolutePath),
                    arrayOf("image/png"),
                    null
                )
                galleryUriStr = android.net.Uri.fromFile(galleryFile).toString()
            }
        }
        return galleryUriStr
    }
}
