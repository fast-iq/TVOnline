package com.example.tvapp.settings

/** Подпись смещения часовой зоны региона к московной: tzOffsets — UTC-часы городов региона. */
internal object RegionLabels {

    const val MOSCOW_UTC = 3

    /** "МСК+2"/"МСК-1"/null (смещение неизвестно или это сама Москва — суффикс не нужен). */
    fun moscowOffsetSuffix(tzOffsets: List<Int>, mskUtc: Int = MOSCOW_UTC): String? {
        val utc = tzOffsets.firstOrNull() ?: return null
        val delta = utc - mskUtc
        if (delta == 0) return null
        return "МСК" + if (delta > 0) "+$delta" else "$delta"
    }
}
