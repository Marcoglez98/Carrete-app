package com.marco.carrete

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.*
import android.widget.*
import androidx.documentfile.provider.DocumentFile
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : Activity() {
  private val prefs by lazy { getSharedPreferences("carrete", MODE_PRIVATE) }
  private var files = listOf<DocumentFile>()

  override fun onCreate(state: Bundle?) { super.onCreate(state); load(); checkUpdate() }
  override fun onResume() { super.onResume(); draw() }

  override fun onActivityResult(code: Int, result: Int, data: Intent?) {
    val uri = data?.data ?: return
    contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    prefs.edit().putString("folder", uri.toString()).apply()
    load(); draw()
  }

  private fun clean(n: String) = n.substringBeforeLast('.')
    .replace(Regex("(?i)\\d+([.,]\\d+)?\\s?[gm]b\\b"), "")
    .replace(Regex("[._\\[\\]()-]+"), " ")
    .replace(Regex("(?i)\\b(hd|full ?hd|4k|2160p|1080p|720p|480p|web ?dl|webrip|bluray|brrip|hdrip|x26[45]|latino|dual)\\b.*"), "")
    .trim()

  private fun load() {
    val folder = prefs.getString("folder", null) ?: return
    val ext = setOf("mp4", "mkv", "avi", "mov", "webm", "wmv", "flv", "m4v", "ts", "3gp", "mpg", "mp3", "m4a", "flac", "wav", "ogg", "aac", "opus", "wma")
    files = DocumentFile.fromTreeUri(this, Uri.parse(folder))?.listFiles().orEmpty()
      .filter { it.isFile && it.name.orEmpty().substringAfterLast('.').lowercase() in ext }
      .sortedBy { clean(it.name.orEmpty()).lowercase() }
  }

  private fun info(f: DocumentFile) = JSONObject(prefs.getString("info:" + f.name, "{}")!!)
  private fun title(f: DocumentFile) = info(f).optString("title").ifEmpty { clean(f.name.orEmpty()) }
  private fun poster(f: DocumentFile) = File(filesDir, "${f.name.hashCode()}.jpg")

  private fun cover(f: DocumentFile): View {
    val box = FrameLayout(this).apply { background = round(0xFF1F4E5F.toInt()); clipToOutline = true }
    val image = BitmapFactory.decodeFile(poster(f).path)
    if (image != null) box.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(image) }, FrameLayout.LayoutParams(-1, -1))
    else box.addView(label(title(f), 14f).apply { setPadding(dp(10), dp(10), dp(10), dp(10)) }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    box.setOnClickListener { details(f) }
    return box
  }

  private fun draw() {
    val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(24)) }
    val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    top.addView(label("Carrete", 30f, GOLD), LinearLayout.LayoutParams(0, -2, 1f))
    top.addView(pill("Ajustes") { settings() })
    page.addView(top)
    var backdrop: Bitmap? = null
    files.randomOrNull()?.let { f ->
      backdrop = BitmapFactory.decodeFile(poster(f).path)
      val hero = cover(f).apply { alpha = 0f; animate().alpha(1f).duration = 700 }
      page.addView(hero, LinearLayout.LayoutParams(-1, dp(380)).apply { topMargin = dp(14) })
      page.addView(label(title(f), 24f).apply { setPadding(0, dp(12), 0, dp(10)) })
      page.addView(pill("▶  Reproducir", GOLD, DARK) { details(f) })
    }
    if (files.isEmpty()) page.addView(pill("Elegir carpeta", GOLD, DARK) { pickFolder() })
    val width = (resources.displayMetrics.widthPixels - dp(52)) / 3
    files.chunked(3).forEach { group ->
      val row = LinearLayout(this)
      group.forEach { f ->
        val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cell.addView(cover(f), LinearLayout.LayoutParams(width, width * 3 / 2))
        cell.addView(label(title(f), 12f).apply { maxLines = 2 })
        row.addView(cell, LinearLayout.LayoutParams(width, -2).apply { rightMargin = dp(10); topMargin = dp(16) })
      }
      page.addView(row)
    }
    page.addView(label("Aplicación realizada por Marco Gonzalez", 12f, 0xFFC9C2CF.toInt()).apply { gravity = Gravity.CENTER; setPadding(0, dp(32), 0, 0) })
    val scroll = ScrollView(this).apply { addView(page); fitsSystemWindows = true }
    val root = FrameLayout(this).apply { setBackgroundColor(DARK) }
    backdrop?.let { b ->
      root.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0.35f; setImageBitmap(Bitmap.createScaledBitmap(b, 12, 18, true)) })
    }
    root.addView(scroll)
    setContentView(root)
  }

  private fun details(f: DocumentFile) {
    val data = info(f)
    val saved = prefs.getLong(f.uri.toString(), 0)
    val d = AlertDialog.Builder(this).setTitle(title(f))
      .setMessage(listOf(data.optString("year"), data.optString("overview")).filter { it.isNotEmpty() }.joinToString("\n\n"))
      .setPositiveButton(if (saved > 5000) "Continuar" else "Reproducir") { _, _ -> play(f, saved) }
    if (saved > 5000) d.setNegativeButton("Empezar de nuevo") { _, _ -> play(f, 0) }
    d.show()
  }

  private fun play(f: DocumentFile, from: Long) =
    startActivity(Intent(this, PlayerActivity::class.java).setData(f.uri).putExtra("from", from).putExtra("title", title(f)))

  private fun pickFolder() = startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1)

  private fun settings() {
    val input = EditText(this).apply { hint = "Token de lectura de TMDB"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; setText(prefs.getString("token", "")) }
    fun save() = prefs.edit().putString("token", input.text.toString().trim()).apply()
    AlertDialog.Builder(this).setTitle("Ajustes").setView(input)
      .setPositiveButton("Guardar y actualizar") { _, _ -> save(); update() }
      .setNeutralButton("Elegir carpeta") { _, _ -> save(); pickFolder() }.show()
  }

  private fun read(url: String): ByteArray {
    val c = URL(url).openConnection() as HttpURLConnection
    c.setRequestProperty("Authorization", "Bearer " + prefs.getString("token", ""))
    c.connectTimeout = 10000; c.readTimeout = 10000
    return c.inputStream.use { it.readBytes() }
  }

  private fun update() {
    Toast.makeText(this, "Buscando carátulas…", Toast.LENGTH_SHORT).show()
    val list = files
    Thread {
      var found = 0; var failed = 0
      list.forEach { f ->
        try {
          var name = clean(f.name.orEmpty())
          val year = Regex("\\s(19|20)\\d{2}$").find(name)?.value?.trim()
          if (year != null) name = name.removeSuffix(year).trim()
          val url = "https://api.themoviedb.org/3/search/movie?language=es-MX&query=" + URLEncoder.encode(name, "UTF-8") + (year?.let { "&year=$it" } ?: "")
          val m = JSONObject(String(read(url))).getJSONArray("results").optJSONObject(0)
          if (m != null) {
            val data = JSONObject().put("title", m.optString("title")).put("overview", m.optString("overview")).put("year", m.optString("release_date").take(4))
            prefs.edit().putString("info:" + f.name, data.toString()).apply()
            if (!m.isNull("poster_path")) poster(f).writeBytes(URL("https://image.tmdb.org/t/p/w500" + m.getString("poster_path")).readBytes())
            found++
          }
        } catch (e: Exception) { failed++ }
      }
      runOnUiThread { Toast.makeText(this, "Encontradas: $found. Con error: $failed", Toast.LENGTH_LONG).show(); draw() }
    }.start()
  }

  private fun checkUpdate() = Thread {
    try {
      val j = JSONObject(URL("https://api.github.com/repos/Marcoglez98/Carrete-app/releases/latest").readText())
      val latest = j.getString("tag_name").removePrefix("v").toInt()
      val mine = packageManager.getPackageInfo(packageName, 0).versionName!!.toInt()
      val url = j.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")
      if (latest > mine) runOnUiThread {
        AlertDialog.Builder(this).setTitle("Hay una actualización").setPositiveButton("Actualizar") { _, _ -> install(url) }.setNegativeButton("Después", null).show()
      }
    } catch (e: Exception) { }
  }.start()

  private fun install(url: String) {
    val dm = getSystemService(DOWNLOAD_SERVICE) as android.app.DownloadManager
    val id = dm.enqueue(android.app.DownloadManager.Request(Uri.parse(url)).setTitle("Carrete")
      .setDestinationInExternalFilesDir(this, null, "carrete-${System.currentTimeMillis()}.apk"))
    Toast.makeText(this, "Descargando…", Toast.LENGTH_LONG).show()
    Thread {
      while (true) {
        Thread.sleep(1000)
        val status = dm.query(android.app.DownloadManager.Query().setFilterById(id)).use { if (it.moveToFirst()) it.getInt(it.getColumnIndexOrThrow("status")) else 16 }
        if (status == 16) return@Thread
        if (status == 8) break
      }
      runOnUiThread { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(dm.getUriForDownloadedFile(id), "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
    }.start()
  }
}
