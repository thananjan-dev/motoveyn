package com.motoveyn.app.model

val AppSettingsState.isNs200Bs6: Boolean
    get() = bikeModel.contains("NS200", ignoreCase = true) && bikeModel.contains("BS6", ignoreCase = true)

data class NextService(val type: ServiceType, val dueKm: Long, val remainingKm: Long)

fun AppSettingsState.nextService(records: List<ServiceRecord>): NextService? {
    if (!isNs200Bs6) return null
    // Only scheduled work advances the cycle. Keep missed services visible until logged.
    val latest = records.filter {
        it.type == ServiceType.NORMAL_SERVICE || it.type == ServiceType.FULL_SERVICE
    }.maxByOrNull { it.odometerKm }
    val lastKm = maxOf(serviceBaselineKm, latest?.odometerKm ?: -1)
    if (lastKm < 0) return null
    val wasFull = if (latest != null && latest.odometerKm == lastKm) {
        latest.type == ServiceType.FULL_SERVICE
    } else baselineWasFull
    val next = if (wasFull) ServiceType.NORMAL_SERVICE else ServiceType.FULL_SERVICE
    val dueKm = lastKm.toLong() + ServiceType.NORMAL_SERVICE.defaultIntervalKm
    return NextService(next, dueKm, dueKm - odometerKm)
}
