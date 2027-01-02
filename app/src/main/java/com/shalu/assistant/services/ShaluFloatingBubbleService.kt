package com.shalu.assistant.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.speech.tts.TextToSpeech
import com.shalu.assistant.MainActivity
import com.shalu.assistant.R
import com.shalu.assistant.modules.ShaluModulePrefs
import java.util.Calendar
import java.util.Locale

class ShaluFloatingBubbleService : Service() {
    private lateinit var wm: WindowManager
    private var shell: LinearLayout? = null
    private var avatar: ImageView? = null
    private var panel: LinearLayout? = null
    private var latestMessage = ""
    private var state = "morning"
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) tts?.language = Locale.getDefault()
        }
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("shalu_bubble", "SHALU floating bubble", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(this, 7314, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        val notification = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "shalu_bubble") else @Suppress("DEPRECATION") Notification.Builder(this)
        startForeground(7314, notification.setSmallIcon(R.drawable.ic_notification).setContentTitle("SHALU bubble is active").setContentText("Tap the avatar for quick actions").setContentIntent(open).setOngoing(true).build())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!ShaluModulePrefs.enabled(this, "floating_bubble") || !Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        latestMessage = intent?.getStringExtra("message").orEmpty().ifBlank { latestMessage }
        state = stateFor(intent?.getStringExtra("kind") ?: "general")
        if (shell == null) showBubble() else refreshAvatar()
        return START_STICKY
    }

    private fun stateFor(kind: String): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            kind == "call" || kind == "message" -> "calls"
            kind == "work" || kind == "booking" || kind == "reminder" -> "work"
            kind == "care" || hour >= 21 || hour < 6 -> "night"
            hour < 11 -> "morning"
            Calendar.getInstance().get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY -> "festive"
            else -> "playful"
        }
    }

    private fun slot(name: String): Int = resources.getIdentifier(name, "drawable", packageName).takeIf { it != 0 } ?: R.drawable.shalu_avatar_main
    private fun avatarRes() = slot(when (state) {
        "morning" -> "shalu_morning_casual"
        "work" -> "shalu_work_smart"
        "calls" -> "shalu_calls_cute"
        "night" -> "shalu_night_cozy"
        "festive" -> "shalu_festive_kurti"
        else -> "shalu_hoodie_playful"
    })
    private fun emoji() = when(state) { "morning" -> "☀️"; "work" -> "💼"; "calls" -> "💌"; "night" -> "🌙"; "festive" -> "✨"; else -> "😄" }
    private fun ring() = when(state) {
        "morning" -> Color.rgb(255,185,65); "work" -> Color.rgb(90,145,220)
        "calls" -> Color.rgb(239,105,160); "night" -> Color.rgb(137,115,194)
        "festive" -> Color.rgb(239,169,65); else -> Color.rgb(80,185,145)
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun ringBg() = GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(Color.WHITE); setStroke(dp(3),ring()) }
    private fun refreshAvatar() {
        avatar?.setImageResource(avatarRes())
        shell?.background = ringBg()
        (shell?.getChildAt(1) as? TextView)?.text = emoji()
    }
    private fun params(w:Int,h:Int,x:Int=12) = WindowManager.LayoutParams(w,h,
        if(Build.VERSION.SDK_INT>=26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT
    ).apply { gravity=Gravity.START or Gravity.CENTER_VERTICAL; this.x=x; y=dp(180) }

    private fun showBubble() {
        shell = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER; background=ringBg(); setPadding(dp(3),dp(3),dp(3),dp(3)); setOnClickListener { togglePanel() } }
        avatar = ImageView(this).apply { setImageResource(avatarRes()); scaleType=ImageView.ScaleType.CENTER_CROP; clipToOutline=true; background=GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(Color.WHITE) } }
        shell!!.addView(avatar,LinearLayout.LayoutParams(dp(56),dp(56)))
        shell!!.addView(TextView(this).apply { text=emoji(); textSize=11f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); background=GradientDrawable().apply { shape=GradientDrawable.OVAL; setColor(ring()) } },LinearLayout.LayoutParams(dp(23),dp(23)).apply { gravity=Gravity.END; topMargin=-dp(13) })
        wm.addView(shell,params(dp(68),dp(78)))
    }

    private fun togglePanel() {
        panel?.let { runCatching { wm.removeView(it) }; panel=null; return }
        panel=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(8),dp(7),dp(8),dp(7))
            background=GradientDrawable().apply { setColor(Color.WHITE); cornerRadius=dp(24).toFloat(); setStroke(dp(2),ring()) }
        }
        fun action(label:String, click:()->Unit) { panel!!.addView(TextView(this).apply { text=label; textSize=11f; setTextColor(Color.rgb(117,68,93)); setPadding(dp(6),dp(8),dp(6),dp(8)); setOnClickListener { click(); panel?.let { runCatching { wm.removeView(it) } }; panel=null } }) }
        action("Read Message") { if(latestMessage.isNotBlank() && ttsReady) tts?.speak(latestMessage,TextToSpeech.QUEUE_FLUSH,null,"shalu_bubble_read") else Toast.makeText(this,"No recent message available",Toast.LENGTH_SHORT).show() }
        action("Reply") { launch("reply") }
        action("Ask Shalu") { launch("ask") }
        action("Open App") { launch("open") }
        wm.addView(panel,params(WindowManager.LayoutParams.WRAP_CONTENT,dp(54),dp(78)))
    }

    private fun launch(action:String) {
        val i=Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("shalu_bubble_action",action)
        if(action=="ask") i.putExtra("shalu_wake_word",true)
        if(action=="reply") i.putExtra("shalu_reply_message",latestMessage)
        startActivity(i)
    }
    override fun onDestroy() {
        panel?.let { runCatching { wm.removeView(it) } }; shell?.let { runCatching { wm.removeView(it) } }
        tts?.stop(); tts?.shutdown(); super.onDestroy()
    }
}
