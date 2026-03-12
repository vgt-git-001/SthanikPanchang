package com.example.sthanik_panchang.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Serializable
@Parcelize
data class Subhashita(
    val id: Int,
    val source: String,
    val sa: String,
    val sa_iast: String,
    val anvaya: String,
    val translation: Map<String, String>
) : Parcelable
