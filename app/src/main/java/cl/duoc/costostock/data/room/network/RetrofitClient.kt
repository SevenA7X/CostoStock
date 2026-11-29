package cl.duoc.costostock.data.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    // Apunta al puerto 8081 expuesto en el host mediante adb reverse o 10.0.2.2
    private const val BASE_URL = "http://localhost:8081/"

    val voucherApi: VoucherApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(VoucherApiService::class.java)
    }
}