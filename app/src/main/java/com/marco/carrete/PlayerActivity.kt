package com.marco.carrete

import android.app.Activity
import android.app.AlertDialog
import android.os.*
import android.view.*
import android.widget.*
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

class PlayerActivity : Activity() {
  private lateinit var vlc: LibVLC
  private lateinit var player: MediaPlayer
  private var file: ParcelFileDescriptor? = null
  private var fill = false
  private val handler = Handler(Looper.getMainLooper())
  private var tick: Runnable? = null

  override fun onCreate(state: Bundle?) {
    super.onCreate(state)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    val video = VLCVideoLayout(this)
    val controls = FrameLayout(this).apply { setBackgroundColor(0x77000000) }
    var shown = 0L
    var locked = false
    fun touch() { shown = SystemClock.uptimeMillis(); controls.visibility = View.VISIBLE }
    fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER }
    fun LinearLayout.button(icon: Int, text: String = "", size: Int = 48, bg: Int = 0, f: (TextView) -> Unit): TextView {
      val v = label(text, 13f).apply {
        gravity = Gravity.CENTER; minWidth = dp(size); minHeight = dp(size); compoundDrawablePadding = dp(6)
        val pad = if (text.isEmpty()) (dp(size) - dp(24)) / 2 else dp(8)
        setPadding(pad, 0, pad, 0); setCompoundDrawablesWithIntrinsicBounds(icon, 0, 0, 0)
        if (bg != 0) background = round(bg, size)
      }
      v.setOnClickListener { touch(); f(v) }
      v.press()
      addView(v, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(12); marginEnd = dp(12) })
      return v
    }
    val top = row().apply { setPadding(dp(20), dp(12), dp(20), 0) }
    val center = row()
    val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(32), 0, dp(32), dp(12)) }
    val padlock = row()
    top.button(R.drawable.back) { finish() }
    top.addView(label(intent.getStringExtra("title") ?: "", 17f), LinearLayout.LayoutParams(0, -2, 1f))
    fun lock(on: Boolean) {
      locked = on; touch()
      listOf(top, center, bottom).forEach { it.visibility = if (on) View.GONE else View.VISIBLE }
      padlock.visibility = if (on) View.VISIBLE else View.GONE
    }
    top.button(R.drawable.lock) { lock(true) }
    padlock.button(R.drawable.lock, "Desbloquear", 48, 0x33FFFFFF) { lock(false) }
    center.button(R.drawable.rew, "10", 70) { player.time = maxOf(0L, player.time - 10000) }
    val play = center.button(R.drawable.pause, "", 84) { if (player.isPlaying) player.pause() else player.play() }
    center.button(R.drawable.fwd, "10", 70) { player.time = player.time + 10000 }
    val time = label("", 12f)
    val gold = android.content.res.ColorStateList.valueOf(GOLD)
    val seek = SeekBar(this).apply { max = 1000; progressTintList = gold; thumbTintList = gold }
    seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
      override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) { if (user) { touch(); player.time = player.length * p / 1000 } }
      override fun onStartTrackingTouch(s: SeekBar) {}
      override fun onStopTrackingTouch(s: SeekBar) {}
    })
    val options = row()
    options.button(R.drawable.audio, "Audio") { pick("Audio", player.audioTracks, player.audioTrack) { player.setAudioTrack(it) } }
    options.button(R.drawable.subs, "Subtítulos") { pick("Subtítulos", player.spuTracks, player.spuTrack) { player.setSpuTrack(it) } }
    options.button(R.drawable.image, "Imagen") { fill = !fill; player.videoScale = if (fill) MediaPlayer.ScaleType.SURFACE_FILL else MediaPlayer.ScaleType.SURFACE_BEST_FIT }
    options.button(R.drawable.speed, "1×") { player.rate = if (player.rate >= 1.5f) 1f else player.rate + 0.25f; it.text = "${player.rate}×" }
    bottom.addView(time); bottom.addView(seek, LinearLayout.LayoutParams(-1, dp(32))); bottom.addView(options)
    controls.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
    controls.addView(center, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
    controls.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    controls.addView(padlock, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    padlock.visibility = View.GONE

    val root = FrameLayout(this)
    class Level(name: String, side: Int) {
      val value = label("", 12f).apply { gravity = Gravity.CENTER }
      val fillView = View(this@PlayerActivity).apply { background = round(GOLD, 4) }
      val view = LinearLayout(this@PlayerActivity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; visibility = View.GONE }
      val hide = Runnable { view.visibility = View.GONE }
      init {
        val track = FrameLayout(this@PlayerActivity).apply { background = round(0x55FFFFFF, 4) }
        track.addView(fillView, FrameLayout.LayoutParams(-1, 0, Gravity.BOTTOM))
        view.addView(value)
        view.addView(track, LinearLayout.LayoutParams(dp(5), dp(160)).apply { topMargin = dp(8); bottomMargin = dp(8) })
        view.addView(label(name, 11f))
        root.addView(view, FrameLayout.LayoutParams(dp(72), -2, Gravity.CENTER_VERTICAL or side).apply { marginStart = dp(16); marginEnd = dp(16) })
      }
      fun show(level: Float) {
        value.text = "${(level * 100).toInt()}%"
        fillView.layoutParams = fillView.layoutParams.apply { height = (dp(160) * level).toInt() }
        view.visibility = View.VISIBLE
        handler.removeCallbacks(hide); handler.postDelayed(hide, 1200)
      }
    }
    val brightnessBar = Level("Brillo", Gravity.START)
    val volumeBar = Level("Volumen", Gravity.END)
    val audio = getSystemService(AUDIO_SERVICE) as android.media.AudioManager
    val maxVolume = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
    var x = 0f; var y = 0f; var volume = 0; var light = 0.5f; var drag = false
    val gestures = View.OnTouchListener { v, e ->
      when (e.action) {
        MotionEvent.ACTION_DOWN -> {
          x = e.x; y = e.y; drag = false
          volume = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
          light = window.attributes.screenBrightness.let { if (it < 0) 0.5f else it }
        }
        MotionEvent.ACTION_MOVE -> {
          val d = (y - e.y) / v.height
          if (!locked && (drag || Math.abs(y - e.y) > dp(20))) {
            drag = true; controls.visibility = View.GONE
            if (x > v.width / 2) {
              val n = (volume + d * maxVolume).toInt().coerceIn(0, maxVolume)
              audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, n, 0); volumeBar.show(n.toFloat() / maxVolume)
            } else {
              val n = (light + d).coerceIn(0.01f, 1f)
              window.attributes = window.attributes.apply { screenBrightness = n }; brightnessBar.show(n)
            }
          }
        }
        MotionEvent.ACTION_UP -> if (!drag) { if (controls.visibility == View.VISIBLE) controls.visibility = View.GONE else touch() }
      }
      true
    }
    val layer = View(this)
    root.addView(video); root.addView(layer); root.addView(controls)
    layer.setOnTouchListener(gestures); controls.setOnTouchListener(gestures)
    setContentView(root)

    vlc = LibVLC(this)
    player = MediaPlayer(vlc)
    player.attachViews(video, null, true, false)
    file = contentResolver.openFileDescriptor(intent.data!!, "r")
    val media = Media(vlc, file!!.fileDescriptor)
    media.addOption(":start-time=${intent.getLongExtra("from", 0) / 1000}")
    player.media = media
    media.release()
    player.play()
    touch()

    fun clock(ms: Long) = android.text.format.DateUtils.formatElapsedTime(maxOf(0L, ms) / 1000)
    tick = object : Runnable {
      override fun run() {
        if (player.length > 0) seek.progress = (player.time * 1000 / player.length).toInt()
        time.text = clock(player.time) + " / " + clock(player.length)
        play.setCompoundDrawablesWithIntrinsicBounds(if (player.isPlaying) R.drawable.pause else R.drawable.play, 0, 0, 0)
        if (player.isPlaying && SystemClock.uptimeMillis() - shown > 4000) controls.visibility = View.GONE
        handler.postDelayed(this, 500)
      }
    }.also { handler.post(it) }
  }

  private fun pick(title: String, tracks: Array<MediaPlayer.TrackDescription>?, current: Int, set: (Int) -> Unit) = sheet(title) { d ->
    if (tracks == null) item(label("No hay pistas disponibles", 15f))
    tracks?.forEach { t ->
      val on = t.id == current
      item(pill((if (on) "✓  " else "") + t.name, if (on) GOLD else 0x22FFFFFF, if (on) DARK else -1) { set(t.id); d.dismiss() })
    }
  }

  override fun onPause() {
    super.onPause()
    if (player.time > 0) getSharedPreferences("carrete", MODE_PRIVATE).edit().putLong(intent.data.toString(), player.time).apply()
    player.pause()
  }

  override fun onDestroy() {
    tick?.let { handler.removeCallbacks(it) }
    player.stop(); player.detachViews(); player.release(); vlc.release(); file?.close()
    super.onDestroy()
  }
}
