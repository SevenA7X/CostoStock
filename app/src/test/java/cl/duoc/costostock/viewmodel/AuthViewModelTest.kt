package cl.duoc.costostock.viewmodel

import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.repository.AuthRepository
import cl.duoc.costostock.repository.DatosComercio
import cl.duoc.costostock.repository.Resultado
import cl.duoc.costostock.repository.Sesion
import io.kotest.core.spec.style.FunSpec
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
class AuthViewModelTest : FunSpec({

    beforeSpec { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    afterSpec { Dispatchers.resetMain() }

    val comprador = Sesion.de(TestDatos.usuario())
    val comercio = Sesion.de(TestDatos.usuario(rol = "PROVEEDOR", idProveedor = 1L, estado = "VALIDADO"))
    val datosComercio = DatosComercio(
        rut = "76.123.456-0", razonSocial = "Comercial Puerto SpA", nombreFantasia = "Puerto",
        direccion = "Av. Brasil 456", telefono = "+56911112222", patente = "PAT-1",
        correo = "puerto@costostock.cl", contrasena = "abc123"
    )

    context("validaciones") {
        val vm = AuthViewModel(mockk())

        test("login exige correo, contraseña y mínimo 3 caracteres") {
            vm.validarLogin("", "123") shouldBe "Debe ingresar Correo y Contraseña"
            vm.validarLogin("a@b.cl", " ") shouldBe "Debe ingresar Correo y Contraseña"
            vm.validarLogin("a@b.cl", "12") shouldBe "La contraseña debe tener al menos 3 caracteres"
            vm.validarLogin("a@b.cl", "123") shouldBe null
        }

        test("registro valida campos, largo, formato de correo y confirmación") {
            vm.validarRegistro("", "123", "123") shouldBe "Todos los campos son Obligatorios"
            vm.validarRegistro("a@b.cl", "12", "12") shouldBe "La contraseña debe tener al menos 3 caracteres"
            vm.validarRegistro("correo-malo", "123", "123") shouldBe "El formato de Email NO es válido"
            vm.validarRegistro("a@b.cl", "123", "124") shouldBe "Las contraseñas NO coinciden"
            vm.validarRegistro("a@b.cl", "123", "123") shouldBe null
        }

        test("registro de comercio valida obligatorios, RUT, correo y contraseña") {
            vm.validarComercio(datosComercio.copy(rut = "")) shouldBe
                "Por favor completa los campos obligatorios (RUT, Razón Social, Correo y Contraseña)."
            vm.validarComercio(datosComercio.copy(rut = "76.123.456-9")) shouldBe
                "El RUT ingresado no es válido (revisa el dígito verificador)."
            vm.validarComercio(datosComercio.copy(correo = "sin-arroba")) shouldBe "El formato del correo no es válido."
            vm.validarComercio(datosComercio.copy(contrasena = "12")) shouldBe
                "La contraseña debe tener al menos 3 caracteres."
            vm.validarComercio(datosComercio) shouldBe null
        }

        test("RUT chileno con módulo 11, incluido el dígito K y el 0") {
            AuthViewModel.esRutValido("76.123.456-0") shouldBe true
            AuthViewModel.esRutValido("77654321-7") shouldBe true
            AuthViewModel.esRutValido("12.345.678-5") shouldBe true
            AuthViewModel.esRutValido("10000013-k") shouldBe true
            AuthViewModel.esRutValido("11.111.111-1") shouldBe true
            AuthViewModel.esRutValido("12.345.678-9") shouldBe false
            AuthViewModel.esRutValido("12A45678-5") shouldBe false
            AuthViewModel.esRutValido("5") shouldBe false
        }

        test("formato de correo") {
            AuthViewModel.esCorreoValido(" test@duocuc.cl ") shouldBe true
            AuthViewModel.esCorreoValido("test@duocuc") shouldBe false
        }
    }

    test("login de un comprador navega al catálogo") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.login("test@duocuc.cl", "123456") } returns Resultado.Exito(comprador)
        val vm = AuthViewModel(repo)

        vm.login("test@duocuc.cl", "123456")

        vm.uiState.value.cargando shouldBe false
        vm.uiState.value.sesion shouldBe comprador
        vm.uiState.value.destino shouldBe DestinoLogin.CATALOGO
        DestinoLogin.CATALOGO.ruta shouldBe "ofertas"

        vm.navegacionRealizada()
        vm.uiState.value.destino shouldBe null
    }

    test("login de un comercio navega al panel del proveedor") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.login(any(), any()) } returns Resultado.Exito(comercio)
        val vm = AuthViewModel(repo)

        vm.login("minimarket@costostock.cl", "comercio123")

        vm.uiState.value.destino shouldBe DestinoLogin.PANEL_PROVEEDOR
        vm.uiState.value.sesion?.idProveedor shouldBe 1L
    }

    test("login con credenciales incorrectas muestra el error del servidor") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.login(any(), any()) } returns Resultado.Error("Correo y/o contraseña incorrectos", 401)
        val vm = AuthViewModel(repo)

        vm.login("test@duocuc.cl", "malaclave")

        vm.uiState.value.error shouldBe "Correo y/o contraseña incorrectos"
        vm.uiState.value.sesion shouldBe null
        vm.uiState.value.cargando shouldBe false

        vm.limpiarError()
        vm.uiState.value.error shouldBe null
    }

    test("login con formulario inválido no llama al microservicio") {
        val repo = mockk<AuthRepository>()
        val vm = AuthViewModel(repo)

        vm.login("", "")

        vm.uiState.value.error shouldBe "Debe ingresar Correo y Contraseña"
        coVerify(exactly = 0) { repo.login(any(), any()) }
    }

    test("mientras una llamada está en curso se ignoran los clics repetidos") {
        val repo = mockk<AuthRepository>()
        val pendiente = CompletableDeferred<Resultado<Sesion>>()
        coEvery { repo.login(any(), any()) } coAnswers { pendiente.await() }
        val vm = AuthViewModel(repo)

        vm.login("test@duocuc.cl", "123456")
        vm.uiState.value.cargando shouldBe true
        vm.login("test@duocuc.cl", "123456")

        pendiente.complete(Resultado.Exito(comprador))
        vm.uiState.value.cargando shouldBe false
        coVerify(exactly = 1) { repo.login(any(), any()) }
    }

    test("registro exitoso, inválido y con correo duplicado") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.registrar("Ana", "ana@correo.cl", "123") } returns Resultado.Exito(comprador)
        coEvery { repo.registrar("", "dup@correo.cl", "123") } returns Resultado.Error("El correo ya está registrado", 409)
        val vm = AuthViewModel(repo)

        vm.registrar("ana@correo.cl", "123", "123", "Ana")
        vm.uiState.value.registroExitoso shouldBe true

        vm.reiniciarFormularios()
        vm.registrar("ana@correo.cl", "123", "999")
        vm.uiState.value.error shouldBe "Las contraseñas NO coinciden"

        vm.registrar("dup@correo.cl", "123", "123")
        vm.uiState.value.error shouldBe "El correo ya está registrado"
        vm.uiState.value.registroExitoso shouldBe false
    }

    test("registro de comercio guarda el estado de verificación devuelto") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.registrarComercio(datosComercio) } returns Resultado.Exito(TestDatos.proveedor("VALIDADO"))
        val vm = AuthViewModel(repo)

        vm.registrarComercio(datosComercio)

        vm.uiState.value.comercioRegistrado shouldBe true
        vm.uiState.value.estadoComercioRegistrado shouldBe "VALIDADO"
    }

    test("registro de comercio inválido o rechazado por el servidor") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.registrarComercio(any()) } returns Resultado.Error("Ya existe un comercio con ese RUT", 409)
        val vm = AuthViewModel(repo)

        vm.registrarComercio(datosComercio.copy(rut = "1-1"))
        vm.uiState.value.error shouldBe "El RUT ingresado no es válido (revisa el dígito verificador)."
        coVerify(exactly = 0) { repo.registrarComercio(any()) }

        vm.registrarComercio(datosComercio)
        vm.uiState.value.error shouldBe "Ya existe un comercio con ese RUT"
        vm.uiState.value.comercioRegistrado shouldBe false
    }

    test("cerrar sesión vuelve al estado inicial") {
        val repo = mockk<AuthRepository>()
        coEvery { repo.login(any(), any()) } returns Resultado.Exito(comercio)
        val vm = AuthViewModel(repo)
        vm.login("minimarket@costostock.cl", "comercio123")

        vm.cerrarSesion()

        vm.uiState.value shouldBe AuthUiState()
    }
})
