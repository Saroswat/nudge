package com.saroswatroy.nudge.ui

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saroswatroy.nudge.data.Item
import com.saroswatroy.nudge.ui.theme.Marigold
import com.saroswatroy.nudge.util.toLocalDate
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Piece(
    val angle: Float,
    val speed: Float,
    val spin: Float,
    val size: Float,
    val color: Color,
    val wide: Boolean,
)

/** A short burst of confetti for clearing the day. Skipped when the phone has animations turned off. */
@Composable
fun Celebration(onFinished: () -> Unit) {
    val context = LocalContext.current
    val reducedMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val progress = remember { Animatable(0f) }
    val colors = listOf(Color(0xFFE8604C), Marigold, Color(0xFF6F9A7E), Color(0xFF8E6AA0), Color(0xFF4A7FA7), Color(0xFFD9668E))
    val pieces = remember {
        val r = Random(System.nanoTime())
        List(90) {
            Piece(
                angle = (-90f + (r.nextFloat() - 0.5f) * 150f),
                speed = 0.55f + r.nextFloat() * 0.75f,
                spin = (r.nextFloat() - 0.5f) * 900f,
                size = 7f + r.nextFloat() * 7f,
                color = colors[r.nextInt(colors.size)],
                wide = r.nextBoolean(),
            )
        }
    }
    LaunchedEffect(Unit) {
        if (!reducedMotion) progress.animateTo(1f, tween(durationMillis = 1900, easing = LinearEasing))
        onFinished()
    }
    if (reducedMotion) return
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Day cleared" }) {
        val t = progress.value
        val origin = Offset(size.width / 2f, size.height * 0.32f)
        val reach = size.minDimension * 0.85f
        val gravity = size.height * 0.9f
        val alpha = if (t < 0.7f) 1f else (1f - (t - 0.7f) / 0.3f).coerceIn(0f, 1f)
        pieces.forEach { p ->
            val rad = Math.toRadians(p.angle.toDouble())
            val x = origin.x + cos(rad).toFloat() * p.speed * reach * t
            val y = origin.y + sin(rad).toFloat() * p.speed * reach * t + gravity * t * t
            val w = p.size.dp.toPx() * (if (p.wide) 1.6f else 0.8f)
            val h = p.size.dp.toPx() * (if (p.wide) 0.7f else 1.2f)
            rotate(p.spin * t, Offset(x, y)) {
                drawRect(p.color.copy(alpha = alpha), Offset(x - w / 2, y - h / 2), Size(w, h))
            }
        }
    }
}

/** The next seven days as tappable pills; a dot marks days with something due. */
@Composable
fun WeekStrip(items: List<Item>, selected: LocalDate?, onSelect: (LocalDate?) -> Unit, modifier: Modifier = Modifier) {
    val today = LocalDate.now()
    val busy = remember(items) {
        items.filter { !it.done && it.dueAt != null }.map { it.dueAt!!.toLocalDate() }.toSet()
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (0L until 7L).forEach { offset ->
            val day = today.plusDays(offset)
            val isSelected = day == selected
            val isToday = offset == 0L
            val label = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
            Column(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        when {
                            isSelected -> MaterialTheme.colorScheme.primary
                            else -> Color.Transparent
                        }
                    )
                    .then(
                        if (isToday && !isSelected) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        else Modifier
                    )
                    .selectable(selected = isSelected, role = Role.Tab) { onSelect(if (isSelected) null else day) }
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .semantics { contentDescription = "${day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${day.dayOfMonth}" },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    label.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${day.dayOfMonth}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                day !in busy -> Color.Transparent
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )
                )
            }
        }
    }
}
