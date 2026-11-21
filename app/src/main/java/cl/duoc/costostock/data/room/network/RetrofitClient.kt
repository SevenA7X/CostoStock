package cl.duoc.costostock.data.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    // 10.0.2.2 es el localhost de tu PC visto desde el emulador Android
    private const val BASE_URL = "http://192.168.1.116:8081/"

    val voucherApi: VoucherApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(VoucherApiService::class.java)
    }
}