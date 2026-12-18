package com.inflexivity.habitos.dominio

import kotlinx.coroutines.flow.Flow
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class Habito(val id: Long, val nombre: String, val hora: LocalTime)

/** Un hábito con lo que se muestra hoy: si ya se hizo, su racha y los últimos 7 días. */
data class HabitoDelDia(
    val id: Long,
    val nombre: String,
    val hora: LocalTime,
    val hecho: Boolean,
    val rachaActual: Int,
    val mejorRacha: Int,
    /** Del más viejo a hoy. */
    val ultimos7: List<Boolean>,
)

interface HabitosRepository {
    fun observarDelDia(hoy: LocalDate): Flow<List<HabitoDelDia>>
    suspend fun delDia(hoy: LocalDate): List<HabitoDelDia>
    suspend fun habito(id: Long): Habito?
    suspend fun crear(nombre: String, hora: LocalTime): Long
    suspend fun eliminar(id: Long)
    /** Marca o desmarca el hábito en ese día. */
    suspend fun alternar(id: Long, dia: LocalDate)
    suspend fun marcarHecho(id: Long, dia: LocalDate)
}

/** Efectos fuera de la base de datos; se reemplazan por falsos en las pruebas. */
interface ProgramadorRecordatorios {
    fun programar(habito: Habito)
    fun cancelar(id: Long)
}

interface ActualizadorWidget {
    suspend fun actualizar()
}

fun interface Reloj {
    fun ahora(): LocalDateTime
}

object Rachas {
    /**
     * Días seguidos cumplidos que terminan hoy. Si hoy todavía no se marca, cuenta desde ayer:
     * la racha no se rompe hasta que termina el día.
     */
    fun actual(dias: Set<LocalDate>, hoy: LocalDate): Int {
        var dia = if (hoy in dias) hoy else hoy.minusDays(1)
        var racha = 0
        while (dia in dias) {
            racha++
            dia = dia.minusDays(1)
        }
        return racha
    }

    fun mejor(dias: Set<LocalDate>): Int {
        var mejor = 0
        var actual = 0
        var anterior: LocalDate? = null
        for (dia in dias.sorted()) {
            actual = if (anterior != null && dia == anterior.plusDays(1)) actual + 1 else 1
            mejor = maxOf(mejor, actual)
            anterior = dia
        }
        return mejor
    }

    fun ultimos(dias: Set<LocalDate>, hoy: LocalDate, cuantos: Int = 7): List<Boolean> =
        (cuantos - 1 downTo 0).map { hoy.minusDays(it.toLong()) in dias }
}

object Recordatorios {
    /** Cuánto falta para la siguiente vez que toca la [hora]: hoy si aún no pasa, si no mañana. */
    fun retrasoHasta(hora: LocalTime, ahora: LocalDateTime): Duration {
        var siguiente = ahora.toLocalDate().atTime(hora)
        if (!siguiente.isAfter(ahora)) siguiente = siguiente.plusDays(1)
        return Duration.between(ahora, siguiente)
    }
}
