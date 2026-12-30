package lab.idrive.basic.driver

import android.content.Context
import kotlinx.serialization.json.Json
import lab.idrive.feature.cds.vehicle.TripHistory
import lab.idrive.feature.cds.vehicle.TripRecord
import java.io.File

internal class DriverProfileTripStore(context: Context) {
    private val file = File(context.filesDir, "driver-profile/trips.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(): TripHistory = runCatching {
        if (!file.isFile) return TripHistory()
        json.decodeFromString<TripHistory>(file.readText())
    }.getOrDefault(TripHistory())

    fun save(history: TripHistory) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(history))
    }

    fun appendTrip(trip: TripRecord, existing: TripHistory, maxTrips: Int = 32): TripHistory {
        val trips = (listOf(trip) + existing.trips).take(maxTrips)
        val next = TripHistory(trips)
        save(next)
        return next
    }
}