package cl.duoc.costostock

import cl.duoc.costostock.data.network.VoucherNetwork
import cl.duoc.costostock.data.room.VoucherEntity
import cl.duoc.costostock.network.LotePublicadoDto
import cl.duoc.costostock.network.MetricasProveedorDto
import cl.duoc.costostock.network.ProveedorDto
import cl.duoc.costostock.network.UsuarioDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

// Datos de prueba compartidos por las pruebas unitarias
object TestDatos {

    fun <T> errorJson(codigo: Int, mensaje: String): Response<T> =
        Response.error(codigo, "{\"error\":\"$mensaje\"}".toResponseBody("application/json".toMediaType()))

    fun <T> errorTexto(codigo: Int, cuerpo: String): Response<T> =
        Response.error(codigo, cuerpo.toResponseBody("text/plain".toMediaType()))

    fun usuario(
        rol: String = "COMPRADOR",
        nombre: String? = "Test Duoc",
        idProveedor: Long? = null,
        estado: String? = null
    ) = UsuarioDto(
        id = 1L,
        nombre = nombre,
        email = "test@duocuc.cl",
        rol = rol,
        activo = true,
        idProveedor = idProveedor,
        nombreComercio = if (idProveedor != null) "Minimarket Demo" else null,
        estadoVerificacion = estado
    )

    fun proveedor(estado: String = "VALIDADO") = ProveedorDto(
        id = 4L,
        idUsuario = 9L,
        rutComercial = "76123456-0",
        razonSocial = "Comercial Puerto SpA",
        nombreFantasia = "Puerto",
        correo = "puerto@costostock.cl",
        estadoVerificacion = estado,
        validadoPorAdminWeb = estado == "VALIDADO"
    )

    fun lote(
        id: Long = 1L,
        activo: Boolean = true,
        stock: Int = 10,
        fuente: String? = "ESTIMACION_CATEGORIA",
        finOferta: String? = "2099-01-01T10:00:00",
        fechaCaducidad: String? = "2099-12-31T23:59:00",
        descripcion: String? = "Pack sellado",
        codigoBarras: String? = null
    ) = LotePublicadoDto(
        id = id,
        idProveedor = 1L,
        nombre = "Arroz pack x6",
        descripcion = descripcion,
        categoria = "ABARROTES_ENVASADOS",
        precioNormal = 9000,
        precioOferta = 5500,
        montoLiquido = 5000,
        comisionCostoStock = 500,
        stock = stock,
        finOferta = finOferta,
        fechaCaducidad = fechaCaducidad,
        kgCo2Evitado = 1.2,
        fuenteCo2 = fuente,
        codigoBarras = codigoBarras,
        marca = null,
        activo = activo,
        estado = "OFERTA_ACTIVA"
    )

    fun metricas() = MetricasProveedorDto(
        idProveedor = 1L,
        lotesPublicados = 3,
        lotesActivos = 2,
        vouchersPendientes = 2,
        vouchersEntregados = 1,
        totalLotesVendidosOComprados = 1,
        unidadesVendidas = 2,
        ventasBrutasTotales = 11550,
        ventasMesActual = 11550,
        montoLiquidoTotalAcumulado = 10000,
        comisionCostoStockTotal = 1000,
        totalKgCo2Evitado = 42.0,
        equivalenciaArbolesPlantados = 2
    )

    fun voucherNetwork(
        id: Long? = 7L,
        estado: String = "ENTREGADO",
        mayorEdad: Boolean = false,
        fechaEmision: String? = "2026-11-20T10:00:00"
    ) = VoucherNetwork(
        id = id,
        codigoQr = "CS-ABC12345",
        idTransaccionPago = "RES-1",
        idLote = 1L,
        idProveedor = 1L,
        compradorNombre = "Ana",
        compradorEmail = "ana@correo.cl",
        cantidadUnidades = 2,
        montoTotalPagado = 11550.0,
        kgCo2Evitado = 2.4,
        requiereVerificacionMayorEdad = mayorEdad,
        estado = estado,
        fechaEmision = fechaEmision
    )

    fun voucherEntity(
        id: Long,
        estado: String = "PENDIENTE",
        kg: Double = 1.0,
        monto: Double = 1000.0,
        idProveedor: Long = 1L
    ) = VoucherEntity(
        id = id,
        codigoQr = "CS-$id",
        idTransaccionPago = "TX-$id",
        idLote = id,
        idProveedor = idProveedor,
        compradorNombre = "Ana",
        compradorEmail = "ana@correo.cl",
        cantidadUnidades = 1,
        montoTotalPagado = monto,
        kgCo2Evitado = kg,
        requiereVerificacionMayorEdad = false,
        estado = estado,
        fechaEmision = "2026-11-20"
    )
}
