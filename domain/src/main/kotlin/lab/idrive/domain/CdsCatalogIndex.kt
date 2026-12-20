package lab.idrive.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Index of [cds-property-catalog.json] for picker UIs (group → leaf), same names as on the wire.
 */
data class CdsCatalogIndex(
    val groups: List<String>,
    private val leavesByGroup: Map<String, List<String>>,
    private val fullNames: Set<String>,
) {
    fun leaves(group: String): List<String> = leavesByGroup[group].orEmpty()

    fun resolve(group: String, leaf: String): String? {
        val full = "$group.$leaf"
        return full.takeIf { it in fullNames }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromCatalogJson(text: String): CdsCatalogIndex {
            val root = json.decodeFromString<CatalogFile>(text)
            val byGroup = LinkedHashMap<String, MutableList<String>>()
            val full = LinkedHashSet<String>()
            for (entry in root.properties) {
                val name = entry.propertyName
                full += name
                val dot = name.indexOf('.')
                if (dot <= 0 || dot == name.lastIndex) continue
                val group = name.substring(0, dot)
                val leaf = name.substring(dot + 1)
                byGroup.getOrPut(group) { mutableListOf() }.add(leaf)
            }
            byGroup.values.forEach { leaves -> leaves.sort() }
            return CdsCatalogIndex(byGroup.keys.sorted(), byGroup, full)
        }
    }

    @Serializable
    private data class CatalogFile(
        val properties: List<Row> = emptyList(),
    )

    @Serializable
    private data class Row(
        @SerialName("propertyName") val propertyName: String,
    )
}