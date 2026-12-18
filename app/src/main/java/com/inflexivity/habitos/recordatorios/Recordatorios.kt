package com.inflexivity.habitos.recordatorios

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.inflexivity.habitos.MainActivity
import com.inflexivity.habitos.R
import com.inflexivity.habitos.di.dependencias
import com.inflexivity.habitos.dominio.Habito
import com.inflexivity.habitos.dominio.ProgramadorRecordatorios
import com.inflexivity.habitos.dominio.Recordatorios
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val CLAVE_ID = "habito_id"

/**
 * Un trabajo periódico de 24 h por hábito, que arranca a la hora elegida.
 * WorkManager lo conserva aunque se reinicie el teléfono; Android puede moverlo unos minutos para ahorrar batería.
 */
@Singleton
class ProgramadorWorkManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProgramadorRecordatorios {

    override fun programar(habito: Habito) {
        val retraso = Recordatorios.retrasoHasta(habito.hora, LocalDateTime.now())
        val trabajo = PeriodicWorkRequestBuilder<RecordatorioWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(retraso.toMinutes(), TimeUnit.MINUTES)
            .setInputData(workDataOf(CLAVE_ID to habito.id))
            .addTag("recordatorio")
            .build()
        // UPDATE conserva el trabajo si ya existía y le aplica la nueva hora.
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(nombre(habito.id), ExistingPeriodicWorkPolicy.UPDATE, trabajo)
    }

    override fun cancelar(id: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(nombre(id))
    }

    private fun nombre(id: Long) = "recordatorio-$id"
}

/** Avisa solo si el hábito no se ha marcado hoy. */
class RecordatorioWorker(context: Context, parametros: WorkerParameters) : CoroutineWorker(context, parametros) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(CLAVE_ID, -1)
        val habitos = applicationContext.dependencias().habitos()
        val habito = habitos.habito(id) ?: return Result.success() // se borró
        val hecho = habitos.delDia(LocalDate.now()).firstOrNull { it.id == id }?.hecho ?: false
        if (!hecho) Notificaciones.recordar(applicationContext, habito)
        return Result.success()
    }
}

object Notificaciones {
    private const val CANAL = "recordatorios"
    private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CANAL, "Recordatorios de hábitos", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }

    fun recordar(context: Context, habito: Habito) {
        val permitido = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!permitido) return

        val codigo = habito.id.toInt()
        val abrir = PendingIntent.getActivity(
            context,
            codigo,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val hecho = PendingIntent.getBroadcast(
            context,
            codigo,
            Intent(context, MarcarHechoReceiver::class.java).putExtra(CLAVE_ID, habito.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notificacion = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(habito.nombre)
            .setContentText("Es hora: ${habito.hora.format(formatoHora)}")
            .setContentIntent(abrir)
            .addAction(0, "Hecho", hecho)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(codigo, notificacion)
        } catch (_: SecurityException) {
            // El usuario quitó el permiso entre la revisión y el aviso.
        }
    }
}

/** Botón "Hecho" de la notificación: marca el hábito sin abrir la app. */
class MarcarHechoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(CLAVE_ID, -1)
        if (id < 0) return
        val pendiente = goAsync()
        val dependencias = context.dependencias()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                dependencias.habitos().marcarHecho(id, LocalDate.now())
                dependencias.widget().actualizar()
                NotificationManagerCompat.from(context).cancel(id.toInt())
            } finally {
                pendiente.finish()
            }
        }
    }
}
