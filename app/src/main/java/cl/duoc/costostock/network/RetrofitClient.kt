package cl.duoc.costostock.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory


object RetrofitClient {
    private const val BASE_URL_TRANSACCIONES = "http://184.196.220.78:8081/"  // ms-transacciones
    private const val BASE_URL_USUARIOS = "http://184.196.220.78:8082/"       // ms-usuarios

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
