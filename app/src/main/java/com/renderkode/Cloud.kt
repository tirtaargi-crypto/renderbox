package com.renderkode

import android.content.Context
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Render main.py di GitHub Actions: unggah zip, pantau, unduh MP4. */
object Cloud {
  fun zipOf(code: String): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { it.putNextEntry(ZipEntry("main.py")); it.write(code.toByteArray()); it.closeEntry() }
    return out.toByteArray()
  }

  private fun open(url: String, token: String?, method: String, body: JSONObject?): HttpURLConnection {
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = method; c.connectTimeout = 30_000; c.readTimeout = 120_000
    if (token != null) {
      c.instanceFollowRedirects = false
      c.setRequestProperty("Authorization", "Bearer $token")
      c.setRequestProperty("Accept", "application/vnd.github+json")
    }
    if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toString().toByteArray()) } }
    return c
  }

  private fun json(url: String, token: String, method: String = "GET", body: JSONObject? = null): JSONObject {
    val c = open(url, token, method, body)
    val code = c.responseCode
    if (code !in 200..299) error("GitHub menolak ($code). Cek repo, token, dan izinnya")
    return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
  }

  fun render(c: Context, repo: String, token: String, zip: ByteArray, alive: () -> Boolean, progress: (String, Int) -> Unit): File {
    require(zip.size < 50_000_000) { "zip maksimal 50 MB" }
    val api = "https://api.github.com/repos/$repo"
    // pastikan workflow ada sebelum mengunggah
    json("$api/actions/workflows/render.yml", token)
    progress("Mengunggah project", 3)
    val path = "$api/contents/render/job_${System.currentTimeMillis()}.zip"
    val put = json(path, token, "PUT", JSONObject().put("message", "Render dari app")
      .put("content", Base64.encodeToString(zip, Base64.NO_WRAP)))
    val sha = put.getJSONObject("commit").getString("sha")
    val file = put.getJSONObject("content").getString("sha")
    try {
      var id = 0L
      val deadline = System.currentTimeMillis() + 3_600_000
      while (true) {
        check(alive()) { "Dibatalkan" }
        check(System.currentTimeMillis() < deadline) { "Render lebih dari 1 jam" }
        val runs = json("$api/actions/workflows/render.yml/runs?head_sha=$sha", token).getJSONArray("workflow_runs")
        if (runs.length() == 0) progress("Menunggu antrean GitHub", 5)
        else {
          val run = runs.getJSONObject(0)
          id = run.getLong("id")
          if (run.getString("status") == "completed") {
            check(run.getString("conclusion") == "success") { "main.py gagal di GitHub, buka tab Actions untuk log" }
            break
          }
          val jobs = json("$api/actions/runs/$id/jobs", token).getJSONArray("jobs")
          val steps = if (jobs.length() > 0) jobs.getJSONObject(0).optJSONArray("steps") else null
          if (steps != null && steps.length() > 0) {
            val done = (0 until steps.length()).count { steps.getJSONObject(it).getString("status") == "completed" }
            progress("Merender di GitHub", 10 + done * 80 / steps.length())
          }
        }
        Thread.sleep(8000)
      }
      progress("Mengunduh video", 92)
      val list = json("$api/actions/runs/$id/artifacts", token).getJSONArray("artifacts")
      check(list.length() > 0) { "Video tidak ditemukan" }
      val first = open(list.getJSONObject(0).getString("archive_download_url"), token, "GET", null)
      // tautan unduhan dibuka tanpa token
      val stream = first.getHeaderField("Location")?.let { open(it, null, "GET", null).inputStream } ?: first.inputStream
      return extract(c, stream)
    } finally {
      runCatching { json(path, token, "DELETE", JSONObject().put("message", "Bersihkan [skip ci]").put("sha", file)) }
    }
  }

  private fun extract(c: Context, input: InputStream): File {
    val out = File(c.cacheDir, "cloud.mp4")
    var found = false
    ZipInputStream(input).use { z ->
      while (true) {
        val e = z.nextEntry ?: break
        if (e.name.endsWith(".mp4") && (!found || e.name == "video.mp4")) {
          out.outputStream().use { z.copyTo(it) }
          found = true
        }
      }
    }
    check(found) { "Hasil tidak berisi MP4" }
    return out
  }
}
