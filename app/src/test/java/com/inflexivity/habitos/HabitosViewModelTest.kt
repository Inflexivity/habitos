package com.inflexivity.habitos

import com.inflexivity.habitos.datos.armarDelDia
import com.inflexivity.habitos.dominio.ActualizadorWidget
import com.inflexivity.habitos.dominio.Habito
import com.inflexivity.habitos.dominio.HabitoDelDia
import com.inflexivity.habitos.dominio.HabitosRepository
import com.inflexivity.habitos.dominio.ProgramadorRecordatorios
import com.inflexivity.habitos.dominio.Reloj
import com.inflexivity.habitos.ui.HabitosViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Repositorio en memoria con la misma lógica de resumen que el real. */
private class RepoFalso : HabitosRepository {
    val habitos = MutableStateFlow<List<Habito>>(emptyList())
    val registros = MutableStateFlow<Set<Pair<Long, LocalDate>>>(emptySet())

    override fun observarDelDia(hoy: LocalDate): Flow<List<HabitoDelDia>> =
        combine(habitos, registros) { h, r -> armarDelDia(h, r.toList(), hoy) }

    override suspend fun delDia(hoy: LocalDate) = observarDelDia(hoy).first()
    override suspend fun habito(id: Long) = habitos.value.firstOrNull { it.id == id }
    override suspend fun crear(nombre: String, hora: LocalTime): Long {
        val id = habitos.value.size + 1L
        habitos.value = habitos.value + Habito(id, nombre.trim(), hora)
        return id
    }
    override suspend fun eliminar(id: Long) {
        habitos.value = habitos.value.filterNot { it.id == id }
    }
    override suspend fun alternar(id: Long, dia: LocalDate) {
        val r = id to dia
        registros.value = if (r in registros.value) registros.value - r else registros.value + r
    }
    override suspend fun marcarHecho(id: Long, dia: LocalDate) {
        registros.value = registros.value + (id to dia)
    }
}

private class ProgramadorFalso : ProgramadorRecordatorios {
    val programados = mutableListOf<Habito>()
    val cancelados = mutableListOf<Long>()
    override fun programar(habito: Habito) { programados += habito }
    override fun cancelar(id: Long) { cancelados += id }
}

private class WidgetFalso : ActualizadorWidget {
    var actualizaciones = 0
    override suspend fun actualizar() { actualizaciones++ }
}

@OptIn(ExperimentalCoroutinesApi::class)
class HabitosViewModelTest {

    private val repo = RepoFalso()
    private val programador = ProgramadorFalso()
    private val widget = WidgetFalso()
    private val reloj = Reloj { LocalDateTime.of(2026, 12, 18, 9, 0) }

    @Before fun antes() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun despues() = Dispatchers.resetMain()

    private fun crear() = HabitosViewModel(repo, programador, widget, reloj)

    @Test
    fun `crear un habito programa su recordatorio y actualiza el widget`() = runTest {
        val vm = crear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }

        assertTrue(vm.crear(" Leer ", LocalTime.of(21, 0)))
        assertEquals(listOf("Leer"), vm.estado.value.habitos.map { it.nombre })
        assertEquals(LocalTime.of(21, 0), programador.programados.single().hora)
        assertEquals(1, widget.actualizaciones)
    }

    @Test
    fun `no crea habitos sin nombre`() {
        assertFalse(crear().crear("  ", LocalTime.NOON))
        assertTrue(programador.programados.isEmpty())
    }

    @Test
    fun `marcar y desmarcar cambia el avance de hoy`() = runTest {
        val vm = crear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }
        vm.crear("Correr", LocalTime.of(7, 0))

        vm.alternar(vm.estado.value.habitos.single())
        assertEquals(1, vm.estado.value.hechosHoy)

        vm.alternar(vm.estado.value.habitos.single())
        assertEquals(0, vm.estado.value.hechosHoy)
    }

    @Test
    fun `eliminar cancela el recordatorio`() = runTest {
        val vm = crear()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect {} }
        vm.crear("Agua", LocalTime.of(10, 0))

        vm.eliminar(vm.estado.value.habitos.single())
        assertEquals(listOf(1L), programador.cancelados)
        assertTrue(vm.estado.value.habitos.isEmpty())
    }
}
