package com.custom.framelauncher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.app.ActivityCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: ConstraintLayout
    private lateinit var txtDay: TextView
    private lateinit var txtClock: TextView
    private lateinit var txtDate: TextView
    private lateinit var photoFrameBorder: FrameLayout
    private lateinit var slideshowImageA: ImageView
    private lateinit var slideshowImageB: ImageView
    private lateinit var dockContainer: LinearLayout
    private lateinit var dockButtons: List<ImageButton>

    private var isDarkMode = false
    private var showingImageA = true
    private val handler = Handler(Looper.getMainLooper())
    private var photoFiles: List<File> = emptyList()
    private var currentPhotoIndex = 0

    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClockAndDate()
            handler.postDelayed(this, 1000)
        }
    }

    private val slideshowRunnable = object : Runnable {
        override fun run() {
            showNextPhoto()
            handler.postDelayed(this, 10_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        hideSystemUI()
        setContentView(R.layout.activity_main)

        rootContainer = findViewById(R.id.rootContainer)
        txtDay = findViewById(R.id.txtDay)
        txtClock = findViewById(R.id.txtClock)
        txtDate = findViewById(R.id.txtDate)
        photoFrameBorder = findViewById(R.id.photoFrameBorder)
        slideshowImageA = findViewById(R.id.slideshowImageA)
        slideshowImageB = findViewById(R.id.slideshowImageB)
        dockContainer = findViewById(R.id.dockContainer)

        val btnNetflix = findViewById<ImageButton>(R.id.btnNetflix)
        val btnYoutube = findViewById<ImageButton>(R.id.btnYoutube)
        val btnVlc = findViewById<ImageButton>(R.id.btnVlc)
        val btnPs5 = findViewById<ImageButton>(R.id.btnPs5)
        val btnPs4 = findViewById<ImageButton>(R.id.btnPs4)
        val btnSettings = findViewById<ImageButton>(R.id.btnSettings)
        val btnDisplay = findViewById<ImageButton>(R.id.btnDisplay)
        val btnDarkMode = findViewById<ImageButton>(R.id.btnDarkMode)

        dockButtons = listOf(btnNetflix, btnYoutube, btnVlc, btnPs5, btnPs4, btnSettings, btnDisplay, btnDarkMode)

        dockButtons.forEach { btn ->
            btn.setOnFocusChangeListener { v, hasFocus ->
                v.animate().scaleX(if (hasFocus) 1.12f else 1.0f)
                    .scaleY(if (hasFocus) 1.12f else 1.0f)
                    .setDuration(140).start()
            }
        }

        btnNetflix.setOnClickListener { openApp("com.netflix.ninja", "Netflix") }
        btnYoutube.setOnClickListener { openApp("com.google.android.youtube.tv", "YouTube") }
        btnVlc.setOnClickListener { openApp("org.videolan.vlc", "VLC") }
        btnPs5.setOnClickListener { switchHdmiInput(1) }
        btnPs4.setOnClickListener { switchHdmiInput(2) }
        btnSettings.setOnClickListener { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        btnDisplay.setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
        btnDarkMode.setOnClickListener { toggleDarkMode() }

        ActivityCompat.requestPermissions(
            this,
            arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.READ_MEDIA_IMAGES),
            101
        )

        applyThemeColors()
        btnNetflix.requestFocus()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101) {
            loadWallpapers()
            if (photoFiles.isNotEmpty()) {
                handler.removeCallbacks(slideshowRunnable)
                handler.post(slideshowRunnable)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemUI()
        loadWallpapers()
        handler.post(clockRunnable)
        handler.post(slideshowRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockRunnable)
        handler.removeCallbacks(slideshowRunnable)
    }

    private fun hideSystemUI() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        )
    }

    private fun updateClockAndDate() {
        val now = Date()
        txtDay.text = SimpleDateFormat("EEEE", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
        txtClock.text = SimpleDateFormat("HH.mm", Locale.ENGLISH).format(now)
        txtDate.text = SimpleDateFormat("dd MMM yy", Locale.ENGLISH).format(now).uppercase(Locale.ENGLISH)
    }

    private fun loadWallpapers() {
        val folder = File(Environment.getExternalStorageDirectory(), "Wallpapers")
        if (!folder.exists()) folder.mkdirs()
        photoFiles = folder.listFiles { file ->
            file.isFile && file.extension.lowercase() in listOf("jpg", "jpeg", "png", "webp")
        }?.sortedBy { it.name } ?: emptyList()
    }

    private fun showNextPhoto() {
        if (photoFiles.isEmpty()) {
            loadWallpapers()
            if (photoFiles.isEmpty()) return
        }
        if (currentPhotoIndex >= photoFiles.size) currentPhotoIndex = 0
        val file = photoFiles[currentPhotoIndex]
        currentPhotoIndex = (currentPhotoIndex + 1) % photoFiles.size

        val metrics = resources.displayMetrics
        val maxFrameHeight = (metrics.heightPixels * 0.765f).toInt()
        val maxFrameWidth = (metrics.widthPixels * 0.90f).toInt()

        val bitmap = decodeAndRotateBitmap(file.absolutePath, maxFrameWidth, maxFrameHeight) ?: return

        val incomingView = if (showingImageA) slideshowImageB else slideshowImageA
        val outgoingView = if (showingImageA) slideshowImageA else slideshowImageB
        showingImageA = !showingImageA

        incomingView.layoutParams = FrameLayout.LayoutParams(bitmap.width, bitmap.height)
        incomingView.setImageBitmap(bitmap)
        incomingView.alpha = 0f
        incomingView.visibility = View.VISIBLE

        val fadeDuration = 800L

        incomingView.animate()
            .alpha(1f)
            .setDuration(fadeDuration)
            .start()

        outgoingView.animate()
            .alpha(0f)
            .setDuration(fadeDuration)
            .withEndAction {
                outgoingView.visibility = View.GONE
                outgoingView.setImageDrawable(null)
            }
            .start()
    }

    private fun decodeAndRotateBitmap(path: String, maxWidth: Int, maxHeight: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, boundsOptions)
        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return null

        val rotationDegrees = getExifRotationDegrees(path)
        val isRotated = rotationDegrees == 90 || rotationDegrees == 270
        val effectiveW = if (isRotated) origH else origW
        val effectiveH = if (isRotated) origW else origH

        var inSampleSize = 1
        while (effectiveH / inSampleSize > maxHeight * 2 || effectiveW / inSampleSize > maxWidth * 2) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        var sampledBitmap = BitmapFactory.decodeFile(path, decodeOptions) ?: return null

        if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            val rotatedBitmap = Bitmap.createBitmap(
                sampledBitmap, 0, 0, sampledBitmap.width, sampledBitmap.height, matrix, true
            )
            if (rotatedBitmap != sampledBitmap) {
                sampledBitmap.recycle()
                sampledBitmap = rotatedBitmap
            }
        }

        val ratio = minOf(
            maxWidth.toFloat() / sampledBitmap.width.toFloat(),
            maxHeight.toFloat() / sampledBitmap.height.toFloat()
        )
        val targetW = (sampledBitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (sampledBitmap.height * ratio).toInt().coerceAtLeast(1)

        val finalBitmap = Bitmap.createScaledBitmap(sampledBitmap, targetW, targetH, true)
        if (finalBitmap != sampledBitmap) {sampledBitmap.recycle()
}
return finalBitmap
}
private fun getExifRotationDegrees(path: String): Int {
return try {
val exif = ExifInterface(path)
when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
ExifInterface.ORIENTATION_ROTATE_90 -> 90
ExifInterface.ORIENTATION_ROTATE_180 -> 180
ExifInterface.ORIENTATION_ROTATE_270 -> 270
else -> 0
}
} catch (e: Exception) {
0
}
}
private fun toggleDarkMode() {
isDarkMode = !isDarkMode
applyThemeColors()
}
private fun applyThemeColors() {
val bgHex = if (isDarkMode) "#19202D" else "#9E9589"
val fgHex = if (isDarkMode) "#E6DFD2" else "#19202D"
val frameHex = if (isDarkMode) "#E6DFD2" else "#FFFFFF"
val dockHex = if (isDarkMode) "#99242D3D" else "#99FFFFFF"
val bgColor = Color.parseColor(bgHex)
val fgColor = Color.parseColor(fgHex)
rootContainer.setBackgroundColor(bgColor)
photoFrameBorder.setBackgroundColor(Color.parseColor(frameHex))
dockContainer.setBackgroundColor(Color.parseColor(dockHex))
txtDay.setTextColor(fgColor)
txtClock.setTextColor(fgColor)
txtDate.setTextColor(fgColor)
dockButtons.forEach { it.setColorFilter(fgColor) }
}
private fun openApp(packageName: String, label: String) {
val intent = packageManager.getLeanbackLaunchIntentForPackage(packageName)
?: packageManager.getLaunchIntentForPackage(packageName)
if (intent != null) {
startActivity(intent)
} else {
Toast.makeText(this, "$label is not installed", Toast.LENGTH_SHORT).show()
}
}
private fun switchHdmiInput(hdmiNumber: Int) {
try {
val tvManager = getSystemService(Context.TV_INPUT_SERVICE) as TvInputManager
val allPassthrough = tvManager.tvInputList.filter { it.isPassthroughInput }
val hdmiOnly = allPassthrough.filter { it.type == TvInputInfo.TYPE_HDMI }
.sortedBy { it.id }
val searchPool = hdmiOnly.ifEmpty { allPassthrough }
val targetInput = searchPool.firstOrNull { input ->
val label = input.loadLabel(this).toString()
val customLabel = input.loadCustomLabel(this)?.toString() ?: ""
val combined = "$label $customLabel"
combined.contains("HDMI $hdmiNumber", ignoreCase = true) ||
combined.contains("HDMI$hdmiNumber", ignoreCase = true) ||
(hdmiNumber == 1 && combined.contains("PS5", ignoreCase = true)) ||
(hdmiNumber == 2 && combined.contains("PS4", ignoreCase = true))
} ?: searchPool.firstOrNull {
it.id.endsWith("HW${hdmiNumber + 1}", ignoreCase = true)
} ?: searchPool.getOrNull(hdmiNumber - 1)
if (targetInput != null) {
val uri = TvContract.buildChannelUriForPassthroughInput(targetInput.id)
val intent = Intent(Intent.ACTION_VIEW, uri).apply {
addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
startActivity(intent)
} else {
Toast.makeText(this, "HDMI $hdmiNumber not detected", Toast.LENGTH_SHORT).show()
}
} catch (e: Exception) {
Toast.makeText(this, "Unable to switch to HDMI $hdmiNumber", Toast.LENGTH_SHORT).show()
}
}
}
