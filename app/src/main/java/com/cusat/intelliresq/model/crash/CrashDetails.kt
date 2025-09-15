package com.cusat.intelliresq.model.crash

import android.os.Parcelable
import com.google.gson.annotations.SerializedName
import kotlinx.parcelize.Parcelize

@Parcelize
data class CrashDetails(
    @SerializedName("latitude")
    val latitude: Double,
    @SerializedName("longitude")
    val longitude: Double,
    @SerializedName("name")
    val name: String,
    @SerializedName("blood_group")
    val bloodGroup: String,
    @SerializedName("license_plate")
    val licensePlate: String,
    @SerializedName("passenger_count")
    val passengerCount: Int
) : Parcelable