package cl.duoc.costostock.viewmodel

import app.cash.turbine.test
import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.data.network.VoucherApiService
import cl.duoc.costostock.data.room.ImpactoDao
import cl.duoc.costostock.data.room.VoucherDao
import cl.duoc.costostock.data.room.VoucherEntity
import cl.duoc.costostock.model.EstadoVoucher
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class VouchersViewModelTest : FunSpec({

    val testDispatcher = UnconfinedTestDispatcher()

    beforeSpec { Dispatchers.setMain(testDispatcher) }
    afterSpec { Dispatchers.resetMain() }

    fun daoCon(lista: List<VoucherEntity> = emptyList()): VoucherDao = mockk(relaxed = true) {
        every { obtenerTodosLosVouchers() } returns flowOf(lista)
    }

    test("convierte los vouchers de Room al modelo de la pantalla") {
        val dao = daoCon(listOf(TestDatos.voucherEntity(1, "PENDIENTE"), TestDatos.voucherEntity(2, "ENTREGADO")))
        val vm = VouchersViewModel(dao, mockk())

        // Turbine nos permite saltar al primer estado emitido limpiamente
        app.cash.turbine.turbineScope {
            vm.vouchers.test {
                val lista = awaitItem()

                // Ignoramos la emisión inicial vacía si ocurre
                val listaFinal = if (lista.isEmpty()) awaitItem() else lista

                listaFinal shouldHaveSize 2
                listaFinal[0].estadoVoucher shouldBe EstadoVoucher.PAGADO_LISTO_RETIRO
                listaFinal[1].estadoVoucher shouldBe EstadoVoucher.ENTREGADO
                listaFinal[0].codigoOrdenQR shouldBe "CS-1"
            }
        }
    }


    test("sincronizar reemplaza el historial local por el del servidor") {
        val dao = daoCon()
        val api = mockk<VoucherApiService>()

        // Retiramos Response.success() si su arquitectura lo requiere así, o lo dejamos si ApiService explícitamente retorna Response<T>
        coEvery { api.obtenerHistorialVouchers() } returns
                Response.success(listOf(TestDatos.voucherNetwork(), TestDatos.voucherNetwork(id = null, fechaEmision = null)))
        val guardados = slot<List<VoucherEntity>>()
        coEvery { dao.insertarVouchers(capture(guardados)) } returns Unit

        VouchersViewModel(dao, api).sincronizarHistorialVouchers()

        coVerify { dao.limpiarHistorial() }
        guardados.captured shouldHaveSize 2
        guardados.captured[0].codigoQr shouldBe "CS-ABC12345"
        guardados.captured[1].fechaEmision shouldBe ""
    }

    test("sincronizar no borra nada si el servidor no tiene vouchers, responde error o no hay red") {
        val dao = daoCon()
        val api = mockk<VoucherApiService>()
        val vm = VouchersViewModel(dao, api)

        coEvery { api.obtenerHistorialVouchers() } returns Response.success(emptyList())
        vm.sincronizarHistorialVouchers()
        coEvery { api.obtenerHistorialVouchers() } returns TestDatos.errorJson(500, "falla")
        vm.sincronizarHistorialVouchers()
        coEvery { api.obtenerHistorialVouchers() } throws IOException("sin red")
        vm.sincronizarHistorialVouchers()

        coVerify(exactly = 0) { dao.limpiarHistorial() }
    }

    test("guardarVoucherExitoso inserta en Room") {
        val dao = daoCon()
        val voucher = TestDatos.voucherEntity(5)
        VouchersViewModel(dao, mockk()).guardarVoucherExitoso(voucher)
        coVerify { dao.insertarVoucher(voucher) }
    }

    test("validar QR (POST /api/vouchers/validar) marca el voucher como entregado") {
        val dao = daoCon()
        val api = mockk<VoucherApiService>()
        coEvery { api.validarVoucher("CS-DEMO-0002", 1L) } returns
                Response.success(TestDatos.voucherNetwork(mayorEdad = true))
        var avisado = false
        val vm = VouchersViewModel(dao, api)

        vm.validarYEntregarVoucher(" CS-DEMO-0002 ", 1L) { avisado = true }

        val estado = vm.validacion.value.shouldBeInstanceOf<EstadoValidacion.Entregado>()
        estado.unidades shouldBe 2
        estado.requiereMayorEdad shouldBe true
        avisado shouldBe true
        coVerify { dao.insertarVoucher(match { it.estado == "ENTREGADO" }) }
    }

    test("la cámara lee el mismo QR muchas veces: solo se valida una vez hasta reiniciar") {
        val dao = daoCon()
        val api = mockk<VoucherApiService>()
        coEvery { api.validarVoucher(any(), any()) } returns Response.success(TestDatos.voucherNetwork())
        val vm = VouchersViewModel(dao, api)

        vm.validarYEntregarVoucher("CS-1", 1L)
        vm.validarYEntregarVoucher("CS-1", 1L)
        coVerify(exactly = 1) { api.validarVoucher("CS-1", 1L) }

        vm.reiniciarValidacion()
        vm.validacion.value shouldBe EstadoValidacion.Esperando
        vm.validarYEntregarVoucher("CS-1", 1L)
        coVerify(exactly = 2) { api.validarVoucher("CS-1", 1L) }
    }

    test("muestra el motivo de rechazo del servidor, código vacío o sin sesión de comercio") {
        val dao = daoCon()
        val api = mockk<VoucherApiService>()
        coEvery { api.validarVoucher("CS-OTRO", 1L) } returns
                TestDatos.errorJson(400, "Este voucher pertenece a otro comercio")
        val vm = VouchersViewModel(dao, api)

        vm.validarYEntregarVoucher("   ", 1L)
        vm.validacion.value shouldBe EstadoValidacion.Esperando

        vm.validarYEntregarVoucher("CS-1", null)
        vm.validacion.value shouldBe EstadoValidacion.Rechazado("Inicia sesión con una cuenta de comercio")

        vm.validarYEntregarVoucher("CS-OTRO", 1L)
        vm.validacion.value shouldBe EstadoValidacion.Rechazado("Este voucher pertenece a otro comercio")
    }

    test("mientras valida ignora otros códigos") {
        val dao = daoCon()
        val api = mockk<VoucherApiService>()
        val pendiente = CompletableDeferred<Response<cl.duoc.costostock.data.network.VoucherNetwork>>()
        coEvery { api.validarVoucher(any(), any()) } coAnswers { pendiente.await() }
        val vm = VouchersViewModel(dao, api)

        vm.validarYEntregarVoucher("CS-1", 1L)
        vm.validacion.value shouldBe EstadoValidacion.Validando
        vm.validarYEntregarVoucher("CS-2", 1L)
        pendiente.complete(Response.success(TestDatos.voucherNetwork()))

        coVerify(exactly = 0) { api.validarVoucher("CS-2", any()) }
    }

    test("la fábrica crea los ViewModel de vouchers e impacto y rechaza otros") {
        val factory = ModulosViewModelFactory(daoCon(), mockk<ImpactoDao>())
        factory.create(VouchersViewModel::class.java).shouldBeInstanceOf<VouchersViewModel>()
        factory.create(ImpactoViewModel::class.java).shouldBeInstanceOf<ImpactoViewModel>()
        shouldThrow<IllegalArgumentException> { factory.create(AuthViewModel::class.java) }
    }
})