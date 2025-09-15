package com.cusat.intelliresq.model.crash

import com.google.gson.annotations.SerializedName

data class CrashReportResponse(
    @SerializedName("message")
    val message: String,
    @SerializedName("crash_id")
    val crashId: String
)