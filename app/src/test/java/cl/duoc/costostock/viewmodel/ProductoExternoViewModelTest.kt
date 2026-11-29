package cl.duoc.costostock.viewmodel

import cl.duoc.costostock.repository.ProductoExterno
import cl.duoc.costostock.repository.ProductoExternoRepository
import cl.duoc.costostock.repository.Resultado
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class ProductoExternoViewModelTest : FunSpec({

    beforeSpec { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterSpec { Dispatchers.resetMain() }

    fun producto(codigo: String, nombre: String) = ProductoExterno(
        codigoBarras = codigo, nombre = nombre, marca = null, cantidad = null, categorias = null,
        imagenUrl = null, nutriScore = "a", ecoScore = "b", kgCo2PorKg = 1.0
    )

    test("el código solo admite dígitos, máximo 14") {
        val vm = ProductoExternoViewModel(mockk())
        vm.onCodigoChange("3017-6204-2200-3999")
        vm.uiState.value.codigo shouldBe "30176204220039"
    }

    test("buscar muestra el producto devuelto por Open Food Facts") {
        val repo = mockk<ProductoExternoRepository>()
        coEvery { repo.buscar("3017620422003") } returns Resultado.Exito(producto("3017620422003", "Nutella"))
        val vm = ProductoExternoViewModel(repo)

        vm.onCodigoChange("3017620422003")
        vm.buscar()

        vm.uiState.value.cargando shouldBe false
        vm.uiState.value.producto?.nombre shouldBe "Nutella"
        vm.uiState.value.error shouldBe null
        vm.uiState.value.historial shouldHaveSize 1
    }

    test("los ejemplos buscan de inmediato y el historial no repite ni pasa de 5") {
        val repo = mockk<ProductoExternoRepository>()
        coEvery { repo.buscar(any()) } answers { Resultado.Exito(producto(firstArg(), "P-${firstArg<String>()}")) }
        val vm = ProductoExternoViewModel(repo)

        ProductoExternoViewModel.EJEMPLOS.forEach { (codigo, _) -> vm.usarEjemplo(codigo) }
        vm.usarEjemplo(ProductoExternoViewModel.EJEMPLOS.first().first)
        vm.uiState.value.historial shouldHaveSize 3
        vm.uiState.value.historial.first().codigoBarras shouldBe ProductoExternoViewModel.EJEMPLOS.first().first

        listOf("11111111", "22222222", "33333333").forEach { vm.usarEjemplo(it) }
        vm.uiState.value.historial shouldHaveSize ProductoExternoViewModel.MAX_HISTORIAL
    }

    test("código inválido no llama a la API y muestra un mensaje") {
        val repo = mockk<ProductoExternoRepository>()
        val vm = ProductoExternoViewModel(repo)

        vm.onCodigoChange("123")
        vm.buscar()

        vm.uiState.value.error shouldBe "Ingresa un código de barras de 8 a 14 dígitos"
        coVerify(exactly = 0) { repo.buscar(any()) }

        vm.onCodigoChange("1234")
        vm.uiState.value.error shouldBe null
    }

    test("un producto no encontrado muestra el error y limpia el resultado anterior") {
        val repo = mockk<ProductoExternoRepository>()
        coEvery { repo.buscar("3017620422003") } returns Resultado.Exito(producto("3017620422003", "Nutella"))
        coEvery { repo.buscar("12345678") } returns Resultado.Error("El producto 12345678 no está registrado", 404)
        val vm = ProductoExternoViewModel(repo)
        vm.usarEjemplo("3017620422003")

        vm.usarEjemplo("12345678")

        vm.uiState.value.producto shouldBe null
        vm.uiState.value.error shouldBe "El producto 12345678 no está registrado"

        vm.limpiar()
        vm.uiState.value.codigo shouldBe ""
        vm.uiState.value.error shouldBe null
    }

    test("ignora búsquedas mientras otra está en curso") {
        val repo = mockk<ProductoExternoRepository>()
        val pendiente = CompletableDeferred<Resultado<ProductoExterno>>()
        coEvery { repo.buscar(any()) } coAnswers { pendiente.await() }
        val vm = ProductoExternoViewModel(repo)
        vm.onCodigoChange("3017620422003")

        vm.buscar()
        vm.uiState.value.cargando shouldBe true
        vm.buscar()
        pendiente.complete(Resultado.Exito(producto("3017620422003", "Nutella")))

        coVerify(exactly = 1) { repo.buscar(any()) }
        vm.uiState.value.cargando shouldBe false
    }
})
