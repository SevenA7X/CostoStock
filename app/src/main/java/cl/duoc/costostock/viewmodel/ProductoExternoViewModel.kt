package cl.duoc.costostock.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.costostock.repository.ProductoExterno
import cl.duoc.costostock.repository.ProductoExternoRepository
import cl.duoc.costostock.repository.ProductoExternoRepositoryRemoto
import cl.duoc.costostock.repository.Resultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProductoExternoUiState(
    val codigo: String = "",
    val cargando: Boolean = false,
    val producto: ProductoExterno? = null,
    val error: String? = null,
    val historial: List<ProductoExterno> = emptyList()
)

// Pantalla "Consultar producto": consume la API externa Open Food Facts con Retrofit
class ProductoExternoViewModel(
    private val repositorio: ProductoExternoRepository = ProductoExternoRepositoryRemoto()
) : ViewModel() {

    companion object {
        // Códigos de ejemplo que existen en Open Food Facts
        val EJEMPLOS = listOf(
            "3017620422003" to "Nutella",
            "5449000000996" to "Coca-Cola",
            "8000500310427" to "Galletas Nutella"
        )
        const val MAX_HISTORIAL = 5
    }

    private val _uiState = MutableStateFlow(ProductoExternoUiState())
    val uiState: StateFlow<ProductoExternoUiState> = _uiState.asStateFlow()

    fun onCodigoChange(valor: String) = _uiState.update {
        it.copy(codigo = valor.filter { c -> c.isDigit() }.take(14), error = null)
    }

    fun usarEjemplo(codigo: String) {
        onCodigoChange(codigo)
        buscar()
    }

    fun buscar() {
        val codigo = _uiState.value.codigo
        if (_uiState.value.cargando) return
        if (!ProductoExternoRepositoryRemoto.esCodigoValido(codigo)) {
            _uiState.update { it.copy(error = "Ingresa un código de barras de 8 a 14 dígitos", producto = null) }
            return
        }
        _uiState.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = repositorio.buscar(codigo)) {
                is Resultado.Exito -> _uiState.update {
                    it.copy(
                        cargando = false,
                        producto = r.datos,
                        historial = (listOf(r.datos) + it.historial.filterNot { h -> h.codigoBarras == r.datos.codigoBarras })
                            .take(MAX_HISTORIAL)
                    )
                }
                is Resultado.Error -> _uiState.update { it.copy(cargando = false, producto = null, error = r.mensaje) }
            }
        }
    }

    fun limpiar() = _uiState.update { it.copy(codigo = "", producto = null, error = null) }
}
