package com.marco.carrete

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.ParcelFileDescriptor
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
  private var position = 0L
  private var fill = false

  override fun onCreate(state: Bundle?) {
    super.onCreate(state)
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    val video = VLCVideoLayout(this)
    val bar = LinearLayout(this).apply { gravity = Gravity.CENTER }
    fun button(t: String, f: () -> Unit) = bar.addView(Button(this).apply { text = t; setOnClickListener { f() } })
    button("-10 s") { player.time = maxOf(0L, player.time - 10000) }
    button("Play/Pausa") { if (player.isPlaying) player.pause() else player.play() }
    button("+10 s") { player.time = player.time + 10000 }
    button("Audio") { pick(player.audioTracks) { player.setAudioTrack(it) } }
    button("Subtítulos") { pick(player.spuTracks) { player.setSpuTrack(it) } }
    button("Imagen") { fill = !fill; player.videoScale = if (fill) MediaPlayer.ScaleType.SURFACE_FILL else MediaPlayer.ScaleType.SURFACE_BEST_FIT }
    val root = FrameLayout(this)
    root.addView(video)
    root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    video.setOnClickListener { bar.visibility = if (bar.visibility == View.VISIBLE) View.GONE else View.VISIBLE }
    setContentView(root)
    vlc = LibVLC(this)
    player = MediaPlayer(vlc)
    player.attachViews(video, null, true, false)
    position = intent.getLongExtra("from", 0)
    file = contentResolver.openFileDescriptor(intent.data!!, "r")
    val media = Media(vlc, file!!.fileDescriptor)
    media.addOption(":start-time=${position / 1000}")
    player.media = media
    media.release()
    player.play()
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
    player.stop(); player.detachViews(); player.release(); vlc.release(); file?.close()
    super.onDestroy()
  }
}
