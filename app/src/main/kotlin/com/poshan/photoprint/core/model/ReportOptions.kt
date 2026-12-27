package com.poshan.photoprint.core.model

import org.json.JSONObject

enum class PhotoSortOrder(val labelEn: String, val labelHi: String) {
    ASCENDING("Oldest first", "पुराने से नए"),
    DESCENDING("Newest first", "नए से पुराने"),
    NONE("Manual", "अपना क्रम")
}

data class ReportOptions(
    val title: String = "",
    val centre: String = "",
    val worker: String = "",
    val code: String = "",
    val month: String = "",
    val perPage: Int = 6,
    val sortOrder: PhotoSortOrder = PhotoSortOrder.ASCENDING
) {
    val lines get() = listOf(title, listOf(centre, code).filter { it.isNotBlank() }.joinToString(" • "),
        listOf(worker, month).filter { it.isNotBlank() }.joinToString(" • ")).filter { it.isNotBlank() }

    fun json() = JSONObject().put("title", title).put("centre", centre).put("worker", worker)
        .put("code", code).put("month", month).put("perPage", perPage).put("sortOrder", sortOrder.name)

    companion object {
        fun read(obj: JSONObject?) = if (obj == null) ReportOptions() else ReportOptions(
            obj.optString("title"), obj.optString("centre"), obj.optString("worker"),
            obj.optString("code"), obj.optString("month"), obj.optInt("perPage").takeIf { it in listOf(1,4,6,8) } ?: 6,
            PhotoSortOrder.entries.find { it.name == obj.optString("sortOrder") } ?: PhotoSortOrder.ASCENDING)
    }
}
