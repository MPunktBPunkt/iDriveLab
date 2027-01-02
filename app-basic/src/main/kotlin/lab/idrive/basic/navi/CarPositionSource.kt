package lab.idrive.basic.navi

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import lab.idrive.domain.CarPosition
import lab.idrive.feature.cds.CarTelemetry

class CarPositionSource(
    private val scope: CoroutineScope,
    telemetryFlow: Flow<CarTelemetry>,
) : PositionSource {
    private val _position = MutableStateFlow<CarPosition?>(null)
    override val position: StateFlow<CarPosition?> = _position.asStateFlow()
    override val telemetry: Flow<CarTelemetry> = telemetryFlow

    init {
        scope.launch {
            telemetryFlow.collect { t ->
                _position.value = NaviPositionEngine.fromTelemetry(t)
            }
        }
    }
}