package com.marco.carrete

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {
  private val prefs by lazy { getSharedPreferences("carrete", MODE_PRIVATE) }
  private var files = listOf<DocumentFile>()
  private lateinit var grid: GridView

  override fun onCreate(state: Bundle?) {
    super.onCreate(state)
    val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; fitsSystemWindows = true }
    fun button(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }
    root.addView(button("Elegir carpeta") { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1) })
    root.addView(button("¿Qué veo hoy?") { files.randomOrNull()?.let { open(it) } })
    grid = GridView(this).apply { numColumns = 3; horizontalSpacing = 12; verticalSpacing = 12 }
    root.addView(grid, LinearLayout.LayoutParams(-1, 0, 1f))
    root.addView(TextView(this).apply { text = "Aplicación realizada por Marco Gonzalez"; gravity = Gravity.CENTER; setPadding(8, 16, 8, 16) })
    setContentView(root)
    load()
  }

  override fun onActivityResult(code: Int, result: Int, data: Intent?) {
    val uri = data?.data ?: return
    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    prefs.edit().putString("folder", uri.toString()).apply()
    load()
  }

  private fun clean(n: String) = n.substringBeforeLast('.').replace(Regex("[._]+"), " ")
    .replace(Regex("(?i)\\b(2160p|1080p|720p|480p|web-?dl|webrip|bluray|brrip|hdrip|x26[45]|latino)\\b.*"), "").trim()

  private fun load() {
    val folder = prefs.getString("folder", null) ?: return
    val ext = setOf("mp4", "mkv", "avi", "mov", "webm", "wmv", "flv", "m4v", "ts", "3gp", "mpg", "mp3", "m4a", "flac", "wav", "ogg", "aac", "opus", "wma")
    files = DocumentFile.fromTreeUri(this, Uri.parse(folder))?.listFiles().orEmpty()
      .filter { it.isFile && it.name.orEmpty().substringAfterLast('.').lowercase() in ext }
      .sortedBy { clean(it.name.orEmpty()).lowercase() }
    grid.adapter = object : ArrayAdapter<DocumentFile>(this, 0, files) {
      override fun getView(i: Int, old: View?, parent: ViewGroup) = (old as? TextView ?: TextView(context).apply {
        height = 420; gravity = Gravity.BOTTOM; setPadding(16, 16, 16, 16); setBackgroundColor(0xFF1F4E5F.toInt()); setTextColor(-1)
      }).apply { text = clean(files[i].name.orEmpty()) }
    }
    grid.setOnItemClickListener { _, _, i, _ -> open(files[i]) }
  }

  private fun open(f: DocumentFile) {
    val key = f.uri.toString()
    fun play(from: Long) = startActivity(Intent(this, PlayerActivity::class.java).setData(f.uri).putExtra("from", from))
    val saved = prefs.getLong(key, 0)
    if (saved < 5000) play(0) else AlertDialog.Builder(this).setTitle(clean(f.name.orEmpty()))
      .setPositiveButton("Continuar") { _, _ -> play(saved) }
      .setNegativeButton("Empezar de nuevo") { _, _ -> play(0) }.show()
  }
}
