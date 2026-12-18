# Hábitos

Demo de app Android para seguir hábitos diarios. Se enfoca en el trabajo **fuera de la pantalla**: recordatorios programados, acciones desde la notificación y un widget de pantalla de inicio.

## Qué demuestra

- **WorkManager:** un trabajo periódico de 24 h por hábito, que arranca a la hora elegida y sobrevive a reinicios del teléfono. Solo avisa si el hábito no se ha marcado ese día.
- **Notificaciones** con canal propio, permiso de Android 13 y botón **"Hecho"** que marca el hábito con un `BroadcastReceiver` sin abrir la app (`goAsync` + corrutina).
- **Widget con Jetpack Glance:** muestra el avance de hoy y se marca cada hábito con un toque (`ActionCallback`). Observa la base de datos, así que se actualiza solo.
- **Hilt** en pantallas y **EntryPoint** para lo que Hilt no inyecta directo (Worker, receptor y widget).
- **Room** con llave compuesta, llave foránea y borrado en cascada.
- **Rachas:** racha actual (no se rompe hasta que termina el día), mejor racha y últimos 7 días, con pruebas.
- **Compose + Material 3:** `TimeInput` para la hora, avance del día y diálogos de confirmación.

## Arquitectura

```
dominio/         Modelos, interfaces y reglas puras (Rachas, Recordatorios)
datos/           Room y RoomHabitosRepository
recordatorios/   ProgramadorWorkManager, RecordatorioWorker, notificaciones y MarcarHechoReceiver
widget/          HabitosWidget (Glance), AlternarHabito y receptor del widget
ui/              HabitosScreen y HabitosViewModel
```

```mermaid
flowchart LR
    UI[HabitosScreen] --> VM[HabitosViewModel]
    VM --> Repo[(Room)]
    VM --> WM[WorkManager]
    WM -->|a la hora| W[RecordatorioWorker]
    W -->|si falta| N[Notificación]
    N -->|Hecho| R[MarcarHechoReceiver]
    R --> Repo
    Widget[Widget Glance] <-->|observa y marca| Repo
```

## Cómo correrla

1. Abre la carpeta en Android Studio (JDK 17) y corre la app.
2. Crea un hábito con el botón **+**. Para ver el recordatorio pronto, ponle una hora dos o tres minutos adelante.
3. Agrega el widget desde la pantalla de inicio: mantén presionado → Widgets → Hábitos.
4. Pruebas: `./gradlew test`

> Android puede retrasar unos minutos los trabajos periódicos para ahorrar batería; para una alarma exacta se usaría `AlarmManager`.

## Licencia

[MIT](LICENSE)
