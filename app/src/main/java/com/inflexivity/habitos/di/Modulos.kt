package com.inflexivity.habitos.di

import android.content.Context
import androidx.room.Room
import com.inflexivity.habitos.datos.HabitosDao
import com.inflexivity.habitos.datos.HabitosDb
import com.inflexivity.habitos.datos.RoomHabitosRepository
import com.inflexivity.habitos.dominio.ActualizadorWidget
import com.inflexivity.habitos.dominio.HabitosRepository
import com.inflexivity.habitos.dominio.ProgramadorRecordatorios
import com.inflexivity.habitos.dominio.Reloj
import com.inflexivity.habitos.recordatorios.ProgramadorWorkManager
import com.inflexivity.habitos.widget.ActualizadorGlance
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.LocalDateTime
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ModuloEnlaces {
    @Binds abstract fun habitos(impl: RoomHabitosRepository): HabitosRepository
    @Binds abstract fun programador(impl: ProgramadorWorkManager): ProgramadorRecordatorios
    @Binds abstract fun widget(impl: ActualizadorGlance): ActualizadorWidget
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloDatos {
    @Provides
    @Singleton
    fun baseDeDatos(@ApplicationContext context: Context): HabitosDb =
        Room.databaseBuilder(context, HabitosDb::class.java, "habitos.db").build()

    @Provides
    fun dao(db: HabitosDb): HabitosDao = db.habitosDao()

    @Provides
    fun reloj(): Reloj = Reloj { LocalDateTime.now() }
}

/**
 * El widget, el Worker y el receptor de la notificación no son pantallas de Hilt:
 * piden sus dependencias por aquí.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PuntoDeEntrada {
    fun habitos(): HabitosRepository
    fun widget(): ActualizadorWidget
}

fun Context.dependencias(): PuntoDeEntrada =
    EntryPointAccessors.fromApplication(applicationContext, PuntoDeEntrada::class.java)
