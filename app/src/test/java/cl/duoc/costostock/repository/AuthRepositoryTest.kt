package cl.duoc.costostock.repository

import cl.duoc.costostock.TestDatos
import cl.duoc.costostock.network.LoginRequest
import cl.duoc.costostock.network.RegistroProveedorRequest
import cl.duoc.costostock.network.RegistroRequest
import cl.duoc.costostock.network.UsuariosApiService
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import retrofit2.Response

class AuthRepositoryTest : FunSpec({

    val datosComercio = DatosComercio(
        rut = " 76.123.456-0 ",
        razonSocial = " Comercial Puerto SpA ",
        nombreFantasia = "  ",
        direccion = "Av. Brasil 456",
        telefono = "+56911112222",
        patente = "PAT-1",
        correo = "Puerto@CostoStock.cl",
        contrasena = "abc123"
    )

    test("login normaliza el correo y mapea un comprador a la sesión") {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(any()) } returns Response.success(TestDatos.usuario())

        val r = AuthRepositoryRemoto(api).login("  TEST@duocuc.cl ", "123456")

        val sesion = r.shouldBeInstanceOf<Resultado.Exito<Sesion>>().datos
        sesion.esProveedor shouldBe false
        sesion.nombre shouldBe "Test Duoc"
        sesion.comercioValidado shouldBe false
        coVerify { api.login(LoginRequest("test@duocuc.cl", "123456")) }
    }

    test("login de un comercio trae idProveedor, nombre del comercio y estado de verificación") {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(any()) } returns
            Response.success(TestDatos.usuario(rol = "PROVEEDOR", nombre = "", idProveedor = 1L, estado = "VALIDADO"))

        val sesion = AuthRepositoryRemoto(api).login("minimarket@costostock.cl", "comercio123")
           .datosOrNull!!

        sesion.esProveedor shouldBe true
        sesion.idProveedor shouldBe 1L
        sesion.nombreComercio shouldBe "Minimarket Demo"
        sesion.comercioValidado shouldBe true
        sesion.nombre shouldBe "test"     // sin nombre se usa la parte antes de @
    }

    test("login devuelve el mensaje del servidor cuando las credenciales son incorrectas") {
        val api = mockk<UsuariosApiService>()
        coEvery { api.login(any()) } returns TestDatos.errorJson(401, "Correo y/o contraseña incorrectos")

        AuthRepositoryRemoto(api).login("a@b.cl", "xxx") shouldBe
            Resultado.Error("Correo y/o contraseña incorrectos", 401)
    }

    test("registrar envía nombre, correo en minúsculas y contraseña") {
        val api = mockk<UsuariosApiService>()
        coEvery { api.registrar(any()) } returns Response.success(TestDatos.usuario())

        AuthRepositoryRemoto(api).registrar(" Ana ", "ANA@correo.cl", "123")
            .shouldBeInstanceOf<Resultado.Exito<Sesion>>()
        coVerify { api.registrar(RegistroRequest("Ana", "ana@correo.cl", "123")) }
    }

    test("registrarComercio limpia los datos y usa la razón social si no hay nombre de fantasía") {
        val api = mockk<UsuariosApiService>()
        val enviado = slot<RegistroProveedorRequest>()
        coEvery { api.registrarComercio(capture(enviado)) } returns Response.success(TestDatos.proveedor())

        val r = AuthRepositoryRemoto(api).registrarComercio(datosComercio)

        r.shouldBeInstanceOf<Resultado.Exito<*>>()
        enviado.captured.rutComercial shouldBe "76.123.456-0"
        enviado.captured.razonSocial shouldBe "Comercial Puerto SpA"
        enviado.captured.nombreFantasia shouldBe "Comercial Puerto SpA"
        enviado.captured.email shouldBe "puerto@costostock.cl"
        enviado.captured.password shouldBe "abc123"
    }

    test("registrarComercio informa el RUT duplicado (409)") {
        val api = mockk<UsuariosApiService>()
        coEvery { api.registrarComercio(any()) } returns TestDatos.errorJson(409, "Ya existe un comercio con ese RUT")

        AuthRepositoryRemoto(api).registrarComercio(datosComercio) shouldBe
            Resultado.Error("Ya existe un comercio con ese RUT", 409)
    }
})
