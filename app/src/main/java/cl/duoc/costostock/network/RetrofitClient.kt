package cl.duoc.costostock.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

// Microservicios PROPIOS (Spring Boot). Desde el emulador se llega al PC con
//   adb reverse tcp:8081 tcp:8081   y   adb reverse tcp:8082 tcp:8082
// o cambiando "localhost" por "10.0.2.2".
object RetrofitClient {
    const val BASE_URL_TRANSACCIONES = "http://localhost:8081/"   // ms-transacciones
    const val BASE_URL_USUARIOS = "http://localhost:8082/"        // ms-usuarios

    private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val transaccionesApi: TransaccionesApiService by lazy {
        retrofit(BASE_URL_TRANSACCIONES).create(TransaccionesApiService::class.java)
    }

    val lotesApi: LotesApiService by lazy {
        retrofit(BASE_URL_TRANSACCIONES).create(LotesApiService::class.java)
    }

    val usuariosApi: UsuariosApiService by lazy {
        retrofit(BASE_URL_USUARIOS).create(UsuariosApiService::class.java)
    }
}
