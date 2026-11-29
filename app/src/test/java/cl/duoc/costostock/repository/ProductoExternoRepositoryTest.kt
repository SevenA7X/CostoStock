package cl.duoc.costostock.repository

import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.network.externa.OffAgribalyse
import cl.duoc.costostock.network.externa.OffDatosAmbientales
import cl.duoc.costostock.network.externa.OffProducto
import cl.duoc.costostock.network.externa.OffRespuesta
import cl.duoc.costostock.network.externa.OpenFoodFactsApiService
import cl.duoc.costostock.network.externa.OpenFoodFactsClient
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import retrofit2.Response

class ProductoExternoRepositoryTest : FunSpec({

    val nutella = OffProducto(
        nombre = " Nutella ",
        marca = "Ferrero, Nutella",
        cantidad = "400 g",
        categorias = "Desayunos, Untables, Cremas de cacao, Avellanas",
        imagenUrl = "https://images.openfoodfacts.org/nutella.jpg",
        nutriScore = "E",
        ecoScore = "d",
        datosAmbientales = OffDatosAmbientales(OffAgribalyse(5.3456))
    )

    test("valida el código de barras antes de llamar a la API externa") {
        val api = mockk<OpenFoodFactsApiService>()
        val repo = ProductoExternoRepositoryRemoto(api)

        repo.buscar("123") shouldBe Resultado.Error("El código de barras debe tener entre 8 y 14 dígitos")
        repo.buscar("12345678ABC") shouldBe Resultado.Error("El código de barras debe tener entre 8 y 14 dígitos")
        coVerify(exactly = 0) { api.buscarProducto(any(), any()) }
    }

    test("traduce la respuesta de Open Food Facts al dominio de CostoStock") {
        val api = mockk<OpenFoodFactsApiService>()
        coEvery { api.buscarProducto("3017620422003", any()) } returns Response.success(OffRespuesta(1, nutella))

        val p = ProductoExternoRepositoryRemoto(api).buscar(" 3017620422003 ").datosOrNull!!

        p.nombre shouldBe "Nutella"
        p.marca shouldBe "Ferrero"
        p.cantidad shouldBe "400 g"
        p.categorias shouldBe "Desayunos, Untables, Cremas de cacao"
        p.nutriScore shouldBe "e"
        p.ecoScore shouldBe "d"
        p.kgCo2PorKg shouldBe 5.35
        p.huellaTexto shouldBe "5,35 kg CO₂e por kg"
        p.descripcionSugerida shouldBe "Ferrero · 400 g"
        p.imagenUrl shouldNotBe null
    }

    test("tolera productos con datos incompletos") {
        val api = mockk<OpenFoodFactsApiService>()
        val incompleto = OffProducto(null, " ", "", null, "", "x", "a-plus", null)
        coEvery { api.buscarProducto(any(), any()) } returns Response.success(OffRespuesta(1, incompleto))

        val p = ProductoExternoRepositoryRemoto(api).buscar("12345678").datosOrNull!!

        p.nombre shouldBe "Producto 12345678"
        p.marca shouldBe null
        p.cantidad shouldBe null
        p.imagenUrl shouldBe null
        p.nutriScore shouldBe null          // nota no válida
        p.ecoScore shouldBe "a-plus"
        p.huellaTexto shouldBe "Sin dato de huella de carbono"
        p.descripcionSugerida shouldBe "Producto 12345678"
    }

    test("status 0, producto vacío o HTTP 404 significan 'no encontrado'") {
        val api = mockk<OpenFoodFactsApiService>()
        coEvery { api.buscarProducto("11111111", any()) } returns Response.success(OffRespuesta(0, null))
        coEvery { api.buscarProducto("22222222", any()) } returns Response.success(OffRespuesta(1, null))
        coEvery { api.buscarProducto("33333333", any()) } returns TestDatos.errorTexto(404, "not found")
        val repo = ProductoExternoRepositoryRemoto(api)

        for (codigo in listOf("11111111", "22222222", "33333333")) {
            repo.buscar(codigo) shouldBe Resultado.Error("El producto $codigo no está registrado en Open Food Facts", 404)
        }
    }

    test("otros errores de la API externa se informan tal cual") {
        val api = mockk<OpenFoodFactsApiService>()
        coEvery { api.buscarProducto(any(), any()) } returns TestDatos.errorTexto(503, "busy")

        ProductoExternoRepositoryRemoto(api).buscar("3017620422003")
            .shouldBeInstanceOf<Resultado.Error>().codigoHttp shouldBe 503
    }

    test("el cliente de la API externa usa una instancia de Retrofit propia") {
        OpenFoodFactsClient.BASE_URL shouldBe "https://world.openfoodfacts.org/"
        OpenFoodFactsClient.api shouldNotBe null
        ProductoExternoRepositoryRemoto.esCodigoValido("3017620422003") shouldBe true
    }
})
