package com.renderkode

import kotlin.math.ceil

/** Tebak durasi (detik) dari kode. null kalau tidak ada petunjuk. */
object Duration {
  private fun num(pattern: String, s: String) = Regex(pattern).find(s)?.groupValues?.get(1)?.toDoubleOrNull()
  private fun clamp(v: Double) = ceil(v - 0.001).toInt().coerceIn(1, 300)

  fun detect(code: String): Int? {
    num("(?:data-duration=[\"']|name=[\"']duration[\"']\\s+content=[\"']|\\b(?:DURATION|DURASI|DUR)\\s*=\\s*)([\\d.]+)", code)
      ?.let { return clamp(it) }
    num("durationInFrames\\s*[:=]\\s*\\{?\\s*(\\d+)", code)?.let { return clamp(it / (num("\\bfps\\s*[:=]\\s*\\{?\\s*(\\d+)", code) ?: 30.0)) }
    val shots = Regex("\\bdur\\s*:\\s*([\\d.]+)").findAll(code).mapNotNull { it.groupValues[1].toDoubleOrNull() }.toList()
    if (shots.size > 1) return clamp(shots.sum())
    return css(code)?.let { clamp(it) }
  }

  // animation: nama 2s ease 1s 3  ->  2 x 3 + 1
  private fun css(code: String): Double? = Regex("\\banimation\\s*:\\s*([^;}\"]+)").findAll(code).flatMap {
    it.groupValues[1].replace(Regex("\\([^)]*\\)"), "").split(",").asSequence()
  }.mapNotNull { part ->
    val words = part.trim().split(Regex("\\s+"))
    val times = words.mapNotNull { w ->
      Regex("^([\\d.]+)(ms|s)$").find(w)?.let { m -> m.groupValues[1].toDouble() / if (m.groupValues[2] == "ms") 1000 else 1 }
    }
    if (times.isEmpty()) null else times[0] * (words.mapNotNull { w -> w.toDoubleOrNull() }.firstOrNull() ?: 1.0) + (times.getOrNull(1) ?: 0.0)
  }.maxOrNull()
}
