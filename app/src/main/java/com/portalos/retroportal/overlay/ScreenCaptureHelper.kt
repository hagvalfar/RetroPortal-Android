package com.portalos.retroportal.overlay

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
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
import kotlin.concurrent.thread

/**
 * Handles Android MediaProjection screenshots (PNG -> Pictures/RetroPortal/)
 * and screen recordings (MP4 -> Movies/RetroPortal/) directly from the in-game overlay.
 *
 * Android 14+ rules this follows:
 *  - a consent result may be turned into a MediaProjection only once,
 *  - a callback must be registered before the first createVirtualDisplay(),
 *  - createVirtualDisplay() may be called only once per MediaProjection.
 * So one VirtualDisplay is created per projection, and its output surface is swapped
 * between the screenshot ImageReader and the MediaRecorder.
 *
 * getMediaProjection() needs a running foreground service of type mediaProjection
 * (InGameOverlayService), so capture is always started from that service.
 */
object ScreenCaptureHelper {
    private const val SHOT_TIMEOUT_MS = 1500L

    @Volatile
    var permissionResultCode: Int = 0
    @Volatile
    var permissionData: Intent? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var recordingPfd: ParcelFileDescriptor? = null
    private var shotInProgress = false

    @Volatile
    var isRecording: Boolean = false
        private set

    /** True while a projection is live or an unused consent result is waiting to become one. */
    fun hasPermission(): Boolean =
        mediaProjection != null || (permissionResultCode != 0 && permissionData != null)

    fun storePermission(resultCode: Int, data: Intent?) {
        releaseProjection()
        permissionResultCode = resultCode
        permissionData = data?.clone() as? Intent ?: data
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            // The user or the system ended the session (e.g. via the status bar chip).
            // The consent token is spent, so a new one has to be requested.
            stopRecordingInternal()
            runCatching { virtualDisplay?.release() }
            virtualDisplay = null
            mediaProjection = null
        }
    }

    private fun ensureProjection(context: Context): MediaProjection? {
        mediaProjection?.let { return it }
        val data = permissionData ?: return null
        if (permissionResultCode == 0) return null
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mp = runCatching { mgr.getMediaProjection(permissionResultCode, data) }.getOrNull()
        // The consent result is single-use: forget it whether or not it worked.
        permissionResultCode = 0
        permissionData = null
        if (mp != null) {
            mp.registerCallback(projectionCallback, mainHandler)
            mediaProjection = mp
        }
        return mp
    }

    /** The single VirtualDisplay of the current projection, sized w×h; created on first use. */
    private fun ensureVirtualDisplay(projection: MediaProjection, w: Int, h: Int, dpi: Int): VirtualDisplay? {
        virtualDisplay?.let {
            it.resize(w, h, dpi)
            return it
        }
        val vd = runCatching {
            projection.createVirtualDisplay(
                "RetroPortalCapture",
                w, h, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                null,
                null,
                mainHandler,
            )
        }.getOrNull()
        virtualDisplay = vd
        return vd
    }

    fun takeScreenshot(context: Context, onResult: (Boolean, String) -> Unit) {
        if (isRecording) {
            onResult(false, "Stop the recording before taking a screenshot")
            return
        }
        if (shotInProgress) return
        val projection = ensureProjection(context)
        if (projection == null) {
            onResult(false, "Enable Screen Capture in Settings → Overlay & HUD")
            return
        }
        val (w, h, dpi) = screenMetrics(context)
        val imageReader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        val vd = ensureVirtualDisplay(projection, w, h, dpi)
        if (vd == null) {
            imageReader.close()
            onResult(false, "Screen capture unavailable")
            return
        }
        shotInProgress = true
        val appContext = context.applicationContext
        var finished = false
        lateinit var timeout: Runnable

        fun finish(image: Image?) {
            if (finished) {
                image?.close()
                return
            }
            finished = true
            mainHandler.removeCallbacks(timeout)
            val bitmap = try {
                image?.let { toBitmap(it, w, h) }
            } catch (t: Throwable) {
                null
            } finally {
                image?.close()
                runCatching { imageReader.setOnImageAvailableListener(null, null) }
                runCatching { virtualDisplay?.surface = null }
                runCatching { imageReader.close() }
                shotInProgress = false
            }
            if (bitmap == null) {
                onResult(false, "Screenshot frame unavailable")
                return
            }
            // PNG-encoding a full frame takes long enough to stutter a game: do it off the main thread.
            thread(name = "RetroPortalShot") {
                val result = savePng(appContext, bitmap)
                bitmap.recycle()
                mainHandler.post { onResult(result.first, result.second) }
            }
        }

        timeout = Runnable { finish(runCatching { imageReader.acquireLatestImage() }.getOrNull()) }
        imageReader.setOnImageAvailableListener({ reader ->
            finish(runCatching { reader.acquireLatestImage() }.getOrNull())
        }, mainHandler)
        mainHandler.postDelayed(timeout, SHOT_TIMEOUT_MS)
        vd.surface = imageReader.surface
    }

    private fun toBitmap(image: Image, w: Int, h: Int): Bitmap {
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val rowPadding = plane.rowStride - pixelStride * w
        val raw = Bitmap.createBitmap(w + rowPadding / pixelStride, h, Bitmap.Config.ARGB_8888)
        raw.copyPixelsFromBuffer(plane.buffer)
        if (raw.width == w) return raw
        val cropped = Bitmap.createBitmap(raw, 0, 0, w, h)
        raw.recycle()
        return cropped
    }

    private fun savePng(context: Context, bitmap: Bitmap): Pair<Boolean, String> = try {
        val name = "RetroPortal_${timestamp()}.png"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/RetroPortal")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            false to "Could not save screenshot"
        } else {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            true to "Saved Pictures/RetroPortal/$name"
        }
    } catch (t: Throwable) {
        false to "Screenshot error: ${t.message ?: "unknown"}"
    }

    fun startRecording(context: Context): Pair<Boolean, String> {
        if (isRecording) return false to "Already recording"
        if (shotInProgress) return false to "Screenshot in progress"
        val projection = ensureProjection(context)
            ?: return false to "Enable Screen Capture in Settings → Overlay & HUD"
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
            val vd = ensureVirtualDisplay(projection, recW, recH, dpi)
                ?: throw IllegalStateException("screen capture unavailable")
            vd.surface = recorder.surface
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
        // Detach the recorder's surface but keep the VirtualDisplay: Android 14+ won't let us create another.
        runCatching { virtualDisplay?.surface = null }
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.reset() }
        runCatching { mediaRecorder?.release() }
        mediaRecorder = null
        runCatching { recordingPfd?.close() }
        recordingPfd = null
    }

    /** Ends the capture session entirely (when the hosting foreground service stops or consent is renewed). */
    fun releaseProjection() {
        stopRecordingInternal()
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        val mp = mediaProjection
        mediaProjection = null
        if (mp != null) {
            runCatching { mp.unregisterCallback(projectionCallback) }
            runCatching { mp.stop() }
        }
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
