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

/** Render di GitHub Actions: unggah job, pantau, unduh MP4. */
object Cloud {
  /** Bungkus folder kerja + perender jadi satu zip job. */
  fun pack(c: Context, type: String, entry: String, out: Output, seconds: Int, auto: Boolean): ByteArray {
    val root = Project.dir(c)
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { z ->
      fun add(name: String, input: InputStream) {
        z.putNextEntry(ZipEntry(name)); input.use { it.copyTo(z) }; z.closeEntry()
      }
      add("render.py", c.assets.open("cloud/render.py"))
      add("clock.js", c.assets.open("cloud/clock.js"))
      if (type == "blender") add("blender.py", c.assets.open("cloud/blender.py"))
      add("job.json", JSONObject().put("type", type).put("entry", entry).put("width", out.width)
        .put("height", out.height).put("fps", out.fps).put("seconds", seconds).put("auto", auto).put("epoch", System.currentTimeMillis()).toString().byteInputStream())
      root.walkTopDown().filter { it.isFile }.forEach {
        add("work/" + it.relativeTo(root).invariantSeparatorsPath, it.inputStream())
      }
      // aset bawaan APK yang dipakai halaman
      val source = root.walkTopDown()
        .filter { it.isFile && it.extension in setOf("html", "js", "mjs") && it.length() < 2_000_000 }
        .joinToString("\n") { it.readText() }
      if ("assets/remotion.js" in source) add("assets/remotion.js", c.assets.open("remotion.js"))
      if ("assets/three/" in source) listOf("three.module.js", "three.core.js").forEach {
        add("assets/three/$it", c.assets.open("three/$it"))
      }
    }
    return bytes.toByteArray()
  }

  /** Client ID OAuth App (bukan rahasia). Kosong = minta token manual. */
  const val CLIENT_ID = ""

  class Login(val code: String, val url: String, val device: String, val interval: Int, val expires: Int)

  private fun form(url: String, vararg fields: Pair<String, String>): JSONObject {
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 30_000; c.readTimeout = 30_000
    c.setRequestProperty("Accept", "application/json")
    val data = fields.joinToString("&") { it.first + "=" + java.net.URLEncoder.encode(it.second, "UTF-8") }
    c.outputStream.use { it.write(data.toByteArray()) }
    if (c.responseCode !in 200..299) error("GitHub menolak (${c.responseCode}). Cek Client ID")
    return JSONObject(c.inputStream.bufferedReader().use { it.readText() })
  }

  fun startLogin(): Login {
    val r = form("https://github.com/login/device/code", "client_id" to CLIENT_ID, "scope" to "repo workflow")
    if (r.has("error")) error("Aktifkan Device Flow di OAuth App (${r.getString("error")})")
    return Login(r.getString("user_code"), r.getString("verification_uri"), r.getString("device_code"),
      r.optInt("interval", 5), r.optInt("expires_in", 900))
  }

  /** Tunggu user menyetujui di browser, kembalikan token. */
  fun waitLogin(login: Login, alive: () -> Boolean): String {
    var wait = login.interval
    val deadline = System.currentTimeMillis() + login.expires * 1000L
    while (System.currentTimeMillis() < deadline) {
      Thread.sleep(wait * 1000L)
      check(alive()) { "Login dibatalkan" }
      // jaringan bisa putus sebentar saat pindah ke browser, coba lagi
      val r = runCatching {
        form("https://github.com/login/oauth/access_token", "client_id" to CLIENT_ID,
          "device_code" to login.device, "grant_type" to "urn:ietf:params:oauth:grant-type:device_code")
      }.getOrNull() ?: continue
      if (r.has("access_token")) return r.getString("access_token")
      when (r.optString("error")) {
        "authorization_pending" -> {}
        "slow_down" -> wait += 5
        else -> error("Login ditolak atau kedaluwarsa")
      }
    }
    error("Kode kedaluwarsa, coba lagi")
  }

  /** Cukup token: repo render privat dibuat otomatis. Kembalikan "pemilik/nama". */
  fun setup(token: String): String {
    val user = json("https://api.github.com/user", token).getString("login")
    val repo = "$user/renderbox"
    val check = open("https://api.github.com/repos/$repo", token, "GET", null)
    when (check.responseCode) {
      200 -> {}
      404 -> json("https://api.github.com/user/repos", token, "POST",
        JSONObject().put("name", "renderbox").put("private", true).put("auto_init", true))
      else -> error("GitHub menolak (${check.responseCode}). Cek token")
    }
    return repo
  }

  /** Pasang atau perbarui workflow render di repo, cukup sekali. */
  private fun install(c: Context, api: String, token: String) {
    val url = "$api/contents/.github/workflows/render.yml"
    val wanted = c.assets.open("cloud/render.yml").use { it.readBytes() }
    val get = open(url, token, "GET", null)
    val body = JSONObject().put("message", "Pasang workflow RenderKode")
      .put("content", Base64.encodeToString(wanted, Base64.NO_WRAP))
    when (get.responseCode) {
      200 -> {
        val old = JSONObject(get.inputStream.bufferedReader().use { it.readText() })
        if (Base64.decode(old.getString("content"), Base64.DEFAULT).contentEquals(wanted)) return
        body.put("sha", old.getString("sha"))
      }
      404 -> {}
      else -> error("GitHub menolak (${get.responseCode}). Cek nama repo dan token")
    }
    val put = open(url, token, "PUT", body)
    if (put.responseCode !in 200..299)
      error("Gagal pasang workflow (${put.responseCode}). Token butuh izin Contents dan Workflows (classic: repo + workflow)")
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

  /** Ulangi permintaan baca saat koneksi HP putus sebentar; render di GitHub tetap jalan. */
  private fun <T> retry(alive: () -> Boolean, waiting: () -> Unit, block: () -> T): T {
    var tries = 0
    while (true) {
      try { return block() }
      catch (e: java.io.IOException) {
        if (++tries > 60) throw e
        waiting(); Thread.sleep(10_000)
        check(alive()) { "Dibatalkan" }
      }
    }
  }

  fun render(c: Context, repo: String, token: String, zip: ByteArray, alive: () -> Boolean, progress: (String, Int) -> Unit): File {
    require(zip.size < 50_000_000) { "zip maksimal 50 MB" }
    val api = "https://api.github.com/repos/$repo"
    progress("Menyiapkan repo", 1)
    install(c, api, token)
    progress("Mengunggah project", 3)
    val path = "$api/contents/render/job_${System.currentTimeMillis()}.zip"
    val put = json(path, token, "PUT", JSONObject().put("message", "Render dari app")
      .put("content", Base64.encodeToString(zip, Base64.NO_WRAP)))
    val sha = put.getJSONObject("commit").getString("sha")
    val file = put.getJSONObject("content").getString("sha")
    var id = 0L
    var finished = false
    var percent = 5
    var reruns = 0
    val offline = { progress("Koneksi putus, menyambung lagi", percent) }
    try {
      val start = System.currentTimeMillis()
      val deadline = start + 8 * 3_600_000
      while (true) {
        check(alive()) { "Dibatalkan" }
        check(System.currentTimeMillis() < deadline) { "Render lebih dari 8 jam" }
        val runs = retry(alive, offline) { json("$api/actions/workflows/render.yml/runs?head_sha=$sha", token) }
          .getJSONArray("workflow_runs")
        if (runs.length() == 0) {
          check(System.currentTimeMillis() - start < 300_000) { "Render tidak jalan. Aktifkan Actions di repo (tab Actions)" }
          progress("Menunggu antrean GitHub", percent)
        } else {
          val run = runs.getJSONObject(0)
          id = run.getLong("id")
          if (run.getString("status") == "completed") {
            if (run.getString("conclusion") in listOf("failure", "timed_out") && reruns < 2 &&
              open("$api/actions/runs/$id/rerun-failed-jobs", token, "POST", JSONObject()).responseCode == 201) {
              reruns++
              progress("Mengulang bagian yang gagal ($reruns)", percent)
              Thread.sleep(20_000)
              continue
            }
            finished = true
            if (run.getString("conclusion") != "success") {
              Diagnosa.actionsUrl = "https://github.com/$repo/actions/runs/$id"
              runCatching { errorLog(api, id, token) }
              error("Render gagal di GitHub (${run.getString("conclusion")})")
            }
            break
          }
          val jobs = retry(alive, offline) { json("$api/actions/runs/$id/jobs?per_page=100", token) }.getJSONArray("jobs")
          val parts = (0 until jobs.length()).map { jobs.getJSONObject(it) }.filter { it.getString("name").startsWith("render") }
          val done = parts.count { it.getString("status") == "completed" }
          if (parts.size > 1) {
            percent = 10 + done * 80 / parts.size
            progress("Merender, $done dari ${parts.size} bagian selesai", percent)
          } else {
            val steps = parts.firstOrNull()?.optJSONArray("steps")
            if (steps != null && steps.length() > 0) {
              val n = (0 until steps.length()).count { steps.getJSONObject(it).getString("status") == "completed" }
              percent = 10 + n * 80 / steps.length()
            }
            progress("Merender di GitHub", percent)
          }
        }
        Thread.sleep(8000)
      }
      progress("Mengunduh video", 92)
      return retry(alive, offline) {
        val list = json("$api/actions/runs/$id/artifacts?per_page=100", token).getJSONArray("artifacts")
        val video = (0 until list.length()).map { list.getJSONObject(it) }.firstOrNull { it.getString("name") == "hasil-video" }
          ?: error("Video tidak ditemukan")
        val first = open(video.getString("archive_download_url"), token, "GET", null)
        // tautan unduhan dibuka tanpa token
        val stream = first.getHeaderField("Location")?.let { open(it, null, "GET", null).inputStream } ?: first.inputStream
        extract(c, stream)
      }
    } finally {
      // dibatalkan: hentikan juga job di GitHub supaya menit Actions tidak terbuang
      if (!alive() && id != 0L && !finished) runCatching { open("$api/actions/runs/$id/cancel", token, "POST", JSONObject()).responseCode }
      runCatching { json(path, token, "DELETE", JSONObject().put("message", "Bersihkan [skip ci]").put("sha", file)) }
    }
  }

  /** Ambil baris akhir log job yang gagal untuk catatan. */
  private fun errorLog(api: String, run: Long, token: String) {
    val jobs = json("$api/actions/runs/$run/jobs?per_page=100", token).getJSONArray("jobs")
    val all = (0 until jobs.length()).map { jobs.getJSONObject(it) }
    val bad = all.firstOrNull { it.optString("conclusion") == "failure" } ?: all.first()
    val first = open("$api/actions/jobs/${bad.getLong("id")}/logs", token, "GET", null)
    val stream = first.getHeaderField("Location")?.let { open(it, null, "GET", null).inputStream } ?: first.inputStream
    val lines = stream.bufferedReader().use { it.readLines() }.map { it.substringAfter("Z ") }
    val end = lines.indexOfLast { "##[error]" in it }.let { if (it < 0) lines.size else it + 1 }
    lines.subList(maxOf(0, end - 25), end).forEach { Diagnosa.add(it) }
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
