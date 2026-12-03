package cl.duoc.costostock.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {

    var BASE_URL_TRANSACCIONES = "http://184.196.220.78:8081/"
    var BASE_URL_USUARIOS = "http://184.196.220.78:8082/"

    val lotesApi: LotesApiService
        get() = Retrofit.Builder()
            .baseUrl(BASE_URL_TRANSACCIONES)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LotesApiService::class.java)

    val usuariosApi: UsuariosApiService
        get() = Retrofit.Builder()
            .baseUrl(BASE_URL_USUARIOS)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(UsuariosApiService::class.java)

    val transaccionesApi: TransaccionesApiService
        get() = Retrofit.Builder()
            .baseUrl(BASE_URL_TRANSACCIONES)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TransaccionesApiService::class.java)
}