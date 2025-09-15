package com.cusat.intelliresq.service.crash

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import com.cusat.intelliresq.R
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {

    private var retrofit: Retrofit? = null
    private var crashApiService: CrashApiService? = null

    private fun getRetrofitInstance(context: Context): Retrofit {
        if (retrofit == null) {
            val sharedPreferences: SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
            val baseUrlKey = context.getString(R.string.preference_base_url_key)
            val defaultBaseUrl = context.getString(R.string.preference_base_url_default)
            val baseUrl = sharedPreferences.getString(baseUrlKey, defaultBaseUrl) ?: defaultBaseUrl

            retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!
    }

    fun getCrashApiService(context: Context): CrashApiService {
        if (crashApiService == null) {
            crashApiService = getRetrofitInstance(context.applicationContext).create(CrashApiService::class.java)
        }
        return crashApiService!!
    }
}
