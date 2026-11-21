package cl.duoc.costostock.data.room

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// 1. ENTIDAD VOUCHER ACTUALIZADA AL BACKEND
@Entity(tableName = "vouchers")
data class VoucherEntity(
    @PrimaryKey
    val id: Long,
    val codigoQr: String,
    val idTransaccionPago: String,
    val idLote: Long,
    val idProveedor: Long,
    val compradorNombre: String,
    val compradorEmail: String,
    val cantidadUnidades: Int,
    val montoTotalPagado: Double,
    val kgCo2Evitado: Double,
    val requiereVerificacionMayorEdad: Boolean, // <-- NUEVO CAMPO APLICADO
    val estado: String,
    val fechaEmision: String,
    val fechaEntrega: String? = null
)

// 2. ENTIDAD IMPACTO INTACTA (Tuya)
@Entity(tableName = "impacto_metricas")
data class ImpactoEntity(
    @PrimaryKey val idMetrica: Int = 1,
    val totalKgCo2Evitado: Double,
    val equivalenciaArbolesPlantados: Int,
    val totalLotesVendidosOComprados: Int
)

// 3. DAO VOUCHER ACTUALIZADO
@Dao
interface VoucherDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarVoucher(voucher: VoucherEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertarVouchers(vouchers: List<VoucherEntity>)

    @Query("SELECT * FROM vouchers ORDER BY fechaEmision DESC")
    fun obtenerTodosLosVouchers(): Flow<List<VoucherEntity>>

    @Query("DELETE FROM vouchers")
    suspend fun limpiarHistorial()
}

// 4. DAO IMPACTO INTACTO (Tuyo)
@Dao
interface ImpactoDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun actualizarMetricas(impacto: ImpactoEntity)

    @Query("SELECT * FROM impacto_metricas WHERE idMetrica = 1")
    fun obtenerMetricas(): Flow<ImpactoEntity?>
}