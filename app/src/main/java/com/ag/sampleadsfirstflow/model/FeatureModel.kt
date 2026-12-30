package com.ag.sampleadsfirstflow.model

import androidx.annotation.StringRes

data class FeatureModel(
    val id: String,
    @StringRes val title: Int,
    var isSelected: Boolean = false,
)
