package com.inflexivity.habitos

import com.inflexivity.habitos.datos.armarDelDia
import com.inflexivity.habitos.dominio.Habito
import com.inflexivity.habitos.dominio.Rachas
import com.inflexivity.habitos.dominio.Recordatorios
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReglasTest {

    private val hoy = LocalDate.of(2026, 12, 18)
    private fun dias(vararg haceDias: Long) = haceDias.map { hoy.minusDays(it) }.toSet()

    @Test
    fun `la racha cuenta dias seguidos hasta hoy`() {
        assertEquals(3, Rachas.actual(dias(0, 1, 2, 4), hoy))
    }

    @Test
    fun `si hoy aun no se marca, la racha sigue desde ayer`() {
        assertEquals(2, Rachas.actual(dias(1, 2), hoy))
    }

    @Test
    fun `un dia sin marcar rompe la racha`() {
        assertEquals(0, Rachas.actual(dias(2, 3), hoy))
    }

    @Test
    fun `la mejor racha busca el tramo mas largo`() {
        assertEquals(4, Rachas.mejor(dias(0, 1, 5, 6, 7, 8, 10)))
        assertEquals(0, Rachas.mejor(emptySet()))
    }

    @Test
    fun `los ultimos 7 dias van del mas viejo a hoy`() {
        assertEquals(listOf(true, false, false, false, false, true, true), Rachas.ultimos(dias(0, 1, 6), hoy))
    }

    @Test
    fun `el recordatorio es hoy si la hora no ha pasado y si no manana`() {
        val ahora = LocalDateTime.of(2026, 12, 18, 7, 0)
        assertEquals(Duration.ofMinutes(90), Recordatorios.retrasoHasta(LocalTime.of(8, 30), ahora))
        assertEquals(Duration.ofHours(23), Recordatorios.retrasoHasta(LocalTime.of(6, 0), ahora))
        assertEquals(Duration.ofHours(24), Recordatorios.retrasoHasta(LocalTime.of(7, 0), ahora))
    }

    @Test
    fun `arma el resumen del dia por habito`() {
        val habitos = listOf(Habito(1, "Leer", LocalTime.of(21, 0)), Habito(2, "Correr", LocalTime.of(7, 0)))
        val registros = listOf(1L to hoy, 1L to hoy.minusDays(1), 2L to hoy.minusDays(3))
        val resumen = armarDelDia(habitos, registros, hoy)

        val leer = resumen.first { it.id == 1L }
        assertTrue(leer.hecho)
        assertEquals(2, leer.rachaActual)
        val correr = resumen.first { it.id == 2L }
        assertEquals(false, correr.hecho)
        assertEquals(0, correr.rachaActual)
        assertEquals(1, correr.mejorRacha)
    }
}
