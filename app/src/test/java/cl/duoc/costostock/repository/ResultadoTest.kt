package cl.duoc.costostock.repository

import cl.duoc.costostock.TestDatos
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

class ResultadoTest : FunSpec({

    test("mensajeDeError lee el campo error del JSON de los microservicios") {
        mensajeDeError("{\"error\":\"El RUT ya existe\"}", 409) shouldBe "El RUT ya existe"
    }

    test("mensajeDeError usa un texto genérico si el cuerpo no es JSON, está vacío o no trae 'error'") {
        mensajeDeError("<html>oops</html>", 500) shouldBe "Error del servidor (500)"
        mensajeDeError("", 502) shouldBe "Error del servidor (502)"
        mensajeDeError(null, 503) shouldBe "Error del servidor (503)"
        mensajeDeError("{\"mensaje\":\"x\"}", 400) shouldBe "Error del servidor (400)"
    }

    test("llamarApi devuelve Exito con el cuerpo cuando la respuesta es 2xx") {
        val r = llamarApi("ms-demo") { Response.success("hola") }
        r shouldBe Resultado.Exito("hola")
    }

    test("llamarApi devuelve Error con el mensaje y el código HTTP del servidor") {
        val r = llamarApi<String>("ms-demo") { TestDatos.errorJson(409, "Duplicado") }
        r shouldBe Resultado.Error("Duplicado", 409)
    }

    test("llamarApi trata una respuesta 2xx sin cuerpo como error") {
        val r = llamarApi<String>("ms-demo") { Response.success(null) }
        r.shouldBeInstanceOf<Resultado.Error>().codigoHttp shouldBe 200
    }

    test("llamarApi convierte un IOException en un mensaje de 'sin conexión'") {
        val r = llamarApi<String>("ms-usuarios (puerto 8082)") { throw IOException("refused") }
        r.shouldBeInstanceOf<Resultado.Error>().mensaje shouldContain "Sin conexión con ms-usuarios (puerto 8082)"
    }

    test("llamarApi convierte cualquier otra excepción en un error inesperado") {
        val r = llamarApi<String>("ms-demo") { throw IllegalStateException("json roto") }
        r.shouldBeInstanceOf<Resultado.Error>().mensaje shouldBe "Error inesperado: json roto"

        val sinMensaje = llamarApi<String>("ms-demo") { throw IllegalStateException() }
        sinMensaje.shouldBeInstanceOf<Resultado.Error>().mensaje shouldBe "Error inesperado: IllegalStateException"
    }

    test("llamarApi no atrapa la cancelación de la corrutina") {
        shouldThrow<CancellationException> {
            llamarApi<String>("ms-demo") { throw CancellationException("cancelado") }
        }
    }

    test("llamarApiSinCuerpo acepta 204 sin cuerpo y devuelve el error si falla") {
        llamarApiSinCuerpo("ms-demo") { Response.success<Unit>(null) } shouldBe Resultado.Exito(Unit)
        llamarApiSinCuerpo("ms-demo") { TestDatos.errorJson<Unit>(404, "No existe") } shouldBe
            Resultado.Error("No existe", 404)
    }

    test("mapear transforma solo los resultados exitosos") {
        Resultado.Exito(2).mapear { it * 10 } shouldBe Resultado.Exito(20)
        val error: Resultado<Int> = Resultado.Error("x", 500)
        error.mapear { it * 10 } shouldBe Resultado.Error("x", 500)
    }
})
