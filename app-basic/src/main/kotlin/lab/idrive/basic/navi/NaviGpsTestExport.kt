package lab.idrive.basic.navi

/** Last finished GPS test summary for debug diagnosis (no coordinates). */
object NaviGpsTestExport {
    var lastReportJson: String? = null
        private set

    fun publish(report: GpsTestReport?) {
        lastReportJson = report?.toJson()?.toString()
    }
}