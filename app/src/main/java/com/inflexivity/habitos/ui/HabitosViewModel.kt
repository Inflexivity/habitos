package com.inflexivity.habitos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.inflexivity.habitos.dominio.ActualizadorWidget
import com.inflexivity.habitos.dominio.Habito
import com.inflexivity.habitos.dominio.HabitoDelDia
import com.inflexivity.habitos.dominio.HabitosRepository
import com.inflexivity.habitos.dominio.ProgramadorRecordatorios
import com.inflexivity.habitos.dominio.Reloj
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

data class HabitosUiState(
    val cargando: Boolean = true,
    val habitos: List<HabitoDelDia> = emptyList(),
) {
    val hechosHoy: Int get() = habitos.count { it.hecho }
}

@HiltViewModel
class HabitosViewModel @Inject constructor(
    private val repositorio: HabitosRepository,
    private val programador: ProgramadorRecordatorios,
    private val widget: ActualizadorWidget,
    private val reloj: Reloj,
) : ViewModel() {

    private val hoy get() = reloj.ahora().toLocalDate()

    val estado: StateFlow<HabitosUiState> = repositorio.observarDelDia(hoy)
        .map { HabitosUiState(cargando = false, habitos = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitosUiState())

    fun alternar(habito: HabitoDelDia) {
        viewModelScope.launch {
            repositorio.alternar(habito.id, hoy)
            widget.actualizar()
        }
    }

    /** Devuelve false si el nombre está vacío. */
    fun crear(nombre: String, hora: LocalTime): Boolean {
        if (nombre.isBlank()) return false
        viewModelScope.launch {
            val id = repositorio.crear(nombre, hora)
            programador.programar(Habito(id, nombre.trim(), hora))
            widget.actualizar()
        }
        return true
    }

    fun eliminar(habito: HabitoDelDia) {
        viewModelScope.launch {
            repositorio.eliminar(habito.id)
            programador.cancelar(habito.id)
            widget.actualizar()
        }
    }
}
