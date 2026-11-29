package com.saroswatroy.nudge.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Time-of-day phases used for the illustration and the words beneath it. */
enum class DayPhase { Dawn, Day, Evening, Night }

/**
 * Approximate sunrise and sunset (minutes after midnight) for today, from the date and the
 * phone's time zone. No location is needed: latitude is a rough guess from the zone's region,
 * which is enough to make a London winter evening look like evening.
 */
object SunTimes {
    private fun latitudeGuess(zone: String): Double = when {
        zone.startsWith("Europe/") -> 50.0
        zone.startsWith("Australia/") -> -33.0
        zone == "Pacific/Auckland" -> -40.0
        zone.startsWith("America/Argentina") || zone == "America/Sao_Paulo" || zone == "America/Santiago" ||
            zone == "America/Montevideo" -> -32.0
        zone == "Africa/Johannesburg" -> -26.0
        zone in setOf("Asia/Kolkata", "Asia/Calcutta", "Asia/Dhaka", "Asia/Karachi") -> 23.0
        zone in setOf("Asia/Singapore", "Asia/Jakarta", "Asia/Kuala_Lumpur", "Africa/Lagos", "Africa/Nairobi") -> 2.0
        zone in setOf("Asia/Tokyo", "Asia/Seoul", "Asia/Shanghai") -> 35.0
        zone in setOf("Asia/Dubai", "Asia/Riyadh") -> 25.0
        zone.startsWith("Africa/") -> 8.0
        zone.startsWith("Asia/") -> 30.0
        zone.startsWith("America/") -> 40.0
        else -> 45.0
    }

    fun today(date: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Pair<Float, Float> {
        val lat = Math.toRadians(latitudeGuess(zone.id))
        val declination = Math.toRadians(-23.44 * cos(2 * PI / 365.0 * (date.dayOfYear + 10)))
        val cosH = (-kotlin.math.tan(lat) * kotlin.math.tan(declination)).coerceIn(-0.97, 0.97)
        val dayLengthMin = 2 * Math.toDegrees(kotlin.math.acos(cosH)) / 15.0 * 60.0
        val dst = zone.rules.isDaylightSavings(date.atStartOfDay(zone).toInstant())
        val noon = 12 * 60.0 + if (dst) 60.0 else 0.0
        return (noon - dayLengthMin / 2).toFloat() to (noon + dayLengthMin / 2).toFloat()
    }
}

fun phaseOf(minuteOfDay: Int, sun: Pair<Float, Float> = SunTimes.today()): DayPhase {
    val (rise, set) = sun
    val m = minuteOfDay.toFloat()
    return when {
        m >= rise - 60 && m < rise + 90 -> DayPhase.Dawn
        m >= rise + 90 && m < set - 90 -> DayPhase.Day
        m >= set - 90 && m < set + 60 -> DayPhase.Evening
        else -> DayPhase.Night
    }
}

fun currentMinuteOfDay(): Int = LocalTime.now().let { it.hour * 60 + it.minute }

private val NightGlow = Color(0xFF5B63B7)
private val DawnGlow = Color(0xFFF09A7A)
private val DayGlow = Color(0xFFE3A23B)
private val DuskGlow = Color(0xFFE8604C)
private val LowSun = Color(0xFFEE7650)
private val HighSun = Color(0xFFF2B544)
private val MoonColor = Color(0xFFEDE6D3)

/** Glow colour through the day, keyed to today's sunrise and sunset. */
private fun glowAt(minute: Float, rise: Float, set: Float): Color {
    val keys = listOf(
        0f to NightGlow,
        (rise - 60f) to NightGlow,
        (rise + 30f) to DawnGlow,
        (rise + 150f) to DayGlow,
        (set - 150f) to DayGlow,
        set to DuskGlow,
        (set + 90f) to NightGlow,
        1440f to NightGlow,
    ).map { (m, c) -> m.coerceIn(0f, 1440f) to c }.sortedBy { it.first }
    for (i in 0 until keys.size - 1) {
        val (m0, c0) = keys[i]
        val (m1, c1) = keys[i + 1]
        if (minute in m0..m1 && m1 > m0) return lerp(c0, c1, ((minute - m0) / (m1 - m0)).coerceIn(0f, 1f))
    }
    return NightGlow
}

/**
 * A small live sky: the sun rises, arcs and sets across a horizon through the day,
 * and a crescent moon crosses a starry sky at night.
 */
@Composable
fun SkyIllustration(minuteOfDay: Int, modifier: Modifier = Modifier) {
    val minute by animateFloatAsState(minuteOfDay.toFloat(), tween(1200), label = "sky")
    val transition = rememberInfiniteTransition(label = "skyLife")
    val spin by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "rays"
    )
    val twinkle by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse), label = "stars"
    )
    val ground = MaterialTheme.colorScheme.surfaceContainerHighest
    val horizonLine = MaterialTheme.colorScheme.outlineVariant

    val sun = androidx.compose.runtime.remember { SunTimes.today() }
    val (sunrise, sunset) = sun
    val label = when (phaseOf(minuteOfDay, sun)) {
        DayPhase.Dawn -> "Sunrise"
        DayPhase.Day -> "The sun high in the sky"
        DayPhase.Evening -> "Sunset"
        DayPhase.Night -> "A crescent moon and stars"
    }

    Canvas(modifier.semantics { contentDescription = label }) {
        val d = size.minDimension
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = d * 0.46f
        val disc = Path().apply { addOval(Rect(c, r)) }
        val horizon = c.y + r * 0.38f

        // Sun progress across the day (0 at sunrise, 1 at sunset), moon progress across the night.
        val sunT = (minute - sunrise) / (sunset - sunrise)
        val nightMinute = if (minute < sunrise) minute + 1440f else minute
        val moonT = (nightMinute - (sunset + 30f)) / ((sunrise + 1440f - 30f) - (sunset + 30f))
        val sunUp = sunT in -0.06f..1.06f
        val nightness = when {
            moonT in 0f..1f -> (sin(PI * moonT).toFloat() * 3f).coerceIn(0f, 1f)
            else -> 0f
        }

        clipPath(disc) {
            drawCircle(glowAt(minute, sunrise, sunset).copy(alpha = 0.22f), radius = r, center = c)

            // Stars, brightest in the middle of the night.
            if (nightness > 0f) {
                val stars = listOf(
                    0.28f to 0.30f, 0.62f to 0.22f, 0.78f to 0.42f, 0.40f to 0.16f, 0.18f to 0.50f,
                    0.70f to 0.60f, 0.50f to 0.38f, 0.86f to 0.30f, 0.33f to 0.62f,
                )
                stars.forEachIndexed { i, (sx, sy) ->
                    val phase = if (i % 2 == 0) twinkle else 1f - twinkle
                    val a = nightness * (0.45f + 0.55f * phase)
                    drawCircle(
                        Color.White.copy(alpha = a),
                        radius = d * (if (i % 3 == 0) 0.016f else 0.010f),
                        center = Offset(c.x - r + 2 * r * sx, c.y - r + 2 * r * sy)
                    )
                }
            }

            // Sun on its arc. It dips below the horizon at either end.
            if (sunUp) {
                val t = sunT.coerceIn(-0.06f, 1.06f)
                val height = sin(PI * t.coerceIn(0f, 1f)).toFloat()
                val sx = c.x - r * 0.78f + (r * 1.56f) * t
                val sy = horizon + r * 0.10f - height * r * 0.78f
                val sunR = d * 0.12f
                val sunColor = lerp(LowSun, HighSun, height)
                drawCircle(sunColor.copy(alpha = 0.22f), radius = sunR * 1.8f, center = Offset(sx, sy))
                drawCircle(sunColor, radius = sunR, center = Offset(sx, sy))
                // Rays fade in once the sun is clear of the horizon.
                val rayAlpha = ((height - 0.25f) / 0.35f).coerceIn(0f, 1f)
                if (rayAlpha > 0f) {
                    rotate(spin, Offset(sx, sy)) {
                        for (i in 0 until 12) {
                            val a = 2 * PI * i / 12
                            val inner = sunR * 1.45f
                            val outer = sunR * 1.8f
                            drawLine(
                                sunColor.copy(alpha = 0.7f * rayAlpha),
                                Offset(sx + inner * cos(a).toFloat(), sy + inner * sin(a).toFloat()),
                                Offset(sx + outer * cos(a).toFloat(), sy + outer * sin(a).toFloat()),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            // Crescent moon on its own arc through the night.
            if (moonT in -0.05f..1.05f && !sunUp) {
                val t = moonT.coerceIn(-0.05f, 1.05f)
                val height = sin(PI * t.coerceIn(0f, 1f)).toFloat()
                val mx = c.x - r * 0.70f + (r * 1.40f) * t
                val my = horizon - height * r * 0.85f
                val moonR = d * 0.13f
                drawCircle(MoonColor.copy(alpha = 0.12f), radius = moonR * 1.6f, center = Offset(mx, my))
                val full = Path().apply { addOval(Rect(Offset(mx, my), moonR)) }
                val bite = Path().apply { addOval(Rect(Offset(mx + moonR * 0.45f, my - moonR * 0.25f), moonR * 0.9f)) }
                drawPath(Path().apply { op(full, bite, PathOperation.Difference) }, MoonColor)
            }

            // Ground in front of everything, so the sun and moon rise and set behind it.
            drawRect(ground, topLeft = Offset(c.x - r, horizon), size = androidx.compose.ui.geometry.Size(2 * r, r * 2))
            drawLine(horizonLine, Offset(c.x - r, horizon), Offset(c.x + r, horizon), strokeWidth = 1.5.dp.toPx())
        }
    }
}
