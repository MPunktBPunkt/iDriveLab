package lab.idrive.basic

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import lab.idrive.feature.cds.CarTelemetry
import lab.idrive.feature.cds.VehicleState
import lab.idrive.runtime.ConnectionState

data class Dashboard(
    val connection: ConnectionState = ConnectionState.WAITING_MYBMW,
    val background: Boolean = false,
    val telemetry: CarTelemetry = CarTelemetry(),
    val tripDistanceKm: Float = 0f,
    val vehicle: VehicleState = VehicleState(),
) {
    val authenticated get() = connection == ConnectionState.AUTHENTICATED

    val label: Int
        get() = when (connection) {
            ConnectionState.WAITING_MYBMW -> R.string.wait_mybmw
            ConnectionState.WAITING_CAR -> R.string.wait_car
            ConnectionState.CONNECTING -> R.string.connecting
            ConnectionState.CONNECTED -> R.string.connected
            ConnectionState.AUTHENTICATED -> R.string.authenticated
            ConnectionState.ERROR -> R.string.failed
        }
}

class BasicViewModel : ViewModel(), ServiceConnection {
    private val snapshot = MutableStateFlow(Dashboard())
    val dashboard = snapshot.asStateFlow()
    private var subscription: Job? = null
    private var boundContext: Context? = null
    private var service: CarService? = null

    fun bind(context: Context) {
        if (boundContext != null) return
        val app = context.applicationContext
        if (app.bindService(Intent(app, CarService::class.java), this, Context.BIND_AUTO_CREATE)) {
            boundContext = app
        } else {
            snapshot.value = Dashboard(ConnectionState.ERROR)
        }
    }

    fun unbind() {
        boundContext?.unbindService(this)
        boundContext = null
        observe(null)
    }

    override fun onCleared() = unbind()

    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
        if (boundContext != null) observe((binder as CarService.LocalBinder).service)
    }

    override fun onServiceDisconnected(name: ComponentName) = observe(null)

    fun retry() {
        service?.retry()
    }

    fun endBackground() {
        service?.endBackground()
    }

    fun resetTripDistance() {
        service?.resetTripDistance()
    }

    private fun observe(service: CarService?) {
        this.service = service
        subscription?.cancel()
        snapshot.value = Dashboard()
        if (service != null) {
            subscription = viewModelScope.launch {
                combine(
                    service.state,
                    service.background,
                    service.telemetry,
                    service.tripDistanceKm,
                    service.vehicle,
                ) { connection, background, telemetry, tripDistanceKm, vehicle ->
                    Dashboard(connection, background, telemetry, tripDistanceKm, vehicle)
                }.collect { snapshot.value = it }
            }
        }
    }
}
