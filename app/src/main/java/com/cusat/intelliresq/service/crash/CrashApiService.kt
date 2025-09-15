package com.cusat.intelliresq.service.crash

import com.cusat.intelliresq.model.crash.CrashDetails
import com.cusat.intelliresq.model.crash.CrashReportResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface CrashApiService {

    @POST("crash-detected")
    suspend fun reportCrash(@Body details: CrashDetails): Response<CrashReportResponse>

    companion object {
        // Ensure this is the correct IP and port for your local server
        // And ensure it ends with a slash
        const val BASE_URL = "http://192.168.0.15:8000/" // Updated by user

    }
}
