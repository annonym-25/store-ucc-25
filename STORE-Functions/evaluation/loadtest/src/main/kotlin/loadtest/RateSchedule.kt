package loadtest

import kotlin.math.roundToInt

class RateSchedule {

  private val rpsTimeline = mutableListOf<Int>()
  private val parts = mutableListOf<String>()

  private var sequential = false

  companion object {
    fun static(rate: Int): RateSchedule {
      return RateSchedule().apply {
        repeat(3600) { rpsTimeline.add(rate) } // Fixed for 1 hour
        parts += "static($rate)"
      }
    }

    fun unlimited(): RateSchedule {
      return RateSchedule().apply {
        repeat(3600) { rpsTimeline.add(-1) } // Fixed for 1 hour
        parts += "unlimited"
      }
    }

    fun sequential(): RateSchedule {
      return RateSchedule().apply {
        sequential = true
        parts += "sequential"
      }
    }
  }

  fun isSequential(): Boolean = sequential

  // Add a fixed RPS stage
  fun fixed(rps: Int, durationSeconds: Int): RateSchedule = apply {
    repeat(durationSeconds) {
      rpsTimeline.add(rps)
    }
    parts += "fixed($rps, $durationSeconds)"
  }

  // Add a ramp stage (linear increase)
  fun ramp(startRps: Int, stepPerSecond: Int, durationSeconds: Int): RateSchedule = apply {
    repeat(durationSeconds) { second ->
      rpsTimeline.add(startRps + stepPerSecond * second)
    }
    parts += "ramp($startRps, $stepPerSecond, $durationSeconds)"
  }

  fun ramp(stepPerSecond: Int, durationSeconds: Int): RateSchedule = apply {
    val startRps = rpsTimeline.lastOrNull() ?: 0
    repeat(durationSeconds) { second ->
      rpsTimeline.add(startRps + stepPerSecond * second)
    }
    parts += "ramp($startRps, $stepPerSecond, $durationSeconds)"
  }

  fun ramp(startRps: Int, stepPerSecond: Double, durationSeconds: Int): RateSchedule = apply {
    for (second in 0 until durationSeconds) {
      val rps = startRps + stepPerSecond * second
      rpsTimeline.add(rps.roundToInt())
    }
    parts += "ramp($startRps, $stepPerSecond, $durationSeconds)"
  }

  fun at(index: Long): Int {
    return if (rpsTimeline.isEmpty()) {
      -1 // unlimited
    } else if (index < rpsTimeline.size) {
      rpsTimeline[index.toInt()]
    } else {
      rpsTimeline.last()
    }
  }


  override fun toString(): String = parts.joinToString(" -> ")
}
