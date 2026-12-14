package com.saroswatroy.nudge.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.saroswatroy.nudge.ACTION_NEW_NUDGE
import com.saroswatroy.nudge.MainActivity
import androidx.glance.appwidget.action.actionStartActivity
import com.saroswatroy.nudge.app
import com.saroswatroy.nudge.ui.theme.DarkColors
import com.saroswatroy.nudge.ui.theme.LightColors
import com.saroswatroy.nudge.util.DateText

private val WidgetColors = ColorProviders(light = LightColors, dark = DarkColors)
private val ItemIdKey = ActionParameters.Key<Long>("item_id")

private val DueKey = ActionParameters.Key<Long>("due_at")

private data class WidgetRow(val id: Long, val due: Long, val title: String, val time: String, val overdue: Boolean)

class NudgeWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val now = System.currentTimeMillis()
        val due = context.app.repo.dueToday()
        val rows = due.take(12).map {
            val at = it.dueAt ?: now
            WidgetRow(
                id = it.id,
                due = at,
                title = it.title,
                time = if (at < now && DateText.day(at, now) != "Today") DateText.due(context, at, now) else DateText.time(context, at),
                overdue = at < now,
            )
        }
        provideContent {
            GlanceTheme(colors = WidgetColors) {
                Content(rows)
            }
        }
    }
}

@Composable
private fun Content(rows: List<WidgetRow>) {
    val context = androidx.glance.LocalContext.current
    val newNudgeIntent = android.content.Intent(context, MainActivity::class.java)
        .setAction(ACTION_NEW_NUDGE)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(24.dp)
            .padding(16.dp)
            .clickable(actionStartActivity<MainActivity>())
    ) {
        Row(
            GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Today",
                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                if (rows.isEmpty()) "" else "${rows.size} left",
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            )
            Spacer(GlanceModifier.width(10.dp))
            Box(
                GlanceModifier
                    .size(34.dp)
                    .cornerRadius(17.dp)
                    .background(GlanceTheme.colors.primary)
                    .clickable(actionStartActivity(newNudgeIntent)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "+",
                    style = TextStyle(color = GlanceTheme.colors.onPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                )
            }
        }
        Spacer(GlanceModifier.height(10.dp))
        if (rows.isEmpty()) {
            Text(
                "All clear. Enjoy your day.",
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp)
            )
        } else {
            LazyColumn {
                items(rows, itemId = { it.id }) { row ->
                    Row(
                        GlanceModifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            GlanceModifier
                                .size(22.dp)
                                .cornerRadius(11.dp)
                                .background(GlanceTheme.colors.primaryContainer)
                                .clickable(actionRunCallback<CompleteAction>(actionParametersOf(ItemIdKey to row.id, DueKey to row.due)))
                        ) {}
                        Spacer(GlanceModifier.width(12.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            Text(
                                row.title,
                                maxLines = 1,
                                style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            )
                            Text(
                                row.time,
                                style = TextStyle(
                                    color = if (row.overdue) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ItemIdKey] ?: return
        val repo = context.app.repo
        val item = repo.item(id) ?: return
        if (item.dueAt == parameters[DueKey] && !item.done) repo.setDone(item, true)
    }
}

class NudgeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NudgeWidget()
}
