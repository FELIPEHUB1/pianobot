package com.pianobot

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var msg: TextView
    private lateinit var playBtn: Button
    private lateinit var accBtn: Button
    private lateinit var panel: LinearLayout

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingWelcome = false
    private var welcomed = false
    private var dialogShown = false
    private var waitingOverlay = false

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Config.load(this)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        tts = TextToSpeech(this) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.language = Locale("pt", "BR")
                ttsReady = true
                if (pendingWelcome) { pendingWelcome = false; say() }
            }
        }

        val frame = FrameLayout(this)
        frame.addView(FireView(this), FrameLayout.LayoutParams(MATCH, MATCH))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(40), dp(28), dp(40))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(col, MATCH, WRAP) }
        frame.addView(scroll, FrameLayout.LayoutParams(MATCH, MATCH))

        val title = TextView(this).apply {
            text = "🔥 PIANO BOT 🔥"
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FFC24A"))
            setShadowLayer(18f, 0f, 0f, Color.parseColor("#FF4500"))
            gravity = Gravity.CENTER
        }
        msg = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(24))
        }
        accBtn = fireButton("Ativar acessibilidade", "#E65100").apply {
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        playBtn = fireButton("▶  PLAY", "#D50000").apply {
            textSize = 28f
            setOnClickListener { onPlay() }
        }

        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(28), 0, 0)
        }
        val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
        var hitV = prefs.getInt("hit", 72)
        var speedV = prefs.getInt("speed", 11)
        panel.addView(seekRow("Linha de toque", 50, 90, hitV, { "$it%" }) {
            hitV = it; Config.save(this, hitV, speedV)
        })
        panel.addView(seekRow("Velocidade da queda (segurar)", 5, 45, speedV, { "%.1f".format(it / 10f) }) {
            speedV = it; Config.save(this, hitV, speedV)
        })

        listOf<View>(title, msg, accBtn, playBtn, panel).forEach { col.addView(it, MATCH, WRAP) }
        setContentView(frame)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        if (!accEnabled()) {
            msg.text = "Para o bot poder tocar na tela, ative o Piano Bot em Acessibilidade."
            accBtn.visibility = View.VISIBLE
            playBtn.visibility = View.GONE
            panel.visibility = View.GONE
            if (!dialogShown) {
                dialogShown = true
                AlertDialog.Builder(this)
                    .setTitle("Permissão necessária")
                    .setMessage("Ative o Piano Bot em Acessibilidade para ele poder clicar na tela.\n\nAcessibilidade > Apps baixados > Piano Bot > Ligar > Permitir.")
                    .setPositiveButton("Ir para Acessibilidade") { _, _ ->
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                    .setNegativeButton("Depois", null)
                    .show()
            }
        } else {
            msg.text = "Bem-vindo ao meu bot de autoplay de Piano Tiles 3!"
            accBtn.visibility = View.GONE
            playBtn.visibility = View.VISIBLE
            panel.visibility = View.VISIBLE
            welcome()
            if (waitingOverlay && Settings.canDrawOverlays(this)) {
                waitingOverlay = false
                requestCapture()
            }
        }
    }

    private fun accEnabled(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        return s.contains("$packageName/${TapService::class.java.name}", ignoreCase = true)
    }

    private fun welcome() {
        if (welcomed) return
        welcomed = true
        if (ttsReady) say() else pendingWelcome = true
    }

    private fun say() {
        tts?.speak("Bem-vindo ao meu bot de autoplay de Piano Tiles 3", TextToSpeech.QUEUE_FLUSH, null, "w")
    }

    private fun onPlay() {
        if (!Settings.canDrawOverlays(this)) {
            waitingOverlay = true
            Toast.makeText(this, "Permita \"Sobrepor a outros apps\" para o Piano Bot.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        requestCapture()
    }

    private fun requestCapture() {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(mpm.createScreenCaptureIntent(), 100)
    }

    @Deprecated("simples")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req == 100 && res == RESULT_OK && data != null) {
            val i = Intent(this, CaptureService::class.java).putExtra("code", res).putExtra("data", data)
            startForegroundService(i)
            Toast.makeText(this, "Bot ligado! Abra o jogo e use o botão flutuante.", Toast.LENGTH_LONG).show()
            moveTaskToBack(true)
        }
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    private fun fireButton(t: String, color: String): Button = Button(this).apply {
        text = t
        isAllCaps = false
        setTextColor(Color.WHITE)
        textSize = 20f
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            cornerRadius = dp(32).toFloat()
            setColor(Color.parseColor(color))
            setStroke(dp(2), Color.parseColor("#FFC24A"))
        }
        setPadding(dp(16), dp(16), dp(16), dp(16))
    }

    private fun seekRow(label: String, min: Int, max: Int, cur: Int, fmt: (Int) -> String, onChange: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(8), 0, dp(8)) }
        val tv = TextView(this).apply { setTextColor(Color.WHITE); text = "$label: ${fmt(cur)}" }
        val sb = SeekBar(this).apply {
            this.min = min
            this.max = max
            progress = cur
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) {
                    tv.text = "$label: ${fmt(p)}"
                    onChange(p)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        row.addView(tv)
        row.addView(sb)
        return row
    }
}
