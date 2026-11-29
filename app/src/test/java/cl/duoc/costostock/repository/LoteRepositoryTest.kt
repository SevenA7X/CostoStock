package cl.duoc.costostock.repository

import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.network.LoteRequest
import cl.duoc.costostock.network.LotesApiService
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import retrofit2.Response

class LoteRepositoryTest : FunSpec({

    val request = LoteRequest(
        idProveedor = 1L, nombre = "Arroz", descripcion = "Pack", categoria = "ABARROTES_ENVASADOS",
        stock = 5, montoLiquido = 5000, precioNormal = 9000, fechaCaducidad = "31/12/2099", vigenciaHoras = 4
    )

    test("publicar hace POST /api/lotes y devuelve el lote creado") {
        val api = mockk<LotesApiService>()
        coEvery { api.publicar(request) } returns Response.success(201, TestDatos.lote())

        val r = LoteRepositoryRemoto(api).publicar(request)

        r.shouldBeInstanceOf<Resultado.Exito<*>>()
        coVerify { api.publicar(request) }
    }

    test("publicar devuelve la regla de negocio que rechazó el backend (RF-04)") {
        val api = mockk<LotesApiService>()
        coEvery { api.publicar(any()) } returns
            TestDatos.errorJson(400, "RF-04: CostoStock no permite publicar alimentos frescos")

        LoteRepositoryRemoto(api).publicar(request) shouldBe
            Resultado.Error("RF-04: CostoStock no permite publicar alimentos frescos", 400)
    }

    test("misLotes oculta los lotes retirados (activo = false)") {
        val api = mockk<LotesApiService>()
        coEvery { api.misLotes(1L) } returns Response.success(
            listOf(TestDatos.lote(id = 1), TestDatos.lote(id = 2, activo = false), TestDatos.lote(id = 3))
        )

        val lista = LoteRepositoryRemoto(api).misLotes(1L).datosOrNull!!
        lista shouldHaveSize 2
        lista.map { it.id } shouldBe listOf(1L, 3L)
    }

    test("editar hace PUT /api/lotes/{id}") {
        val api = mockk<LotesApiService>()
        coEvery { api.editar(9L, request) } returns Response.success(TestDatos.lote(id = 9))

        LoteRepositoryRemoto(api).editar(9L, request).datosOrNull!!.id shouldBe 9L
    }

    test("retirar acepta 204 No Content y propaga el 404") {
        val api = mockk<LotesApiService>()
        coEvery { api.retirar(1L) } returns Response.success(204, Unit)
        coEvery { api.retirar(99L) } returns TestDatos.errorJson(404, "No existe el lote con id 99")

        val repo = LoteRepositoryRemoto(api)
        repo.retirar(1L) shouldBe Resultado.Exito(Unit)
        repo.retirar(99L) shouldBe Resultado.Error("No existe el lote con id 99", 404)
    }

    test("metricas hace GET /api/proveedores/{id}/metricas") {
        val api = mockk<LotesApiService>()
        coEvery { api.metricas(1L) } returns Response.success(TestDatos.metricas())

        LoteRepositoryRemoto(api).metricas(1L).datosOrNull!!.totalKgCo2Evitado shouldBe 42.0
    }
})
