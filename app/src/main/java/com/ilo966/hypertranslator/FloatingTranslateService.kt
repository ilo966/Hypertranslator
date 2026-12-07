package com.ilo966.hypertranslator

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Window
import android.view.WindowManager.LayoutParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

class FloatingTranslateService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    private fun params(width: Int, height: Int, gravity: Int = Gravity.TOP or Gravity.START): LayoutParams =
        LayoutParams(width, height, LayoutParams.TYPE_APPLICATION_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { this.gravity = gravity }

    private fun rounded(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun showBubble() {
        if (bubble != null) return
        val b = TextView(this).apply {
            text = "文"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(Color.rgb(40, 185, 205), 60f)
            elevation = 12f
            setOnClickListener { showPanel() }
        }
        val lp = params(58, 58).apply { x = 18; y = 220 }
        b.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0; var sy = 0; var rx = 0f; var ry = 0f; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; rx = e.rawX; ry = e.rawY; moved = false; return true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (e.rawX-rx).toInt(); val dy = (e.rawY-ry).toInt()
                        if (kotlin.math.abs(dx)+kotlin.math.abs(dy)>8) moved = true
                        lp.x = sx+dx; lp.y = sy+dy
                        wm.updateViewLayout(b, lp); return true
                    }
                    MotionEvent.ACTION_UP -> { if (!moved) showPanel(); return true }
                }
                return false
            }
        })
        bubble = b
        wm.addView(b, lp)
    }

    private fun showPanel() {
        if (panel != null) { closePanel(); return }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 16, 18, 16)
            background = rounded(Color.rgb(25, 25, 27), 30f)
            elevation = 18f
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(this).apply { text = "🌐  Translate"; textSize = 18f; setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        val close = TextView(this).apply { text = "✕"; textSize = 25f; setTextColor(Color.LTGRAY); setPadding(12, 0, 4, 8); setOnClickListener { closePanel() } }
        header.addView(title); header.addView(close); root.addView(header)
        val input = EditText(this).apply {
            hint = "Type in the words or sentences"
            textSize = 16f
            setTextColor(Color.WHITE); setHintTextColor(Color.LTGRAY)
            setPadding(16, 16, 16, 16)
            background = rounded(Color.rgb(55, 55, 57), 20f)
            minLines = 2; maxLines = 4
        }
        val inputLp = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 18 }
        root.addView(input, inputLp)
        val translate = Button(this).apply {
            text = "Translate"
            setOnClickListener {
                val words = input.text.toString().trim()
                if (words.isEmpty()) { Toast.makeText(this@FloatingTranslateService, "Type something first", Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                isEnabled = false
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) { requestTranslation(words) }
                        input.setText(result)
                    } catch (e: Exception) {
                        Toast.makeText(this@FloatingTranslateService, e.message ?: "Translation failed", Toast.LENGTH_LONG).show()
                    } finally { isEnabled = true }
                }
            }
        }
        root.addView(translate, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 10 })
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, 18, 0, 0) }
        fun action(label: String, click: () -> Unit) {
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(5, 4, 5, 4) }
            val icon = TextView(this).apply { text = label.substringBefore(" "); textSize = 25f; setTextColor(Color.CYAN); gravity = Gravity.CENTER }
            val caption = TextView(this).apply { text = label.substringAfter(" "); textSize = 11f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
            col.addView(icon); col.addView(caption)
            col.setOnClickListener { click() }
            actions.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        }
        action("▣ Translate screen") {
            input.requestFocus()
            Toast.makeText(this, "Copy text from the screen, then paste it here to translate.", Toast.LENGTH_LONG).show()
        }
        action("◉ Translate camera") {
            try { startActivity(Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            catch (_: Exception) { Toast.makeText(this, "No camera app found", Toast.LENGTH_SHORT).show() }
        }
        action("文 AI Interpreter") {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        root.addView(actions)
        val lp = params((resources.displayMetrics.widthPixels - 36).coerceAtMost(620), -2).apply {
            x = 18; y = (resources.displayMetrics.heightPixels * 0.12f).toInt()
            flags = LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        panel = root
        wm.addView(root, lp)
    }

    private fun closePanel() {
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
    }

    private fun requestTranslation(text: String): String {
        val q = URLEncoder.encode(text, "UTF-8")
        val pair = URLEncoder.encode("auto|en", "UTF-8")
        val c = URL("https://api.mymemory.translated.net/get?q=$q&langpair=$pair").openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        return try {
            val body = (if (c.responseCode in 200..299) c.inputStream else c.errorStream).bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            if (json.optInt("responseStatus") != 200) throw IllegalStateException(json.optString("responseDetails", "Translation unavailable"))
            json.getJSONObject("responseData").optString("translatedText").ifBlank { throw IllegalStateException("No translation returned") }
        } finally { c.disconnect() }
    }

    override fun onDestroy() {
        closePanel()
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        super.onDestroy()
    }
}
