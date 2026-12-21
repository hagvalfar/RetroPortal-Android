package com.portalos.retroportal.overlay

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handles Android MediaProjection screenshots (PNG -> Pictures/RetroPortal/)
 * and screen recordings (MP4 -> Movies/RetroPortal/) directly from the in-game overlay.
 */
object ScreenCaptureHelper {
    @Volatile
    var permissionResultCode: Int = 0
    @Volatile
    var permissionData: Intent? = null

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingPfd: ParcelFileDescriptor? = null

    @Volatile
    var isRecording: Boolean = false
        private set

    fun hasPermission(): Boolean = permissionResultCode != 0 && permissionData != null

    fun storePermission(resultCode: Int, data: Intent?) {
        permissionResultCode = resultCode
        permissionData = data?.clone() as? Intent ?: data
    }

    private fun ensureProjection(context: Context): MediaProjection? {
        if (!hasPermission()) return null
        mediaProjection?.let { return it }
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val data = permissionData ?: return null
        val mp = runCatching { mgr.getMediaProjection(permissionResultCode, data) }.getOrNull()
        mediaProjection = mp
        return mp
    }

    fun takeScreenshot(context: Context, onResult: (Boolean, String) -> Unit) {
        val projection = ensureProjection(context)
        if (projection == null) {
            onResult(false, "Enable Screen Capture in Settings → Overlay")
            return
        }
        val (w, h, dpi) = screenMetrics(context)
        val imageReader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        val vd = projection.createVirtualDisplay(
            "RetroPortalShot",
            w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.surface,
            null,
            null,
        )
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                val image = imageReader.acquireLatestImage()
                if (image == null) {
                    onResult(false, "Screenshot frame unavailable")
                    return@postDelayed
                }
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * w
                val rawBmp = Bitmap.createBitmap(
                    w + rowPadding / pixelStride,
                    h,
                    Bitmap.Config.ARGB_8888,
                )
                rawBmp.copyPixelsFromBuffer(buffer)
                val finalBmp = Bitmap.createBitmap(rawBmp, 0, 0, w, h)
                image.close()

                val name = "RetroPortal_${timestamp()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/RetroPortal")
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        finalBmp.compress(Bitmap.CompressFormat.PNG, 95, out)
                    }
                    onResult(true, "Saved Pictures/RetroPortal/$name")
                } else {
                    onResult(false, "Could not save screenshot")
                }
                rawBmp.recycle()
                if (finalBmp !== rawBmp) finalBmp.recycle()
            } catch (t: Throwable) {
                onResult(false, "Screenshot error: ${t.message ?: "unknown"}")
            } finally {
                runCatching { vd.release() }
                runCatching { imageReader.close() }
            }
        }, 180L)
    }

    fun startRecording(context: Context): Pair<Boolean, String> {
        if (isRecording) return false to "Already recording"
        val projection = ensureProjection(context)
            ?: return false to "Enable Screen Capture in Settings → Overlay"
        return try {
            val (w, h, dpi) = screenMetrics(context)
            // Keep dimensions even for H.264 encoder compatibility
            val recW = if (w % 2 == 0) w else w - 1
            val recH = if (h % 2 == 0) h else h - 1

            val name = "RetroPortal_${timestamp()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/RetroPortal")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return false to "Could not create video file"
            val pfd = context.contentResolver.openFileDescriptor(uri, "rw")
                ?: return false to "Could not open video descriptor"
            recordingPfd = pfd

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setVideoSource(MediaRecorder.VideoSource.SURFACE)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setOutputFile(pfd.fileDescriptor)
                setVideoEncoder(MediaRecorder.VideoEncoder.H264)
                setVideoSize(recW, recH)
                setVideoFrameRate(30)
                setVideoEncodingBitRate(8_000_000)
                prepare()
            }
            mediaRecorder = recorder
            virtualDisplay = projection.createVirtualDisplay(
                "RetroPortalRec",
                recW, recH, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null,
            )
            recorder.start()
            isRecording = true
            true to "Recording → Movies/RetroPortal/$name"
        } catch (t: Throwable) {
            stopRecordingInternal()
            false to "Recording failed: ${t.message ?: "unknown"}"
        }
    }

    fun stopRecording(): Pair<Boolean, String> {
        if (!isRecording) return false to "Not recording"
        stopRecordingInternal()
        return true to "Recording saved to Movies/RetroPortal/"
    }

    private fun stopRecordingInternal() {
        isRecording = false
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { recordingPfd?.close() }
        recordingPfd = null
    }

    @Suppress("DEPRECATION")
    private fun screenMetrics(context: Context): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        wm.defaultDisplay.getRealMetrics(dm)
        return Triple(dm.widthPixels, dm.heightPixels, dm.densityDpi)
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
