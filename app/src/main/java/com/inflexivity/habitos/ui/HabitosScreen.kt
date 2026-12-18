package com.inflexivity.habitos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inflexivity.habitos.dominio.HabitoDelDia
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitosScreen(viewModel: HabitosViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var creando by rememberSaveable { mutableStateOf(false) }
    var porEliminar by remember { mutableStateOf<HabitoDelDia?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text("Hábitos", fontWeight = FontWeight.Bold)
                    if (estado.habitos.isNotEmpty()) {
                        Text("Hoy: ${estado.hechosHoy} de ${estado.habitos.size}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creando = true }) { Icon(Icons.Default.Add, contentDescription = "Nuevo hábito") }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                estado.cargando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                estado.habitos.isEmpty() -> Text(
                    "Agrega tu primer hábito con el botón +",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                else -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        LinearProgressIndicator(
                            progress = { estado.hechosHoy / estado.habitos.size.toFloat() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    items(estado.habitos, key = { it.id }) { h ->
                        TarjetaHabito(h, alternar = { viewModel.alternar(h) }, eliminar = { porEliminar = h })
                    }
                }
            }
        }
    }

    if (creando) {
        DialogoNuevo(
            cerrar = { creando = false },
            crear = { nombre, hora -> if (viewModel.crear(nombre, hora)) creando = false },
        )
    }
    porEliminar?.let { h ->
        AlertDialog(
            onDismissRequest = { porEliminar = null },
            title = { Text("¿Eliminar \"${h.nombre}\"?") },
            text = { Text("Se borra con su historial y su recordatorio.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eliminar(h)
                    porEliminar = null
                }) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { porEliminar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TarjetaHabito(h: HabitoDelDia, alternar: () -> Unit, eliminar: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = h.hecho, onCheckedChange = { alternar() })
            Column(Modifier.weight(1f)) {
                Text(h.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(h.hora.format(formatoHora), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (h.rachaActual > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        "${h.rachaActual} ${if (h.rachaActual == 1) "día" else "días"} · mejor ${h.mejorRacha}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                    h.ultimos7.forEach { hecho ->
                        Box(
                            Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (hecho) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }
                }
            }
            IconButton(onClick = eliminar) { Icon(Icons.Default.Delete, contentDescription = "Eliminar") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoNuevo(cerrar: () -> Unit, crear: (String, LocalTime) -> Unit) {
    var nombre by rememberSaveable { mutableStateOf("") }
    val hora = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = true)
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text("Nuevo hábito") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = nombre, onValueChange = { nombre = it }, label = { Text("Nombre") }, singleLine = true)
                Text("Hora del recordatorio", style = MaterialTheme.typography.labelLarge)
                TimeInput(state = hora)
            }
        },
        confirmButton = {
            TextButton(onClick = { crear(nombre, LocalTime.of(hora.hour, hora.minute)) }, enabled = nombre.isNotBlank()) { Text("Crear") }
        },
        dismissButton = { TextButton(onClick = cerrar) { Text("Cancelar") } },
    )
}
