package com.renderkode

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Gambar di GPU -> encoder H.264 HP. Frame ke-i selalu berwaktu i/fps. Semua dipanggil dari satu thread. */
class Encoder(val width: Int, val height: Int, private val fps: Int, file: File) {
  private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
  private val input: Surface
  private val muxer: MediaMuxer
  private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
  private val context: android.opengl.EGLContext
  private val window: android.opengl.EGLSurface
  private var track = -1
  private var frames = 0L

  private val quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
    put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
  }
  private val pixel = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
  private val screenProgram: Int
  private val imageProgram: Int
  private val screenTexture: Int
  private val imageTexture: Int
  private val matrix = FloatArray(16)
  // bitmap disimpan dari atas ke bawah, jadi dibalik
  private val flip = floatArrayOf(1f, 0f, 0f, 0f, 0f, -1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f)

  /** Layar virtual menggambar ke sini. */
  val texture: SurfaceTexture
  val screen: Surface

  init {
    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
      setInteger(MediaFormat.KEY_BIT_RATE, width * height * fps / 4)
      setInteger(MediaFormat.KEY_FRAME_RATE, fps)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }
    try {
      // minta encoder kerja secepat mungkin; bitrate dan resolusi tetap
      val fast = MediaFormat(format).apply {
        setInteger(MediaFormat.KEY_PRIORITY, 0); setInteger(MediaFormat.KEY_OPERATING_RATE, 240)
      }
      runCatching { codec.configure(fast, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE) }.onFailure {
        codec.reset(); codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      }
    } catch (e: Exception) {
      codec.release()
      throw IllegalStateException("Encoder HP tidak mendukung ${width}x$height")
    }
    input = codec.createInputSurface()
    muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

    val version = IntArray(2)
    EGL14.eglInitialize(display, version, 0, version, 1)
    val recordable = 0x3142  // EGL_RECORDABLE_ANDROID
    val wanted = intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
      EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, recordable, 1, EGL14.EGL_NONE)
    val configs = arrayOfNulls<EGLConfig>(1)
    val count = IntArray(1)
    EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, count, 0)
    require(count[0] > 0) { "GPU HP tidak mendukung perekaman" }
    context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
      intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
    window = EGL14.eglCreateWindowSurface(display, configs[0], input, intArrayOf(EGL14.EGL_NONE), 0)
    require(EGL14.eglMakeCurrent(display, window, window, context)) { "GPU HP tidak bisa dipakai" }
    codec.start()

    screenProgram = program("#extension GL_OES_EGL_image_external : require\n", "samplerExternalOES")
    imageProgram = program("", "sampler2D")
    screenTexture = newTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
    imageTexture = newTexture(GLES20.GL_TEXTURE_2D)
    texture = SurfaceTexture(screenTexture).apply { setDefaultBufferSize(width, height) }
    screen = Surface(texture)
  }

  private fun newTexture(target: Int): Int {
    val id = IntArray(1)
    GLES20.glGenTextures(1, id, 0)
    GLES20.glBindTexture(target, id[0])
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
    return id[0]
  }

  private fun shader(type: Int, code: String): Int {
    val id = GLES20.glCreateShader(type)
    GLES20.glShaderSource(id, code)
    GLES20.glCompileShader(id)
    val ok = IntArray(1)
    GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0)
    require(ok[0] != 0) { "shader perekam: " + GLES20.glGetShaderInfoLog(id) }
    return id
  }

  private fun program(header: String, sampler: String): Int {
    val id = GLES20.glCreateProgram()
    GLES20.glAttachShader(id, shader(GLES20.GL_VERTEX_SHADER,
      "attribute vec2 aPos;uniform mat4 uMatrix;uniform vec2 uShift;varying vec2 vTex;" +
        "void main(){gl_Position=vec4(aPos,0.0,1.0);vTex=(uMatrix*vec4(aPos*0.5+0.5+uShift,0.0,1.0)).xy;}"))
    GLES20.glAttachShader(id, shader(GLES20.GL_FRAGMENT_SHADER,
      header + "precision highp float;uniform $sampler uImage;varying vec2 vTex;void main(){gl_FragColor=texture2D(uImage,vTex);}"))
    GLES20.glLinkProgram(id)
    val ok = IntArray(1)
    GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, ok, 0)
    require(ok[0] != 0) { "shader perekam gagal disambung" }
    return id
  }

  private fun draw(program: Int, target: Int, tex: Int, transform: FloatArray, shiftX: Float) {
    GLES20.glUseProgram(program)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(target, tex)
    GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uMatrix"), 1, false, transform, 0)
    GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uShift"), shiftX, 0f)
    val position = GLES20.glGetAttribLocation(program, "aPos")
    GLES20.glEnableVertexAttribArray(position)
    GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, quad)
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
  }

  /** Gambar layar terakhir (setelah texture.updateTexImage). */
  fun drawScreen() {
    texture.getTransformMatrix(matrix)
    GLES20.glViewport(0, 0, width, height)
    draw(screenProgram, GLES11Ext.GL_TEXTURE_EXTERNAL_OES, screenTexture, matrix, 0f)
  }

  /** Kode 2 bit dari penanda selebar mw x mh di pojok kanan bawah. */
  fun marker(mw: Int, mh: Int): Int {
    fun bright(x: Int): Int {
      GLES20.glReadPixels(x, mh / 2, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixel)
      return if ((pixel.get(1).toInt() and 255) > 127) 1 else 0
    }
    return bright(width - mw * 3 / 4) * 2 + bright(width - mw / 4)
  }

  /** Tambal penanda dengan piksel di sebelah kirinya. */
  fun patch(mw: Int, mh: Int) {
    val w = mw + 2
    GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
    GLES20.glScissor(width - w, 0, w, mh + 2)
    draw(screenProgram, GLES11Ext.GL_TEXTURE_EXTERNAL_OES, screenTexture, matrix, -w.toFloat() / width)
    GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
  }

  /** Gambar bitmap utuh di tengah, sisanya hitam. */
  fun drawImage(image: Bitmap) {
    val scale = minOf(width.toFloat() / image.width, height.toFloat() / image.height)
    val w = Math.round(image.width * scale)
    val h = Math.round(image.height * scale)
    GLES20.glViewport(0, 0, width, height)
    GLES20.glClearColor(0f, 0f, 0f, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
    GLES20.glViewport((width - w) / 2, (height - h) / 2, w, h)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, imageTexture)
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, image, 0)
    draw(imageProgram, GLES20.GL_TEXTURE_2D, imageTexture, flip, 0f)
  }

  /** Kirim gambar yang barusan digambar sebagai satu frame video. */
  fun submit() {
    drain(false)
    EGLExt.eglPresentationTimeANDROID(display, window, frames * 1_000_000_000L / fps)
    require(EGL14.eglSwapBuffers(display, window)) { "Encoder HP berhenti" }
    frames++
  }

  private fun drain(end: Boolean) {
    if (end) codec.signalEndOfInputStream()
    val info = MediaCodec.BufferInfo()
    var idle = 0
    while (true) {
      val i = codec.dequeueOutputBuffer(info, if (end) 10_000L else 0L)
      if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
        track = muxer.addTrack(codec.outputFormat)
        muxer.start()
      } else if (i >= 0) {
        if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0)
          muxer.writeSampleData(track, codec.getOutputBuffer(i)!!, info)
        codec.releaseOutputBuffer(i, false)
        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
      } else if (i == MediaCodec.INFO_TRY_AGAIN_LATER) {
        if (!end) return
        require(++idle < 1000) { "Encoder HP tidak selesai" }
      }
    }
  }

  /** Tutup file MP4. */
  fun finish() {
    drain(true)
    muxer.stop()
  }

  fun release() {
    runCatching { codec.stop() }
    runCatching { codec.release() }
    runCatching { muxer.release() }
    runCatching { screen.release() }
    runCatching { texture.release() }
    runCatching { input.release() }
    runCatching {
      EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
      EGL14.eglDestroySurface(display, window)
      EGL14.eglDestroyContext(display, context)
      EGL14.eglReleaseThread()
    }
  }
}
