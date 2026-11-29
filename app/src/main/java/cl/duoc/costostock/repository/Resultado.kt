package cl.duoc.costostock.repository

import com.google.gson.JsonParser
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

// Resultado de una llamada remota: los ViewModel nunca ven excepciones de red
sealed class Resultado<out T> {
    data class Exito<T>(val datos: T) : Resultado<T>()
    data class Error(val mensaje: String, val codigoHttp: Int? = null) : Resultado<Nothing>()

    val datosOrNull: T? get() = if (this is Exito) datos else null
    val errorOrNull: String? get() = if (this is Error) mensaje else null
}

internal inline fun <T, R> Resultado<T>.mapear(transformar: (T) -> R): Resultado<R> = when (this) {
    is Resultado.Exito -> Resultado.Exito(transformar(datos))
    is Resultado.Error -> this
}

// Ejecuta una llamada Retrofit y la transforma en Resultado
internal suspend fun <T> llamarApi(servicio: String, llamada: suspend () -> Response<T>): Resultado<T> =
    ejecutar(servicio) {
        val respuesta = llamada()
        val cuerpo = respuesta.body()
        if (respuesta.isSuccessful && cuerpo != null) {
            Resultado.Exito(cuerpo)
        } else {
            errorHttp(respuesta)
        }
    }

// Para endpoints que responden 204 sin cuerpo (DELETE)
internal suspend fun llamarApiSinCuerpo(servicio: String, llamada: suspend () -> Response<*>): Resultado<Unit> =
    ejecutar(servicio) {
        val respuesta = llamada()
        if (respuesta.isSuccessful) Resultado.Exito(Unit) else errorHttp(respuesta)
    }

private suspend fun <T> ejecutar(servicio: String, bloque: suspend () -> Resultado<T>): Resultado<T> = try {
    bloque()
} catch (e: CancellationException) {
    throw e
} catch (e: IOException) {
    Resultado.Error("Sin conexión con $servicio. Verifica que esté en ejecución.")
} catch (e: Exception) {
    Resultado.Error("Error inesperado: ${e.message ?: e.javaClass.simpleName}")
}

private fun errorHttp(respuesta: Response<*>): Resultado.Error =
    Resultado.Error(mensajeDeError(respuesta.errorBody()?.string(), respuesta.code()), respuesta.code())

// Los microservicios responden los errores como {"error": "mensaje"}
internal fun mensajeDeError(cuerpo: String?, codigo: Int): String {
    val mensaje = try {
        cuerpo?.takeIf { it.isNotBlank() }
            ?.let { JsonParser.parseString(it).asJsonObject.get("error")?.asString }
    } catch (e: Exception) {
        null
    }
    return mensaje ?: "Error del servidor ($codigo)"
}
