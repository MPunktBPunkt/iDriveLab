package lab.idrive.feature.rhmi.telemetry

/** @deprecated use [DriverGForcePanel] — kept for call sites during Fahrerprofil migration. */
object TelemetryGForceChart {
    const val DEFAULT_SIZE_PX = DriverGForceRenderer.SIZE_PX

    fun renderJpeg(
        lateralMps2: Float?,
        longitudinalMps2: Float?,
        sizePx: Int = DEFAULT_SIZE_PX,
        quality: Int = DriverGForceRenderer.JPEG_QUALITY,
    ): ByteArray {
        require(sizePx == DriverGForceRenderer.SIZE_PX) {
            "Fahrerprofil cover expects ${DriverGForceRenderer.SIZE_PX}px panel"
        }
        return DriverGForcePanel.renderJpeg(
            DriverGForcePanelState(
                lateralMps2 = lateralMps2,
                longitudinalMps2 = longitudinalMps2,
            ),
            quality = quality,
        )
    }
}