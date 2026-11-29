package cl.duoc.costostock.repository

import cl.duoc.costostock.network.externa.OffProducto
import cl.duoc.costostock.network.externa.OpenFoodFactsApiService
import cl.duoc.costostock.network.externa.OpenFoodFactsClient
import kotlin.math.roundToInt

// Producto de Open Food Facts ya traducido al dominio de CostoStock
data class ProductoExterno(
    val codigoBarras: String,
    val nombre: String,
    val marca: String?,
    val cantidad: String?,
    val categorias: String?,
    val imagenUrl: String?,
    val nutriScore: String?,      // a..e
    val ecoScore: String?,        // a-plus, a..f
    val kgCo2PorKg: Double?       // huella de carbono por kg de producto (Agribalyse)
) {
    // Texto para la UI: "2,35 kg CO₂e por kg"
    val huellaTexto: String
        get() = kgCo2PorKg?.let { "%.2f kg CO₂e por kg".format(java.util.Locale.forLanguageTag("es-CL"), it) }
            ?: "Sin dato de huella de carbono"

    val descripcionSugerida: String
        get() = listOfNotNull(marca, cantidad).joinToString(" · ").ifBlank { nombre }

    companion object {
        fun de(codigo: String, p: OffProducto) = ProductoExterno(
            codigoBarras = codigo,
            nombre = p.nombre?.trim()?.takeIf { it.isNotEmpty() } ?: "Producto $codigo",
            marca = p.marca?.split(",")?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
            cantidad = p.cantidad?.takeIf { it.isNotBlank() },
            categorias = p.categorias?.split(",")?.take(3)?.joinToString(", ") { it.trim() }?.takeIf { it.isNotBlank() },
            imagenUrl = p.imagenUrl?.takeIf { it.isNotBlank() },
            nutriScore = p.nutriScore?.lowercase()?.takeIf { it in NOTAS_VALIDAS },
            ecoScore = p.ecoScore?.lowercase()?.takeIf { it in NOTAS_ECO_VALIDAS },
            kgCo2PorKg = p.datosAmbientales?.agribalyse?.co2Total?.let { (it * 100).roundToInt() / 100.0 }
        )

        private val NOTAS_VALIDAS = setOf("a", "b", "c", "d", "e")
        private val NOTAS_ECO_VALIDAS = NOTAS_VALIDAS + setOf("a-plus", "f")
    }
}

interface ProductoExternoRepository {
    suspend fun buscar(codigoBarras: String): Resultado<ProductoExterno>
}

// Consume la API externa directamente (sin pasar por los microservicios propios)
class ProductoExternoRepositoryRemoto(
    private val api: OpenFoodFactsApiService = OpenFoodFactsClient.api
) : ProductoExternoRepository {

    override suspend fun buscar(codigoBarras: String): Resultado<ProductoExterno> {
        val codigo = codigoBarras.trim()
        if (!esCodigoValido(codigo)) {
            return Resultado.Error("El código de barras debe tener entre 8 y 14 dígitos")
        }
        val respuesta = llamarApi(SERVICIO) { api.buscarProducto(codigo) }
        return when (respuesta) {
            is Resultado.Error ->
                if (respuesta.codigoHttp == 404) noEncontrado(codigo) else respuesta
            is Resultado.Exito -> {
                val producto = respuesta.datos.product
                if (respuesta.datos.status != 1 || producto == null) noEncontrado(codigo)
                else Resultado.Exito(ProductoExterno.de(codigo, producto))
            }
        }
    }

    private fun noEncontrado(codigo: String) =
        Resultado.Error("El producto $codigo no está registrado en Open Food Facts", 404)

    companion object {
        const val SERVICIO = "Open Food Facts"
        fun esCodigoValido(codigo: String) = codigo.length in 8..14 && codigo.all { it.isDigit() }
    }
}
