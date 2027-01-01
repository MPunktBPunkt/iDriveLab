package lab.idrive.feature.rhmi.hu

import java.security.MessageDigest

sealed class HuActionBinding {
    abstract val componentId: Int
    abstract val listModelId: Int?
    abstract val label: String

    data class Press(
        override val componentId: Int,
        override val listModelId: Int?,
        override val label: String,
    ) : HuActionBinding()

    data class Mark(
        override val componentId: Int,
        override val listModelId: Int?,
        override val label: String,
    ) : HuActionBinding()

    data class ValueChange(
        override val componentId: Int,
        override val listModelId: Int?,
        override val label: String,
    ) : HuActionBinding()
}

data class HuNavigationTarget(val targetModelId: Int, val stateId: Int)

data class HuMenuNavigation(
    val pressTargets: Map<Int, HuNavigationTarget>,
) {
    fun targetFor(actionId: Int): HuNavigationTarget? = pressTargets[actionId]
}

data class HuActionMap(
    val bindings: Map<Int, HuActionBinding>,
    val hmiStateIds: Set<Int>,
    val wireActionIds: Set<Int>,
    /** XML `combinedAction` ids — never appear on the wire as `actionId`. */
    val combinedActionIds: Set<Int>,
) {
    fun binding(actionId: Int): HuActionBinding? = bindings[actionId]

    fun isMark(actionId: Int): Boolean = bindings[actionId] is HuActionBinding.Mark

    fun isValueChange(actionId: Int): Boolean = bindings[actionId] is HuActionBinding.ValueChange

    fun isPress(actionId: Int): Boolean = bindings[actionId] is HuActionBinding.Press

    fun isKnown(actionId: Int): Boolean = actionId in bindings

    fun label(actionId: Int): String? = bindings[actionId]?.label

    fun markListModel(actionId: Int): Int? =
        (bindings[actionId] as? HuActionBinding.Mark)?.listModelId

    fun trackedActionIds(extra: Set<Int> = emptySet()): Set<Int> = wireActionIds + extra

    companion object {
        private val cache = mutableMapOf<String, HuActionMap>()

        fun fromDescriptionXml(xml: String): HuActionMap {
            val key = sha256(xml.encodeToByteArray())
            return cache.getOrPut(key) { HuActionXmlParser.parse(xml) }
        }

        fun navigationForProfileId(profileId: String): HuMenuNavigation = when (profileId) {
            PROFILE_PIDRIVE_BASIC_RHMI -> HuMenuNavigation(PIDRIVE_PRESS)
            PROFILE_FAHRERPROFIL_BASIC_RHMI -> HuMenuNavigation(FAHRERPROFIL_PRESS)
            else -> HuMenuNavigation(ID5_SPOTIFY_PRESS)
        }

        const val PROFILE_PIDRIVE_BASIC_RHMI = "id5-pidrive-basic-rhmi"
        const val PROFILE_FAHRERPROFIL_BASIC_RHMI = "id5-fahrerprofil-basic-rhmi"

        private fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        /** F20-measured / DESCRIPTION-FACT press navigation (states are not in XML). */
        val ID5_SPOTIFY_PRESS: Map<Int, HuNavigationTarget> = mapOf(
            336 to HuNavigationTarget(338, 24),
            198 to HuNavigationTarget(168, 11),
            201 to HuNavigationTarget(172, 16),
            204 to HuNavigationTarget(176, 12),
            207 to HuNavigationTarget(180, 18),
            300 to HuNavigationTarget(302, 15),
            257 to HuNavigationTarget(259, 24),
        )

        val FAHRERPROFIL_PRESS: Map<Int, HuNavigationTarget> = mapOf(
            336 to HuNavigationTarget(338, 24),
        )

        val PIDRIVE_PRESS: Map<Int, HuNavigationTarget> = mapOf(
            336 to HuNavigationTarget(338, 24),
            198 to HuNavigationTarget(168, 11),
            201 to HuNavigationTarget(172, 16),
            204 to HuNavigationTarget(176, 12),
            207 to HuNavigationTarget(180, 18),
            300 to HuNavigationTarget(302, 15),
            257 to HuNavigationTarget(259, 24),
            210 to HuNavigationTarget(184, 11),
            213 to HuNavigationTarget(188, 11),
        )

        val TOOLBAR_SHUFFLE_PRESS = 210
        val TOOLBAR_REPEAT_PRESS = 213
    }
}