package com.inflexivity.habitos.datos

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.inflexivity.habitos.dominio.Habito
import com.inflexivity.habitos.dominio.HabitoDelDia
import com.inflexivity.habitos.dominio.HabitosRepository
import com.inflexivity.habitos.dominio.Rachas
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Entity(tableName = "habitos")
data class HabitoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nombre: String,
    /** Minutos desde medianoche: 7:30 = 450. */
    val minutoDelDia: Int,
)

/** Un día en que se cumplió un hábito. Si se borra el hábito, se borran sus registros. */
@Entity(
    tableName = "registros",
    primaryKeys = ["habitoId", "dia"],
    foreignKeys = [ForeignKey(entity = HabitoEntity::class, parentColumns = ["id"], childColumns = ["habitoId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("habitoId")],
)
data class RegistroEntity(val habitoId: Long, /** AAAA-MM-DD */ val dia: String)

@Dao
interface HabitosDao {
    @Query("SELECT * FROM habitos ORDER BY minutoDelDia, nombre")
    fun observarHabitos(): Flow<List<HabitoEntity>>

    @Query("SELECT * FROM registros")
    fun observarRegistros(): Flow<List<RegistroEntity>>

    @Query("SELECT * FROM habitos WHERE id = :id")
    suspend fun habito(id: Long): HabitoEntity?

    @Insert
    suspend fun insertar(habito: HabitoEntity): Long

    @Query("DELETE FROM habitos WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun marcar(registro: RegistroEntity)

    @Query("DELETE FROM registros WHERE habitoId = :id AND dia = :dia")
    suspend fun desmarcar(id: Long, dia: String)

    @Query("SELECT COUNT(*) FROM registros WHERE habitoId = :id AND dia = :dia")
    suspend fun contar(id: Long, dia: String): Int
}

@Database(entities = [HabitoEntity::class, RegistroEntity::class], version = 1, exportSchema = false)
abstract class HabitosDb : RoomDatabase() {
    abstract fun habitosDao(): HabitosDao
}

fun HabitoEntity.aDominio() = Habito(id, nombre, LocalTime.of(minutoDelDia / 60, minutoDelDia % 60))

/** Junta hábitos y registros en lo que ve la pantalla. Función pura: se prueba sin Room. */
fun armarDelDia(habitos: List<Habito>, registros: List<Pair<Long, LocalDate>>, hoy: LocalDate): List<HabitoDelDia> {
    val porHabito = registros.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }
    return habitos.map { h ->
        val dias = porHabito[h.id].orEmpty()
        HabitoDelDia(
            id = h.id,
            nombre = h.nombre,
            hora = h.hora,
            hecho = hoy in dias,
            rachaActual = Rachas.actual(dias, hoy),
            mejorRacha = Rachas.mejor(dias),
            ultimos7 = Rachas.ultimos(dias, hoy),
        )
    }
}

@Singleton
class RoomHabitosRepository @Inject constructor(private val dao: HabitosDao) : HabitosRepository {

    override fun observarDelDia(hoy: LocalDate): Flow<List<HabitoDelDia>> =
        combine(dao.observarHabitos(), dao.observarRegistros()) { habitos, registros ->
            armarDelDia(habitos.map { it.aDominio() }, registros.map { it.habitoId to LocalDate.parse(it.dia) }, hoy)
        }

    override suspend fun delDia(hoy: LocalDate): List<HabitoDelDia> = observarDelDia(hoy).first()

    override suspend fun habito(id: Long): Habito? = dao.habito(id)?.aDominio()

    override suspend fun crear(nombre: String, hora: LocalTime): Long =
        dao.insertar(HabitoEntity(nombre = nombre.trim(), minutoDelDia = hora.hour * 60 + hora.minute))

    override suspend fun eliminar(id: Long) = dao.eliminar(id)

    override suspend fun alternar(id: Long, dia: LocalDate) {
        val texto = dia.toString()
        if (dao.contar(id, texto) > 0) dao.desmarcar(id, texto) else dao.marcar(RegistroEntity(id, texto))
    }

    override suspend fun marcarHecho(id: Long, dia: LocalDate) = dao.marcar(RegistroEntity(id, dia.toString()))
}
