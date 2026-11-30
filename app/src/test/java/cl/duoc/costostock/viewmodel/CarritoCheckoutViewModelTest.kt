package cl.duoc.costostock.viewmodel

import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.data.network.VoucherApiService
import cl.duoc.costostock.data.network.VoucherNetwork
import cl.duoc.costostock.data.room.VoucherDao
import cl.duoc.costostock.model.CategoriaProducto
import cl.duoc.costostock.network.LoteOfertaDto
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CarritoCheckoutViewModelTest : FunSpec({

    val scheduler = TestCoroutineScheduler()
    beforeSpec { Dispatchers.setMain(UnconfinedTestDispatcher(scheduler)) }
    afterSpec { Dispatchers.resetMain() }

    fun loteDto(categoria: String, alcohol: Boolean) = LoteOfertaDto(
        id = 3L, nombre = "Vino tinto 750 ml", descripcion = "Caja", categoria = categoria,
        precioNormal = 8000.0, precioOferta = 4500.0, stock = 4, latitud = -33.0, longitud = -71.6,
        finOferta = "2099-01-01T10:00:00", fechaCaducidad = "2099-12-31T23:59:00", kgCo2Evitado = 0.8,
        esAlcohol = alcohol, tiendaNombre = "Botillería", activo = true, fotoBase64 = null
    ).toDomainModel()

    fun ventaLista(api: VoucherApiService = mockk()) = CarritoCheckoutViewModel(api, iniciarTemporizador = false).apply {
        onNombreChanged("Ana Pérez")
        onCorreoChanged("ana@correo.cl")
        onTelefonoChanged("912345678")
    }

    test("cargar el lote toma precio, proveedor y si requiere mayoría de edad") {
        val vm = CarritoCheckoutViewModel(mockk(), iniciarTemporizador = false)
        vm.cargarDatosLote(loteDto("BEBIDAS_ALCOHOLICAS", alcohol = true))
        vm.uiState.value.requiereMayorEdad shouldBe true
        vm.uiState.value.subtotalProductos shouldBe 4500
        vm.uiState.value.idLote shouldBe 3L

        vm.cargarDatosLote(loteDto("ABARROTES_ENVASADOS", alcohol = false))
        vm.uiState.value.requiereMayorEdad shouldBe false

        vm.cargarDatosLote(null)
        vm.uiState.value.idLote shouldBe 3L
        CategoriaProducto.BEBIDAS_ALCOHOLICAS.requiereVerificacionEdad shouldBe true
    }

    test("valida nombre, correo y teléfono del comprador") {
        val vm = CarritoCheckoutViewModel(mockk(), iniciarTemporizador = false)
        vm.onNombreChanged(" ")
        vm.onCorreoChanged("")
        vm.onTelefonoChanged("")
        vm.uiState.value.errorNombre shouldBe "El nombre es obligatorio."
        vm.uiState.value.errorCorreo shouldBe "El correo es obligatorio."
        vm.uiState.value.errorTelefono shouldBe "El teléfono es obligatorio."

        vm.onCorreoChanged("ana@")
        vm.onTelefonoChanged("12ab")
        vm.uiState.value.errorCorreo shouldBe "Formato de correo inválido."
        vm.uiState.value.errorTelefono shouldBe "El teléfono debe contener solo dígitos numéricos."
        vm.onTelefonoChanged("1234")
        vm.uiState.value.errorTelefono shouldBe "Debe tener al menos 8 dígitos."
        vm.uiState.value.esFormularioValido shouldBe false

        ventaLista().uiState.value.esFormularioValido shouldBe true
    }

    test("precarga los datos del comprador con la sesión sin pisar lo ya escrito") {
        val vm = CarritoCheckoutViewModel(mockk(), iniciarTemporizador = false)
        vm.precargarComprador("Test Duoc", "test@duocuc.cl")
        vm.uiState.value.compradorNombre shouldBe "Test Duoc"
        vm.uiState.value.compradorCorreo shouldBe "test@duocuc.cl"

        vm.precargarComprador("Otro", "otro@correo.cl")
        vm.uiState.value.compradorNombre shouldBe "Test Duoc"

        val vacio = CarritoCheckoutViewModel(mockk(), iniciarTemporizador = false)
        vacio.precargarComprador(null, " ")
        vacio.uiState.value.compradorNombre shouldBe ""
    }

    test("la reserva expira a los 10 minutos y bloquea la compra") {
        val vm = CarritoCheckoutViewModel(mockk())     // con temporizador
        vm.onNombreChanged("Ana")
        vm.onCorreoChanged("ana@correo.cl")
        vm.onTelefonoChanged("912345678")
        vm.uiState.value.esFormularioValido shouldBe true

        scheduler.advanceTimeBy(5_000)
        scheduler.runCurrent()
        vm.uiState.value.tiempoRestanteSegundos shouldBe 595

        scheduler.advanceTimeBy(600_000)
        scheduler.runCurrent()
        vm.uiState.value.reservaExpirada shouldBe true
        vm.uiState.value.esFormularioValido shouldBe false
    }

    test("confirmar compra genera el voucher en ms-transacciones y lo guarda en Room") {
        val api = mockk<VoucherApiService>()
        val enviado = slot<VoucherNetwork>()
        coEvery { api.generarVoucher(capture(enviado)) } returns
            Response.success(201, TestDatos.voucherNetwork(estado = "PENDIENTE"))
        val dao = mockk<VoucherDao>(relaxed = true)
        val vm = ventaLista(api)

        vm.confirmarCompra(dao)

        vm.uiState.value.compraExitosa shouldBe true
        vm.uiState.value.estaCargando shouldBe false
        enviado.captured.compradorEmail shouldBe "ana@correo.cl"
        coVerify { dao.insertarVoucher(match { it.codigoQr == "CS-ABC12345" && it.estado == "PENDIENTE" }) }
    }

    test("con id nulo o fecha nula el voucher local igual se guarda") {
        val api = mockk<VoucherApiService>()
        coEvery { api.generarVoucher(any()) } returns
            Response.success(TestDatos.voucherNetwork(id = null, fechaEmision = null))
        val dao = mockk<VoucherDao>(relaxed = true)

        ventaLista(api).confirmarCompra(dao)

        coVerify { dao.insertarVoucher(match { it.fechaEmision == "" }) }
    }

    test("muestra el error del servidor (p. ej. stock insuficiente) o de red") {
        val api = mockk<VoucherApiService>()
        val dao = mockk<VoucherDao>(relaxed = true)
        coEvery { api.generarVoucher(any()) } returns TestDatos.errorJson(409, "Stock insuficiente")
        val vm = ventaLista(api)

        vm.confirmarCompra(dao)
        vm.uiState.value.mensajeError shouldContain "409"
        vm.uiState.value.estaCargando shouldBe false

        coEvery { api.generarVoucher(any()) } throws IOException("timeout")
        vm.confirmarCompra(dao)
        vm.uiState.value.mensajeError shouldContain "Falla Red"
        coVerify(exactly = 0) { dao.insertarVoucher(any()) }
    }

    test("no envía nada si el formulario no es válido") {
        val api = mockk<VoucherApiService>()
        CarritoCheckoutViewModel(api, iniciarTemporizador = false).confirmarCompra(mockk<VoucherDao>())
        coVerify(exactly = 0) { api.generarVoucher(any()) }
    }
})
