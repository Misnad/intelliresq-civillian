package com.cusat.intelliresq.service.crash

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object CrashRetrofitClient {

    val instance: CrashApiService by lazy {
        val retrofit = Retrofit.Builder()
            .baseUrl(CrashApiService.BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        retrofit.create(CrashApiService::class.java)
    }
}
