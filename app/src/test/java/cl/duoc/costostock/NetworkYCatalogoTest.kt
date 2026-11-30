package cl.duoc.costostock

import cl.duoc.costostock.data.network.RetrofitInstance
import cl.duoc.costostock.data.network.VoucherNetwork
import cl.duoc.costostock.model.CategoriaProducto
import cl.duoc.costostock.model.EstadoLote
import cl.duoc.costostock.network.LoteOfertaDto
import cl.duoc.costostock.network.RetrofitClient
import cl.duoc.costostock.network.TransaccionesApiService
import cl.duoc.costostock.network.externa.OpenFoodFactsApiService
import cl.duoc.costostock.viewmodel.CatalogoViewModel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import java.time.LocalDateTime
import cl.duoc.costostock.data.network.RetrofitClient as RetrofitVouchers

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkYCatalogoTest : FunSpec({

    val scheduler = TestCoroutineScheduler()
    beforeSpec { Dispatchers.setMain(UnconfinedTestDispatcher(scheduler)) }
    afterSpec { Dispatchers.resetMain() }

    fun dto(
        categoria: String = "ABARROTES_ENVASADOS",
        precioNormal: Double = 3000.0,
        precioOferta: Double = 1500.0,
        stock: Int = 10,
        finOferta: String? = LocalDateTime.now().plusHours(2).toString(),
        fechaCaducidad: String? = LocalDateTime.now().plusDays(5).toString(),
        esAlcohol: Boolean = false,
        activo: Boolean = true,
        id: Long? = 1L
    ) = LoteOfertaDto(
        id = id, nombre = "Producto", descripcion = "Desc", categoria = categoria,
        precioNormal = precioNormal, precioOferta = precioOferta, stock = stock,
        latitud = -33.0, longitud = -71.6, finOferta = finOferta, fechaCaducidad = fechaCaducidad,
        kgCo2Evitado = 1.0, esAlcohol = esAlcohol, tiendaNombre = "Tienda", activo = activo, fotoBase64 = null
    )

    test("LoteOfertaDto calcula el estado del lote igual que el backend") {
        dto().toDomainModel().estadoActual shouldBe EstadoLote.OFERTA_ACTIVA
        dto(activo = false).toDomainModel().estadoActual shouldBe EstadoLote.CADUCADO_BLOQUEADO
        dto(stock = 0).toDomainModel().estadoActual shouldBe EstadoLote.AGOTADO_BLOQUEADO
        dto(precioOferta = 3000.0).toDomainModel().estadoActual shouldBe EstadoLote.PRECIO_NORMAL
        dto(finOferta = "fecha-mala").toDomainModel().estadoActual shouldBe EstadoLote.OFERTA_ACTIVA
    }

    test("LoteOfertaDto mapea categorías, imagen y comisión") {
        dto(categoria = "FERRETERÍA").toDomainModel().categoria shouldBe CategoriaProducto.FERRETERIA
        dto(categoria = "bebidas", esAlcohol = false).toDomainModel().categoria shouldBe CategoriaProducto.ABARROTES_ENVASADOS
        val vino = dto(categoria = "BEBIDAS", esAlcohol = true, id = null).toDomainModel()
        vino.categoria shouldBe CategoriaProducto.BEBIDAS_ALCOHOLICAS
        vino.idLote shouldBe 0L
        vino.urlsFotografiasActuales.first() shouldContain "http"
        dto(categoria = "FARMACIA").toDomainModel().urlsFotografiasActuales.first() shouldContain "profar"

        val lote = dto(precioOferta = 1500.0).toDomainModel()
        lote.comisionCostoStock shouldBe 150
        lote.montoLiquidoProveedor shouldBe 1350
    }

    test("CatalogoViewModel con el motor de tiempo real activo vuelve a filtrar cada segundo") {
        val api = mockk<TransaccionesApiService>()
        coEvery { api.obtenerCatalogo(any(), any(), any()) } returns
            listOf(dto(finOferta = LocalDateTime.now().plusSeconds(2).toString()))
        val vm = CatalogoViewModel(apiService = api, iniciarCicloTiempoReal = true)
        vm.lotesVisibles.value.first().estadoActual shouldBe EstadoLote.OFERTA_ACTIVA

        Thread.sleep(2_100)                 // la oferta termina en tiempo real
        scheduler.advanceTimeBy(1_001)      // y el motor se ejecuta otra vez
        scheduler.runCurrent()

        vm.lotesVisibles.value.first().estadoActual shouldBe EstadoLote.PRECIO_NORMAL
        vm.lotesVisibles.value.first().precioOfertaFinal shouldBe 3000
    }

    test("todas las instancias de Retrofit se crean con su URL base") {
        RetrofitClient.BASE_URL_TRANSACCIONES shouldBe "http://localhost:8081/"
        RetrofitClient.BASE_URL_USUARIOS shouldBe "http://localhost:8082/"
        RetrofitClient.lotesApi shouldNotBe null
        RetrofitClient.usuariosApi shouldNotBe null
        RetrofitClient.transaccionesApi shouldNotBe null
        RetrofitVouchers.voucherApi shouldNotBe null
        RetrofitInstance.api shouldNotBe null
        OpenFoodFactsApiService.CAMPOS shouldContain "environmental_score_data"
    }

    test("VoucherNetwork tiene valores por defecto para el POST de compra") {
        val v = VoucherNetwork()
        v.estado shouldBe "PENDIENTE"
        v.id shouldBe null
        v.copy(cantidadUnidades = 2).cantidadUnidades shouldBe 2
    }
})
