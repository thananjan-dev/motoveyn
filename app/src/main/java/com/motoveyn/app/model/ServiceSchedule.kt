package com.motoveyn.app.model

val AppSettingsState.isNs200Bs6: Boolean
    get() = bikeModel.contains("NS200", ignoreCase = true) && bikeModel.contains("BS6", ignoreCase = true)

data class NextService(val type: ServiceType, val dueKm: Long, val remainingKm: Long)

internal val ServiceType.scheduled: Boolean
    get() = this == ServiceType.NORMAL_SERVICE || this == ServiceType.FULL_SERVICE

internal data class ServiceBaseline(val km: Int, val full: Boolean)

internal fun AppSettingsState.baseline(records: List<ServiceRecord>): ServiceBaseline? {
    val saved = serviceBaselineKm.takeIf { it >= 0 }?.let { ServiceBaseline(it, baselineWasFull) }
    if (manualBaseline && saved != null) return saved
    val latest = records.filter { it.type.scheduled }.maxByOrNull { it.odometerKm }
    if (latest == null || latest.odometerKm < serviceBaselineKm) return saved
    return ServiceBaseline(latest.odometerKm, latest.type == ServiceType.FULL_SERVICE)
}

fun AppSettingsState.nextService(records: List<ServiceRecord>): NextService? {
    if (!isNs200Bs6) return null
    val last = baseline(records) ?: return null
    val next = if (last.full) ServiceType.NORMAL_SERVICE else ServiceType.FULL_SERVICE
    val dueKm = last.km.toLong() + ServiceType.NORMAL_SERVICE.defaultIntervalKm
    return NextService(next, dueKm, dueKm - odometerKm)
}

// Records and their derived reminders are saved together. A manual correction never edits history.
internal fun AppSettingsState.afterServiceChange(
    records: List<ServiceRecord>, removed: ServiceRecord?, added: ServiceRecord?
): AppSettingsState {
    val replacesOverride = added != null && added.type.scheduled &&
        added.odometerKm >= serviceBaselineKm &&
        records.none { it.type.scheduled && it.odometerKm > added.odometerKm } &&
        (removed == null || removed.type != added.type || removed.odometerKm != added.odometerKm)
    fun cleared(km: Int, type: ServiceType) =
        if (removed != null && removed.odometerKm == km &&
            (removed.type == type || removed.type == ServiceType.FULL_SERVICE)) -1 else km
    return recalculateMaintenance(copy(
        odometerKm = maxOf(odometerKm, added?.odometerKm ?: 0),
        manualBaseline = manualBaseline && !replacesOverride,
        lastChainLubeOdoKm = cleared(lastChainLubeOdoKm, ServiceType.CHAIN_LUBE),
        lastEngineOilOdoKm = cleared(lastEngineOilOdoKm, ServiceType.ENGINE_OIL),
        lastAirFilterOdoKm = cleared(lastAirFilterOdoKm, ServiceType.AIR_FILTER)
    ), records)
}

internal fun recalculateMaintenance(s: AppSettingsState, records: List<ServiceRecord>): AppSettingsState {
    val recChain = records.filter { it.type == ServiceType.CHAIN_LUBE || it.type == ServiceType.FULL_SERVICE }.maxOfOrNull { it.odometerKm } ?: -1
    val recOil = records.filter { it.type == ServiceType.ENGINE_OIL || it.type == ServiceType.FULL_SERVICE }.maxOfOrNull { it.odometerKm } ?: -1
    val recAir = records.filter { it.type == ServiceType.AIR_FILTER || it.type == ServiceType.FULL_SERVICE }.maxOfOrNull { it.odometerKm } ?: -1

    val lastChain = maxOf(s.lastChainLubeOdoKm, recChain)
    val lastOil = maxOf(s.lastEngineOilOdoKm, recOil)
    val lastAir = maxOf(s.lastAirFilterOdoKm, recAir)

    val chainSince = if (lastChain >= 0) (s.odometerKm - lastChain).coerceAtLeast(0) else 0
    val oilSince = if (lastOil >= 0) (s.odometerKm - lastOil).coerceAtLeast(0) else 0
    val airSince = if (lastAir >= 0) (s.odometerKm - lastAir).coerceAtLeast(0) else 0

    return s.copy(
        lastChainLubeOdoKm = lastChain,
        lastEngineOilOdoKm = lastOil,
        lastAirFilterOdoKm = lastAir,
        chainLubeKmSince = chainSince,
        engineOilKmSince = oilSince,
        airFilterKmSince = airSince
    )
}
