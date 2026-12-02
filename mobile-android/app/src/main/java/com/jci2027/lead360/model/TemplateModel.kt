package com.jci2027.lead360.model

import com.google.gson.annotations.SerializedName

data class TemplateModel(
    val id: String,
    val title: String,
    val category: String?,
    val baseImageUrl: String,
    val dimensions: TemplateDimensions?,
    val layers: List<TemplateLayer>?,
    val createdById: String? = null,
    val createdByName: String? = null,
    val createdAt: String? = null
)

data class TemplateDimensions(
    val width: Int = 1080,
    val height: Int = 1080
)

data class TemplateLayer(
    val id: String? = null,
    val type: String? = null,
    val key: String? = null,
    val label: String? = null,
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 100f,
    val height: Float = 100f,
    val xPercent: Float = 0f,
    val yPercent: Float = 0f,
    val wPercent: Float = 0f,
    val hPercent: Float = 0f,
    @SerializedName("color", alternate = ["textColor"])
    val textColor: String? = "#ffffff",
    @SerializedName("align", alternate = ["textAlign"])
    val textAlign: String? = "left",
    val fontSize: Int? = 24,
    val bold: Boolean? = null,
    val fontWeight: String? = null,
    val hasShadow: Boolean? = true,
    val shape: String? = "rectangle",
    val borderWidth: Int? = 0,
    val borderColor: String? = "#ffffff"
) {
    val isBold: Boolean
        get() = bold ?: (fontWeight == null || fontWeight.equals("bold", true) || (fontWeight.toIntOrNull() ?: 700) >= 600)
}

data class TemplatesResponse(
    val success: Boolean = false,
    val count: Int? = 0,
    val templates: List<TemplateModel>? = emptyList()
)
