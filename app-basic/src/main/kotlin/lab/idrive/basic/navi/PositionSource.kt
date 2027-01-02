package lab.idrive.basic.navi

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import lab.idrive.domain.CarPosition
import lab.idrive.feature.cds.CarTelemetry

/** Vehicle GNSS for Navi; UI and routing use only this abstraction. */
interface PositionSource {
    val position: StateFlow<CarPosition?>
    val telemetry: Flow<CarTelemetry>?
}