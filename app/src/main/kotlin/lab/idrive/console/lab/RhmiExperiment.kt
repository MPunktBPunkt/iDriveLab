package lab.idrive.console.lab

import android.content.Context
import lab.idrive.protocol.etch.LinkEncoding
import lab.idrive.protocol.etch.RhmiResourceType
import lab.idrive.session.LinkProfiles
import java.io.File
import java.security.MessageDigest

/** Operator RHMI A/B bundles (field experiments). See docs/DEVELOPER-RHMI-EXPERIMENTS.md */
enum class RhmiBundleMode {
    /** `assets/rhmi-authorized/` — vehicle path, full validation. */
    AUTHORIZED,
    /** `assets/lab/rhmi_lab_menu_description.xml` */
    LAB_MENU,
    /** `assets/lab/rhmi_minimal_description.xml` */
    LAB_MINIMAL,
    /** `files/rhmi/imported/description.xml` from RHMI tab import. */
    IMPORTED,
}

data class RhmiBundlePreview(
    val mode: RhmiBundleMode,
    val label: String,
    val sha256Hex: String,
    val byteSize: Int,
    val resourceTypes: List<RhmiResourceType>,
)

internal object RhmiExperiment {
    private const val IMPORTED_REL = "rhmi/imported/description.xml"

    fun importedFile(context: Context): File =
        context.filesDir.resolve(IMPORTED_REL)

    fun preview(context: Context, mode: RhmiBundleMode, profile: String, encoding: LinkEncoding): RhmiBundlePreview {
        val open = assetOpener(context)
        return when (mode) {
            RhmiBundleMode.AUTHORIZED -> {
                val bundle = RhmiAssets.load(profile, encoding, open)
                val desc = bundle.resources[RhmiResourceType.DESCRIPTION] ?: ByteArray(0)
                RhmiBundlePreview(
                    mode, "rhmi-authorized/", digestHex(desc), desc.size, bundle.resources.keys.toList(),
                )
            }
            RhmiBundleMode.LAB_MENU -> singleAsset(open, mode, "Lab-Menü XML", LabRhmiMenu.DESCRIPTION_ASSET)
            RhmiBundleMode.LAB_MINIMAL -> singleAsset(open, mode, "Minimal XML", "lab/rhmi_minimal_description.xml")
            RhmiBundleMode.IMPORTED -> {
                val file = importedFile(context)
                val bytes = if (file.isFile) file.readBytes() else ByteArray(0)
                RhmiBundlePreview(
                    mode,
                    if (bytes.isEmpty()) "Import fehlt" else file.name,
                    digestHex(bytes),
                    bytes.size,
                    if (bytes.isEmpty()) emptyList() else listOf(RhmiResourceType.DESCRIPTION),
                )
            }
        }
    }

    fun loadResources(
        context: Context,
        mode: RhmiBundleMode,
        profile: String,
        encoding: LinkEncoding,
    ): Pair<Map<RhmiResourceType, ByteArray>, RhmiLayout?> {
        val open = assetOpener(context)
        return when (mode) {
            RhmiBundleMode.AUTHORIZED -> {
                val bundle = RhmiAssets.load(profile, encoding, open)
                bundle.resources to bundle.layout
            }
            RhmiBundleMode.LAB_MENU -> mapOf(RhmiResourceType.DESCRIPTION to readAsset(open, LabRhmiMenu.DESCRIPTION_ASSET)) to null
            RhmiBundleMode.LAB_MINIMAL -> mapOf(RhmiResourceType.DESCRIPTION to readAsset(open, "lab/rhmi_minimal_description.xml")) to null
            RhmiBundleMode.IMPORTED -> {
                val file = importedFile(context)
                require(file.isFile && file.length() > 0) { "Keine importierte DESCRIPTION (RHMI-Tab)." }
                mapOf(RhmiResourceType.DESCRIPTION to file.readBytes()) to null
            }
        }
    }

    private fun assetOpener(context: Context): (String) -> java.io.InputStream =
        { path -> context.assets.open(path) }

    private fun singleAsset(
        open: (String) -> java.io.InputStream,
        mode: RhmiBundleMode,
        label: String,
        assetPath: String,
    ): RhmiBundlePreview {
        val bytes = readAsset(open, assetPath)
        return RhmiBundlePreview(mode, label, digestHex(bytes), bytes.size, listOf(RhmiResourceType.DESCRIPTION))
    }

    private fun readAsset(open: (String) -> java.io.InputStream, path: String): ByteArray =
        open(path).use { it.readBytes() }

    fun digestHex(data: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }

    fun canRunOnProfile(mode: RhmiBundleMode, profile: String): Boolean =
        mode != RhmiBundleMode.AUTHORIZED || profile == LinkProfiles.VEHICLE_BMW
}