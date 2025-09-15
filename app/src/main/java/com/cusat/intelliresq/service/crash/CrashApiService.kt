package com.cusat.intelliresq.service.crash

import com.cusat.intelliresq.model.crash.CrashDetails
import com.cusat.intelliresq.model.crash.CrashReportResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface CrashApiService {

    @POST("crash-detected")
    suspend fun reportCrash(@Body details: CrashDetails): Response<CrashReportResponse>

}
