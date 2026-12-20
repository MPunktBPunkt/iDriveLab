package lab.idrive.basic

import lab.idrive.domain.CdsCatalogIndex

internal object CdsCatalogCache {
    @Volatile
    private var index: CdsCatalogIndex? = null

    fun load(): CdsCatalogIndex {
        index?.let { return it }
        return synchronized(this) {
            index ?: run {
                val stream = checkNotNull(
                    javaClass.classLoader?.getResourceAsStream("cds-property-catalog.json"),
                ) { "cds-property-catalog.json missing from classpath" }
                val text = stream.bufferedReader().use { it.readText() }
                CdsCatalogIndex.fromCatalogJson(text).also { index = it }
            }
        }
    }
}