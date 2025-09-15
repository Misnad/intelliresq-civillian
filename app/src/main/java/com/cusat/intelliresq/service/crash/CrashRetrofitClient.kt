package com.cusat.intelliresq.service.crash

import android.content.Context
import com.cusat.intelliresq.R // For R.string.preference_base_url_default
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object CrashRetrofitClient {

    private val retrofitCache = mutableMapOf<String, Retrofit>()
    private const val PREFS_NAME = "AppPreferences" // Matching SettingsActivity
    private const val KEY_BASE_URL = "BaseUrl"      // Matching SettingsActivity

    fun getApiService(context: Context): CrashApiService {
        val applicationContext = context.applicationContext

        val sharedPreferences = applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultBaseUrl = applicationContext.getString(R.string.preference_base_url_default)
        
        // Read baseUrl using the new key, fallback to defaultBaseUrl
        val currentBaseUrl = sharedPreferences.getString(KEY_BASE_URL, defaultBaseUrl)?.takeIf { it.isNotBlank() } ?: defaultBaseUrl

        val retrofit = retrofitCache.getOrPut(currentBaseUrl) {
            Retrofit.Builder()
                .baseUrl(currentBaseUrl)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit.create(CrashApiService::class.java)
    }
}
