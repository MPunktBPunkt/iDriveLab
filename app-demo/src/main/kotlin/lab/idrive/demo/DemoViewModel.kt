package lab.idrive.demo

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
import lab.idrive.runtime.ConnectionState

data class DemoUiState(
    val connection: ConnectionState = ConnectionState.WAITING_MYBMW,
    val telemetry: CarTelemetry = CarTelemetry(),
) {
    val statusLabel: Int
        get() = when (connection) {
            ConnectionState.WAITING_MYBMW -> R.string.wait_mybmw
            ConnectionState.WAITING_CAR -> R.string.wait_car
            ConnectionState.CONNECTING -> R.string.connecting
            ConnectionState.CONNECTED -> R.string.connected
            ConnectionState.AUTHENTICATED -> R.string.authenticated
            ConnectionState.ERROR -> R.string.failed
        }
}

class DemoViewModel : ViewModel(), ServiceConnection {
    private val snapshot = MutableStateFlow(DemoUiState())
    val uiState = snapshot.asStateFlow()
    private var subscription: Job? = null
    private var boundContext: Context? = null
    private var service: DemoConnectionService? = null

    fun bind(context: Context) {
        if (boundContext != null) return
        val app = context.applicationContext
        if (app.bindService(Intent(app, DemoConnectionService::class.java), this, Context.BIND_AUTO_CREATE)) {
            boundContext = app
        } else {
            snapshot.value = DemoUiState(ConnectionState.ERROR)
        }
    }

    fun unbind() {
        boundContext?.unbindService(this)
        boundContext = null
        observe(null)
    }

    override fun onCleared() = unbind()

    override fun onServiceConnected(name: ComponentName, binder: IBinder) {
        if (boundContext != null) observe((binder as DemoConnectionService.LocalBinder).service)
    }

    override fun onServiceDisconnected(name: ComponentName) = observe(null)

    fun retry() {
        service?.retry()
    }

    private fun observe(service: DemoConnectionService?) {
        this.service = service
        subscription?.cancel()
        snapshot.value = DemoUiState()
        if (service != null) {
            subscription = viewModelScope.launch {
                combine(service.state, service.telemetry) { connection, telemetry ->
                    DemoUiState(connection, telemetry)
                }.collect { snapshot.value = it }
            }
        }
    }
}