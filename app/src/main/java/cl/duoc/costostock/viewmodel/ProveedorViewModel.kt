package cl.duoc.costostock.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.costostock.model.CategoriaProducto
import cl.duoc.costostock.model.ResumenImpactoMetricas
import cl.duoc.costostock.network.LotePublicadoDto
import cl.duoc.costostock.network.LoteRequest
import cl.duoc.costostock.network.MetricasProveedorDto
import cl.duoc.costostock.repository.LoteRepository
import cl.duoc.costostock.repository.LoteRepositoryRemoto
import cl.duoc.costostock.repository.ProductoExternoRepository
import cl.duoc.costostock.repository.ProductoExternoRepositoryRemoto
import cl.duoc.costostock.repository.Resultado
import cl.duoc.costostock.util.bitmapABase64Jpeg
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.ParseException
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

enum class CampoLote { NOMBRE, DESCRIPCION, CATEGORIA, STOCK, MONTO, PRECIO_NORMAL, CADUCIDAD, VIGENCIA, FOTO, CODIGO_BARRAS }

data class PublicarLoteUiState(
    val nombreProducto: String = "",
    val descripcion: String = "",
    val categoria: CategoriaProducto? = null,
    val stockTexto: String = "",
    val montoLiquidoTexto: String = "",
    val precioNormalTexto: String = "",
    val caducidadTexto: String = "",
    val vigenciaHorasTexto: String = "",
    val codigoBarrasTexto: String = "",
    val fotoCapturada: Bitmap? = null,
    val fechaCapturaFotoMillis: Long? = null,
    val comision: Int = 0,
    val precioOfertaFinal: Int = 0,
    val errores: Map<CampoLote, String> = emptyMap(),
    val enviando: Boolean = false,
    val errorServidor: String? = null,
    val publicado: Boolean = false,
    val lotePublicado: LotePublicadoDto? = null,
    val buscandoProducto: Boolean = false,
    val mensajeProducto: String? = null
)

data class PanelProveedorUiState(
    val idProveedor: Long? = null,
    val nombreComercio: String = "Mi comercio",
    val estadoVerificacion: String? = null,
    val cargando: Boolean = false,
    val metricas: MetricasProveedorDto? = null,
    val lotes: List<LotePublicadoDto> = emptyList(),
    val error: String? = null,
    val mensaje: String? = null
) {
    val verificado: Boolean get() = estadoVerificacion == null || estadoVerificacion == "VALIDADO"
}

// Módulo 4 — Proveedor: publicar lote (POST), panel con mis lotes (GET), editar (PUT),
// retirar (DELETE) y métricas, todo contra ms-transacciones. Autocompletado con Open Food Facts.
class ProveedorViewModel(
    private val lotes: LoteRepository = LoteRepositoryRemoto(),
    private val productos: ProductoExternoRepository = ProductoExternoRepositoryRemoto(),
    private val codificarFoto: (Bitmap) -> String = { bitmapABase64Jpeg(it) },
    private val reloj: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    companion object {
        const val PORCENTAJE_COMISION = 0.10
        private val PALABRAS_FRESCAS = listOf(
            "fruta", "verdura", "carne", "pollo", "pescado", "marisco",
            "lechuga", "tomate", "palta", "fresco", "fresca"
        )
        private val FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }

    private val _publicarState = MutableStateFlow(PublicarLoteUiState())
    val publicarState: StateFlow<PublicarLoteUiState> = _publicarState.asStateFlow()

    private val _panelState = MutableStateFlow(PanelProveedorUiState())
    val panelState: StateFlow<PanelProveedorUiState> = _panelState.asStateFlow()

    // ---------------- sesión ----------------

    fun configurarSesion(idProveedor: Long?, nombreComercio: String?, estadoVerificacion: String?) {
        _panelState.update {
            it.copy(
                idProveedor = idProveedor,
                nombreComercio = nombreComercio?.takeIf { n -> n.isNotBlank() } ?: "Mi comercio",
                estadoVerificacion = estadoVerificacion
            )
        }
    }

    // ---------------- formulario "Publicar lote" ----------------

    fun onNombreChange(valor: String) = _publicarState.update {
        it.copy(nombreProducto = valor).sinError(CampoLote.NOMBRE)
    }

    fun onDescripcionChange(valor: String) = _publicarState.update {
        it.copy(descripcion = valor).sinError(CampoLote.DESCRIPCION)
    }

    fun onCategoriaChange(valor: CategoriaProducto) = _publicarState.update {
        it.copy(categoria = valor).sinError(CampoLote.CATEGORIA)
    }

    fun onStockChange(valor: String) = _publicarState.update {
        it.copy(stockTexto = valor.filter { c -> c.isDigit() }.take(6)).sinError(CampoLote.STOCK)
    }

    fun onMontoChange(valor: String) {
        val limpio = valor.filter { it.isDigit() }.take(9)
        val monto = limpio.toIntOrNull() ?: 0
        val comision = calcularComision(monto)
        _publicarState.update {
            it.copy(
                montoLiquidoTexto = limpio,
                comision = comision,
                precioOfertaFinal = if (monto > 0) monto + comision else 0
            ).sinError(CampoLote.MONTO)
        }
    }

    fun onPrecioNormalChange(valor: String) = _publicarState.update {
        it.copy(precioNormalTexto = valor.filter { c -> c.isDigit() }.take(9)).sinError(CampoLote.PRECIO_NORMAL)
    }

    fun onCaducidadChange(valor: String) = _publicarState.update {
        it.copy(caducidadTexto = valor.filter { c -> c.isDigit() || c == '/' }.take(10)).sinError(CampoLote.CADUCIDAD)
    }

    fun onVigenciaChange(valor: String) = _publicarState.update {
        it.copy(vigenciaHorasTexto = valor.filter { c -> c.isDigit() }.take(4)).sinError(CampoLote.VIGENCIA)
    }

    fun onCodigoBarrasChange(valor: String) = _publicarState.update {
        it.copy(codigoBarrasTexto = valor.filter { c -> c.isDigit() }.take(14), mensajeProducto = null)
            .sinError(CampoLote.CODIGO_BARRAS)
    }

    fun onFotoCapturada(bitmap: Bitmap) = _publicarState.update {
        it.copy(fotoCapturada = bitmap, fechaCapturaFotoMillis = reloj()).sinError(CampoLote.FOTO)
    }

    fun calcularComision(montoLiquido: Int): Int = (montoLiquido * PORCENTAJE_COMISION).roundToInt()

    fun validarLote(s: PublicarLoteUiState): Map<CampoLote, String> {
        val errores = mutableMapOf<CampoLote, String>()
        if (s.nombreProducto.isBlank()) {
            errores[CampoLote.NOMBRE] = "El nombre del producto es obligatorio"
        } else if (esAlimentoFresco(s.nombreProducto)) {
            errores[CampoLote.NOMBRE] = "No se permiten alimentos frescos"
        }

        if (s.descripcion.isBlank()) errores[CampoLote.DESCRIPCION] = "La descripción es obligatoria"
        if (s.categoria == null) errores[CampoLote.CATEGORIA] = "Seleccione una categoría"

        val stock = s.stockTexto.toIntOrNull()
        if (stock == null) errores[CampoLote.STOCK] = "El stock es obligatorio"
        else if (stock <= 0) errores[CampoLote.STOCK] = "El stock debe ser mayor a 0"

        val monto = s.montoLiquidoTexto.toIntOrNull()
        if (monto == null) errores[CampoLote.MONTO] = "El monto líquido es obligatorio"
        else if (monto <= 0) errores[CampoLote.MONTO] = "El monto líquido debe ser mayor a 0"

        val precioNormal = s.precioNormalTexto.toIntOrNull()
        if (precioNormal == null) errores[CampoLote.PRECIO_NORMAL] = "El precio normal es obligatorio"
        else if (precioNormal <= 0) errores[CampoLote.PRECIO_NORMAL] = "El precio normal debe ser mayor a 0"
        else if (s.precioOfertaFinal > 0 && precioNormal <= s.precioOfertaFinal)
            errores[CampoLote.PRECIO_NORMAL] = "Debe ser mayor al precio de oferta (${s.precioOfertaFinal})"

        if (s.caducidadTexto.isBlank()) {
            errores[CampoLote.CADUCIDAD] = "La fecha de caducidad es obligatoria"
        } else {
            val fecha = parsearFecha(s.caducidadTexto)
            if (fecha == null) errores[CampoLote.CADUCIDAD] = "Use el formato dd/mm/aaaa"
            else if (fecha <= reloj()) errores[CampoLote.CADUCIDAD] = "La fecha debe ser futura"
        }

        val vigencia = s.vigenciaHorasTexto.toIntOrNull()
        if (vigencia == null) errores[CampoLote.VIGENCIA] = "La vigencia de la promoción es obligatoria"
        else if (vigencia <= 0) errores[CampoLote.VIGENCIA] = "La vigencia debe ser mayor a 0 horas"

        if (s.codigoBarrasTexto.isNotEmpty() && !ProductoExternoRepositoryRemoto.esCodigoValido(s.codigoBarrasTexto)) {
            errores[CampoLote.CODIGO_BARRAS] = "El código de barras debe tener entre 8 y 14 dígitos"
        }

        if (s.fotoCapturada == null) errores[CampoLote.FOTO] = "Debe tomar una foto actual del lote"

        return errores
    }

    private fun parsearFecha(texto: String): Long? = try {
        SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false }.parse(texto)?.time
    } catch (e: ParseException) {
        null
    }

    private fun esAlimentoFresco(nombre: String): Boolean {
        val texto = nombre.lowercase()
        return PALABRAS_FRESCAS.any { texto.contains(it) }
    }

    // POST /api/lotes. Devuelve false si el formulario tiene errores locales.
    fun publicarLote(): Boolean {
        val s = _publicarState.value
        if (s.enviando) return false
        val errores = validarLote(s)
        if (errores.isNotEmpty()) {
            _publicarState.update { it.copy(errores = errores, publicado = false) }
            return false
        }
        val idProveedor = _panelState.value.idProveedor
        if (idProveedor == null) {
            _publicarState.update { it.copy(errorServidor = "Inicia sesión con una cuenta de comercio para publicar") }
            return false
        }

        val request = LoteRequest(
            idProveedor = idProveedor,
            nombre = s.nombreProducto.trim(),
            descripcion = s.descripcion.trim(),
            categoria = s.categoria!!.name,
            stock = s.stockTexto.toInt(),
            montoLiquido = s.montoLiquidoTexto.toInt(),
            precioNormal = s.precioNormalTexto.toInt(),
            fechaCaducidad = s.caducidadTexto,
            vigenciaHoras = s.vigenciaHorasTexto.toInt(),
            codigoBarras = s.codigoBarrasTexto.ifBlank { null },
            fotoBase64 = codificarFoto(s.fotoCapturada!!)
        )

        _publicarState.update { it.copy(enviando = true, errorServidor = null, errores = emptyMap()) }
        viewModelScope.launch {
            when (val r = lotes.publicar(request)) {
                is Resultado.Exito -> {
                    _publicarState.update { it.copy(enviando = false, publicado = true, lotePublicado = r.datos) }
                    cargarPanel()
                }
                is Resultado.Error -> _publicarState.update { it.copy(enviando = false, errorServidor = r.mensaje) }
            }
        }
        return true
    }

    // API externa: con el código de barras se completan nombre y descripción del lote
    fun autocompletarDesdeCodigo() {
        val codigo = _publicarState.value.codigoBarrasTexto
        if (!ProductoExternoRepositoryRemoto.esCodigoValido(codigo)) {
            _publicarState.update {
                it.copy(errores = it.errores + (CampoLote.CODIGO_BARRAS to "El código de barras debe tener entre 8 y 14 dígitos"))
            }
            return
        }
        _publicarState.update { it.copy(buscandoProducto = true, mensajeProducto = null) }
        viewModelScope.launch {
            when (val r = productos.buscar(codigo)) {
                is Resultado.Exito -> {
                    val p = r.datos
                    _publicarState.update {
                        it.copy(
                            buscandoProducto = false,
                            nombreProducto = p.nombre,
                            descripcion = it.descripcion.ifBlank { p.descripcionSugerida },
                            mensajeProducto = "Datos de Open Food Facts: ${p.nombre}. ${p.huellaTexto}",
                            errores = it.errores - CampoLote.NOMBRE - CampoLote.DESCRIPCION
                        )
                    }
                }
                is Resultado.Error -> _publicarState.update {
                    it.copy(buscandoProducto = false, mensajeProducto = r.mensaje)
                }
            }
        }
    }

    fun reiniciarFormulario() {
        _publicarState.value = PublicarLoteUiState()
    }

    private fun PublicarLoteUiState.sinError(campo: CampoLote) =
        copy(errores = errores - campo, publicado = false, errorServidor = null)

    // ---------------- panel del comercio ----------------

    // GET /api/proveedores/{id}/metricas  +  GET /api/lotes?idProveedor={id}
    fun cargarPanel() {
        val id = _panelState.value.idProveedor ?: run {
            _panelState.update { it.copy(error = "No hay un comercio con sesión iniciada") }
            return
        }
        _panelState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            val metricas = lotes.metricas(id)
            val misLotes = lotes.misLotes(id)
            _panelState.update {
                it.copy(
                    cargando = false,
                    metricas = metricas.datosOrNull ?: it.metricas,
                    lotes = misLotes.datosOrNull ?: it.lotes,
                    error = metricas.errorOrNull ?: misLotes.errorOrNull
                )
            }
        }
    }

    // DELETE /api/lotes/{id}
    fun retirarLote(idLote: Long) {
        viewModelScope.launch {
            when (val r = lotes.retirar(idLote)) {
                is Resultado.Exito -> {
                    _panelState.update {
                        it.copy(lotes = it.lotes.filterNot { l -> l.id == idLote }, mensaje = "Lote retirado del catálogo")
                    }
                    cargarPanel()
                }
                is Resultado.Error -> _panelState.update { it.copy(error = r.mensaje) }
            }
        }
    }

    // PUT /api/lotes/{id}: el comercio actualiza stock y monto líquido; el resto se mantiene
    fun editarLote(lote: LotePublicadoDto, nuevoStock: Int, nuevoMontoLiquido: Int) {
        val id = _panelState.value.idProveedor ?: return
        if (nuevoStock <= 0 || nuevoMontoLiquido <= 0) {
            _panelState.update { it.copy(error = "Stock y monto deben ser mayores a 0") }
            return
        }
        val request = LoteRequest(
            idProveedor = id,
            nombre = lote.nombre,
            descripcion = lote.descripcion ?: lote.nombre,
            categoria = lote.categoria,
            stock = nuevoStock,
            montoLiquido = nuevoMontoLiquido,
            precioNormal = lote.precioNormal,
            fechaCaducidad = fechaParaServidor(lote.fechaCaducidad),
            vigenciaHoras = horasRestantes(lote.finOferta),
            codigoBarras = lote.codigoBarras
        )
        viewModelScope.launch {
            when (val r = lotes.editar(lote.id, request)) {
                is Resultado.Exito -> {
                    _panelState.update {
                        it.copy(lotes = it.lotes.map { l -> if (l.id == lote.id) r.datos else l }, mensaje = "Lote actualizado")
                    }
                    cargarPanel()
                }
                is Resultado.Error -> _panelState.update { it.copy(error = r.mensaje) }
            }
        }
    }

    fun limpiarMensajes() = _panelState.update { it.copy(error = null, mensaje = null) }

    // Resumen para las tarjetas del panel
    fun resumenImpacto(): ResumenImpactoMetricas {
        val m = _panelState.value.metricas
        return ResumenImpactoMetricas(
            totalKgCo2Evitado = m?.totalKgCo2Evitado ?: 0.0,
            equivalenciaArbolesPlantados = m?.equivalenciaArbolesPlantados ?: 0,
            totalLotesVendidosOComprados = m?.totalLotesVendidosOComprados ?: 0,
            montoLiquidoTotalAcumulado = m?.montoLiquidoTotalAcumulado ?: 0
        )
    }

    // "2026-12-31T23:59:00" -> "31/12/2026" (formato del formulario)
    internal fun fechaParaServidor(iso: String?): String = try {
        LocalDate.parse(iso!!.take(10)).format(FORMATO_FECHA)
    } catch (e: Exception) {
        LocalDate.now().plusDays(1).format(FORMATO_FECHA)
    }

    // Mantiene la vigencia que le quedaba a la oferta (mínimo 1 hora)
    internal fun horasRestantes(finOfertaIso: String?): Int = try {
        val fin = LocalDateTime.parse(finOfertaIso!!.take(19))
        val horas = Duration.between(LocalDateTime.now(), fin).toHours()
        horas.coerceAtLeast(1).toInt()
    } catch (e: Exception) {
        1
    }
}
