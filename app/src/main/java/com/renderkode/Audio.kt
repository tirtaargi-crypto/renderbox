package com.renderkode

import android.content.Context
import android.media.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Gabungkan audio (mp3, m4a, wav, ogg, flac) ke video: diulang bila pendek, fade out 1 detik. */
object Audio {
  var picked: File? = null
  private val EXT = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac", "opus")
  private val NAMES = setOf("audio", "music", "bgm")

  private fun source(c: Context) = picked ?: Project.dir(c).walkTopDown().firstOrNull {
    it.extension.lowercase() in EXT && it.nameWithoutExtension.lowercase() in NAMES
  }

  /** Panjang audio pilihan, dipakai untuk durasi otomatis. */
  fun seconds(): Int? = picked?.let { f ->
    val m = MediaMetadataRetriever()
    try {
      m.setDataSource(f.path)
      m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { ((it + 999) / 1000).toInt() }
    } catch (e: Exception) { null } finally { m.release() }
  }

  private class Pcm(val data: ByteArray, val rate: Int, val channels: Int)

  private fun decode(src: File, maxUs: Long): Pcm {
    val ex = MediaExtractor().apply { setDataSource(src.path) }
    val t = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("audio/") }
    ex.selectTrack(t)
    var fmt = ex.getTrackFormat(t)
    val dec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
    dec.configure(fmt, null, null, 0); dec.start()
    val out = ByteArrayOutputStream()
    val info = MediaCodec.BufferInfo()
    var fed = false
    while (true) {
      if (!fed) {
        val i = dec.dequeueInputBuffer(10_000)
        if (i >= 0) {
          val n = ex.readSampleData(dec.getInputBuffer(i)!!, 0)
          if (n < 0) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true }
          else { dec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
        }
      }
      val o = dec.dequeueOutputBuffer(info, 10_000)
      if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) fmt = dec.outputFormat
      if (o < 0) continue
      val bytes = ByteArray(info.size)
      dec.getOutputBuffer(o)!!.apply { position(info.offset); get(bytes) }
      out.write(bytes); dec.releaseOutputBuffer(o, false)
      val limit = maxUs * fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) / 1_000_000 * fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) * 2
      if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0 || out.size() >= limit) break
    }
    dec.stop(); dec.release(); ex.release()
    return Pcm(out.toByteArray(), fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE), fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
  }

  /** Kembalikan file asli kalau tidak ada audio. */
  fun apply(c: Context, video: File): File {
    val src = source(c) ?: return video
    val vx = MediaExtractor().apply { setDataSource(video.path) }
    val vt = (0 until vx.trackCount).first { vx.getTrackFormat(it).getString(MediaFormat.KEY_MIME)!!.startsWith("video/") }
    vx.selectTrack(vt)
    val vf = vx.getTrackFormat(vt)
    val duration = vf.getLong(MediaFormat.KEY_DURATION)
    val pcm = decode(src, duration + 1_000_000)  // dilebihkan supaya ketahuan kalau audio dipotong
    require(pcm.channels <= 2 && pcm.rate <= 48000) { "audio harus mono/stereo, maks 48 kHz" }
    val step = pcm.channels * 2
    val available = pcm.data.size / step
    require(available > 0) { "audio kosong" }
    val total = duration * pcm.rate / 1_000_000
    // fade out hanya kalau audio dipotong atau diulang, supaya dialog terakhir tidak ikut mengecil
    val fade = kotlin.math.abs(available - total) > pcm.rate / 2
    val input = ByteBuffer.wrap(pcm.data).order(ByteOrder.LITTLE_ENDIAN)

    val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, pcm.rate, pcm.channels).apply {
      setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
      setInteger(MediaFormat.KEY_BIT_RATE, 96_000 * pcm.channels)
    }
    val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
    enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE); enc.start()
    val result = File(c.cacheDir, "with_audio.mp4")
    val mux = MediaMuxer(result.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    var at = -1
    var vtrack = -1
    var pos = 0L
    var fed = false
    val info = MediaCodec.BufferInfo()
    while (true) {
      if (!fed) {
        val i = enc.dequeueInputBuffer(10_000)
        if (i >= 0) {
          val buf = enc.getInputBuffer(i)!!
          buf.clear(); buf.order(ByteOrder.nativeOrder())
          val n = minOf((buf.capacity() / step).toLong(), total - pos).toInt()
          for (f in 0 until n) {
            val gain = if (fade) minOf(1f, (total - pos - f).toFloat() / pcm.rate) else 1f
            val base = ((pos + f) % available).toInt() * step
            for (ch in 0 until pcm.channels) buf.putShort((input.getShort(base + ch * 2) * gain).toInt().toShort())
          }
          val pts = pos * 1_000_000 / pcm.rate
          fed = n == 0
          enc.queueInputBuffer(i, 0, n * step, pts, if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
          pos += n
        }
      }
      val o = enc.dequeueOutputBuffer(info, 10_000)
      if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        at = mux.addTrack(enc.outputFormat); vtrack = mux.addTrack(vf); mux.start()
      }
      if (o < 0) continue
      if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) mux.writeSampleData(at, enc.getOutputBuffer(o)!!, info)
      enc.releaseOutputBuffer(o, false)
      if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
    }
    enc.stop(); enc.release()
    val buf = ByteBuffer.allocate(8 shl 20)
    while (true) {
      val n = vx.readSampleData(buf, 0)
      if (n < 0) break
      val key = if (vx.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
      info.set(0, n, vx.sampleTime, key)
      mux.writeSampleData(vtrack, buf, info)
      vx.advance()
    }
    vx.release(); mux.stop(); mux.release()
    return result
  }
}
