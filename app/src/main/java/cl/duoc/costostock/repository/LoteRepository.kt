package cl.duoc.costostock.repository

import cl.duoc.costostock.network.LotePublicadoDto
import cl.duoc.costostock.network.LoteRequest
import cl.duoc.costostock.network.LotesApiService
import cl.duoc.costostock.network.MetricasProveedorDto
import cl.duoc.costostock.network.RetrofitClient

// CRUD de lotes del comercio contra ms-transacciones (8081)
interface LoteRepository {
    suspend fun publicar(lote: LoteRequest): Resultado<LotePublicadoDto>
    suspend fun misLotes(idProveedor: Long): Resultado<List<LotePublicadoDto>>
    suspend fun editar(id: Long, lote: LoteRequest): Resultado<LotePublicadoDto>
    suspend fun retirar(id: Long): Resultado<Unit>
    suspend fun metricas(idProveedor: Long): Resultado<MetricasProveedorDto>
}

class LoteRepositoryRemoto(
    private val api: LotesApiService = RetrofitClient.lotesApi
) : LoteRepository {

    override suspend fun publicar(lote: LoteRequest) = llamarApi(SERVICIO) { api.publicar(lote) }

    // Los lotes retirados (activo = false) no se muestran en el panel
    override suspend fun misLotes(idProveedor: Long) =
        llamarApi(SERVICIO) { api.misLotes(idProveedor) }.mapear { lista -> lista.filter { it.activo } }

    override suspend fun editar(id: Long, lote: LoteRequest) = llamarApi(SERVICIO) { api.editar(id, lote) }

    override suspend fun retirar(id: Long) = llamarApiSinCuerpo(SERVICIO) { api.retirar(id) }

    override suspend fun metricas(idProveedor: Long) = llamarApi(SERVICIO) { api.metricas(idProveedor) }

    companion object {
        const val SERVICIO = "ms-transacciones (puerto 8081)"
    }
}
