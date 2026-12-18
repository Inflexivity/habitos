package com.inflexivity.habitos.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.inflexivity.habitos.MainActivity
import com.inflexivity.habitos.di.dependencias
import com.inflexivity.habitos.dominio.ActualizadorWidget
import com.inflexivity.habitos.dominio.HabitoDelDia
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

private val CLAVE_HABITO = ActionParameters.Key<Long>("habito_id")

/** Widget de pantalla de inicio: el avance de hoy y un toque para marcar cada hábito. */
class HabitosWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repositorio = context.dependencias().habitos()
        val hoy = LocalDate.now()
        provideContent {
            // Se observa la base de datos: el widget se redibuja solo cuando cambia algo.
            val habitos by repositorio.observarDelDia(hoy).collectAsState(initial = emptyList())
            GlanceTheme { Contenido(habitos) }
        }
    }
}

@Composable
private fun Contenido(habitos: List<HabitoDelDia>) {
    val hechos = habitos.count { it.hecho }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(16.dp)
            .padding(12.dp),
    ) {
        Text(
            text = if (habitos.isEmpty()) "Sin hábitos" else "Hoy: $hechos de ${habitos.size}",
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp, color = GlanceTheme.colors.onSurface),
            modifier = GlanceModifier.clickable(actionStartActivity<MainActivity>()),
        )
        LazyColumn {
            items(habitos, itemId = { it.id }) { h ->
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable(actionRunCallback<AlternarHabito>(actionParametersOf(CLAVE_HABITO to h.id))),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (h.hecho) "✓" else "○",
                        style = TextStyle(fontSize = 18.sp, color = if (h.hecho) GlanceTheme.colors.primary else GlanceTheme.colors.onSurfaceVariant),
                    )
                    Spacer(GlanceModifier.width(8.dp))
                    Text(text = h.nombre, style = TextStyle(color = GlanceTheme.colors.onSurface))
                }
            }
        }
    }
}

/** Toque en un hábito del widget. */
class AlternarHabito : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[CLAVE_HABITO] ?: return
        context.dependencias().habitos().alternar(id, LocalDate.now())
        HabitosWidget().update(context, glanceId)
    }
}

class HabitosWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitosWidget()
}

@Singleton
class ActualizadorGlance @Inject constructor(
    @ApplicationContext private val context: Context,
) : ActualizadorWidget {
    override suspend fun actualizar() = HabitosWidget().updateAll(context)
}
