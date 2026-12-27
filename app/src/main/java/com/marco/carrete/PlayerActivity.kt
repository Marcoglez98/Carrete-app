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
    val controls = FrameLayout(this).apply { setBackgroundColor(0x88000000.toInt()) }
    var shown = 0L
    fun touch() { shown = SystemClock.uptimeMillis(); controls.visibility = View.VISIBLE }
    fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER }
    fun LinearLayout.button(t: String, bg: Int = 0x33FFFFFF, fg: Int = -1, f: () -> Unit) =
      addView(pill(t, bg, fg) { touch(); f() }, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8); marginEnd = dp(8) })

    val top = row().apply { setPadding(dp(16), dp(12), dp(16), 0) }
    top.button("←") { finish() }
    top.addView(label(intent.getStringExtra("title") ?: "", 17f), LinearLayout.LayoutParams(0, -2, 1f))
    val center = row()
    center.button("↺ 10") { player.time = maxOf(0L, player.time - 10000) }
    center.button("▶ ❚❚", -1, DARK) { if (player.isPlaying) player.pause() else player.play() }
    center.button("10 ↻") { player.time = player.time + 10000 }
    val bottom = row().apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), 0, dp(24), dp(12)) }
    val time = label("", 12f)
    val seek = SeekBar(this).apply { max = 1000; progressTintList = android.content.res.ColorStateList.valueOf(GOLD); thumbTintList = progressTintList }
    seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
      override fun onProgressChanged(s: SeekBar, p: Int, user: Boolean) { if (user) { touch(); player.time = player.length * p / 1000 } }
      override fun onStartTrackingTouch(s: SeekBar) {}
      override fun onStopTrackingTouch(s: SeekBar) {}
    })
    val options = row()
    options.button("Audio") { pick(player.audioTracks) { player.setAudioTrack(it) } }
    options.button("Subtítulos") { pick(player.spuTracks) { player.setSpuTrack(it) } }
    options.button("Imagen") { fill = !fill; player.videoScale = if (fill) MediaPlayer.ScaleType.SURFACE_FILL else MediaPlayer.ScaleType.SURFACE_BEST_FIT }
    options.button("Velocidad") { player.rate = if (player.rate >= 1.5f) 1f else player.rate + 0.25f; Toast.makeText(this, "${player.rate}×", Toast.LENGTH_SHORT).show() }
    bottom.addView(time); bottom.addView(seek, LinearLayout.LayoutParams(-1, dp(36))); bottom.addView(options)
    controls.addView(top, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
    controls.addView(center, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
    controls.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    val root = FrameLayout(this)
    root.addView(video); root.addView(controls)
    video.setOnClickListener { touch() }
    controls.setOnClickListener { controls.visibility = View.GONE }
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
        if (player.isPlaying && SystemClock.uptimeMillis() - shown > 4000) controls.visibility = View.GONE
        handler.postDelayed(this, 500)
      }
    }.also { handler.post(it) }
  }

  private fun pick(tracks: Array<MediaPlayer.TrackDescription>?, set: (Int) -> Unit) {
    if (tracks == null) return
    AlertDialog.Builder(this).setItems(tracks.map { it.name }.toTypedArray()) { _, i -> set(tracks[i].id) }.show()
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
