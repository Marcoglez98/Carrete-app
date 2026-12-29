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
  private val handler = android.os.Handler(android.os.Looper.getMainLooper())
  private var slide: Runnable? = null
  private var busy = false
  private val tried = mutableSetOf<String>()

  override fun onResume() {
    super.onResume(); load(); draw()
    val missing = files.filter { !prefs.contains("info:" + it.name) && it.name.orEmpty() !in tried }
    if (missing.isNotEmpty() && !prefs.getString("token", "").isNullOrEmpty()) update(missing)
  }

  override fun onPause() { super.onPause(); slide?.let { handler.removeCallbacks(it) } }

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

  private fun hero(f: DocumentFile): View {
    val hero = cover(f, false)
    (hero.getChildAt(0) as? ImageView)?.startAnimation(android.view.animation.ScaleAnimation(1f, 1.12f, 1f, 1.12f, 1, 0.5f, 1, 0.3f).apply { duration = 9000; fillAfter = true })
    hero.addView(shade(), FrameLayout.LayoutParams(-1, dp(200), Gravity.BOTTOM))
    val over = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, dp(16), dp(16)) }
    over.addView(label(title(f), 30f).apply { typeface = android.graphics.Typeface.create("sans-serif-black", 0) })
    over.addView(label(info(f).optString("year"), 13f, 0xFFC9C2CF.toInt()).apply { setPadding(0, dp(4), 0, dp(12)) })
    over.addView(pill("▶  Reproducir", GOLD, DARK) { details(f) })
    hero.addView(over, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    return hero
  }

  private fun shade() = View(this).apply { background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, intArrayOf(0xF0141216.toInt(), 0x00141216)) }

  private fun cover(f: DocumentFile, named: Boolean): FrameLayout {
    val box = FrameLayout(this).apply { background = round(0xFF1F4E5F.toInt()); clipToOutline = true }
    val image = BitmapFactory.decodeFile(poster(f).path)
    if (image != null) box.addView(ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageBitmap(image) }, FrameLayout.LayoutParams(-1, -1))
    if (named) {
      box.addView(shade(), FrameLayout.LayoutParams(-1, dp(72), Gravity.BOTTOM))
      box.addView(label(title(f), 13f).apply {
        maxLines = 2; typeface = android.graphics.Typeface.create("sans-serif-medium", 0); setPadding(dp(8), 0, dp(8), dp(8))
      }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
    }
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
    slide?.let { handler.removeCallbacks(it) }
    val list = files.shuffled()
    if (list.isNotEmpty()) {
      backdrop = BitmapFactory.decodeFile(poster(list[0]).path)
      val stage = FrameLayout(this)
      stage.addView(hero(list[0]))
      page.addView(stage, LinearLayout.LayoutParams(-1, dp(440)).apply { topMargin = dp(14) })
      var i = 0
      if (list.size > 1) slide = object : Runnable {
        override fun run() {
          i = (i + 1) % list.size
          val next = hero(list[i]).apply { alpha = 0f }
          stage.addView(next)
          next.animate().alpha(1f).setDuration(1400).withEndAction { while (stage.childCount > 1) stage.removeViewAt(0) }
          handler.postDelayed(this, 7000)
        }
      }.also { handler.postDelayed(it, 7000) }
    }
    if (files.isEmpty()) page.addView(pill("Elegir carpeta", GOLD, DARK) { pickFolder() })
    val width = (resources.displayMetrics.widthPixels - dp(52)) / 3
    files.chunked(3).forEach { group ->
      val row = LinearLayout(this)
      group.forEach { f ->
        row.addView(cover(f, true), LinearLayout.LayoutParams(width, width * 3 / 2).apply { rightMargin = dp(10); topMargin = dp(14) })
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
    sheet(title(f)) { d ->
      item(label(data.optString("year"), 13f, 0xFFC9C2CF.toInt()))
      item(label(data.optString("overview"), 15f, 0xFFE8E3EC.toInt()).apply { setLineSpacing(0f, 1.25f) })
      item(pill(if (saved > 5000) "▶  Continuar" else "▶  Reproducir", GOLD, DARK) { d.dismiss(); play(f, saved) })
      if (saved > 5000) item(pill("↺  Empezar de nuevo") { d.dismiss(); play(f, 0) })
    }
  }

  private fun play(f: DocumentFile, from: Long) =
    startActivity(Intent(this, PlayerActivity::class.java).setData(f.uri).putExtra("from", from).putExtra("title", title(f)))

  private fun pickFolder() = startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 1)

  private fun settings() = sheet("Ajustes") { d ->
    item(label("INFORMACIÓN DE PELÍCULAS · TMDB", 11f, 0xFFC9C2CF.toInt()).apply { letterSpacing = 0.12f })
    val input = EditText(context).apply {
      hint = "Pega tu token de lectura"; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
      setText(prefs.getString("token", "")); setTextColor(-1); setHintTextColor(0xFF8A8492.toInt()); textSize = 15f
      background = round(0xFF2A2730.toInt(), 14); setPadding(dp(16), dp(14), dp(16), dp(14))
    }
    fun save() = prefs.edit().putString("token", input.text.toString().trim()).apply()
    item(input)
    item(pill("Guardar y actualizar carátulas", GOLD, DARK) { save(); d.dismiss(); update() })
    item(label("BIBLIOTECA", 11f, 0xFFC9C2CF.toInt()).apply { letterSpacing = 0.12f; setPadding(0, dp(14), 0, 0) })
    item(pill("Cambiar carpeta") { save(); d.dismiss(); pickFolder() })
    item(label("Aplicación realizada por Marco Gonzalez", 12f, 0xFF8A8492.toInt()).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) })
  }

  private fun read(url: String): ByteArray {
    val c = URL(url).openConnection() as HttpURLConnection
    c.setRequestProperty("Authorization", "Bearer " + prefs.getString("token", ""))
    c.connectTimeout = 10000; c.readTimeout = 10000
    return c.inputStream.use { it.readBytes() }
  }

  private fun update(list: List<DocumentFile> = files) {
    if (busy) return
    busy = true
    Toast.makeText(this, "Buscando carátulas…", Toast.LENGTH_SHORT).show()
    list.forEach { tried.add(it.name.orEmpty()) }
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
      runOnUiThread { busy = false; Toast.makeText(this, "Encontradas: $found. Con error: $failed", Toast.LENGTH_LONG).show(); draw() }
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
