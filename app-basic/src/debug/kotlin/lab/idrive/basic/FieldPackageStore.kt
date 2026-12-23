package lab.idrive.basic

import lab.idrive.feature.rhmi.RhmiMenuMode
import lab.idrive.feature.rhmi.RhmiMenuProfile
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap

internal enum class FieldPackageStatus { MISSING, INVALID, UNCONFIRMED, CONFIRMED }

internal fun isFieldPackage(profileId: String): Boolean =
    profileId == BasicRhmiCatalog.PROFILE_REFERENCE || profileId == BasicRhmiCatalog.PROFILE_VEHICLE

/** Only verified snapshots can be confirmed. Nothing in the archive or on disk represents consent. */
internal class FieldPackageStore(
    private val root: File,
    private val validator: FieldPackageValidation,
) {
    private val confirmed = ConcurrentHashMap<String, RhmiMenuProfile>()

    private fun archive(id: String): File {
        require(isFieldPackage(id))
        return root.resolve("field-$id.zip")
    }

    @Synchronized
    fun replace(id: String, open: () -> InputStream): FieldPackageStatus {
        val target = archive(id)
        val staged = root.resolve("${target.name}.tmp")
        return try {
            val bytes = open().use { it.readFieldBytes(BasicRhmiCatalog.MAX_RESOURCE_BYTES) }
            staged.outputStream().use {
                it.write(bytes)
                it.fd.sync()
            }
            val profile = validator.validate(staged, id)
            Files.move(
                staged.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            confirmed[id] = profile
            FieldPackageStatus.CONFIRMED
        } catch (_: Exception) {
            restoreConfirmed(id, target)
            FieldPackageStatus.INVALID
        } finally {
            staged.delete()
        }
    }

    private fun restoreConfirmed(id: String, target: File) {
        if (!target.exists()) {
            confirmed.remove(id)
            return
        }
        try {
            confirmed[id] = validator.validate(target, id)
        } catch (_: Exception) {
            confirmed.remove(id)
        }
    }

    @Synchronized
    fun inspect(id: String, confirmUse: Boolean = false): FieldPackageStatus {
        val file = archive(id)
        if (!file.exists()) {
            confirmed.remove(id)
            return FieldPackageStatus.MISSING
        }
        return try {
            val profile = validator.validate(file, id)
            confirmed[id] = profile
            FieldPackageStatus.CONFIRMED
        } catch (_: Exception) {
            confirmed.remove(id)
            FieldPackageStatus.INVALID
        }
    }

    // Registration uses the verified bytes, never a URI, a subsequently replaced file or a catalog fallback.
    fun resolve(profile: RhmiMenuProfile): RhmiMenuProfile? {
        val checked = confirmed[profile.id] ?: return null
        if (checked.mode != profile.mode) return null
        return checked.copy(
            title = profile.title,
            resources = checked.resources.mapValues { it.value.copyOf() },
            sha256Hex = checked.sha256Hex.toMap(),
        )
    }
}

internal fun resolvePhoneProfile(
    profile: RhmiMenuProfile,
    imported: (RhmiMenuProfile) -> RhmiMenuProfile?,
): RhmiMenuProfile? = when (profile.id) {
    BasicRhmiCatalog.PROFILE_AM_ONLY,
    BasicRhmiCatalog.PROFILE_AM_CUSTOM_ICON,
    BasicRhmiCatalog.PROFILE_AM_ALTERNATIVE_CATEGORY,
    -> profile.takeIf { it.mode == RhmiMenuMode.AM_ONLY && it.resources.isEmpty() && it.openBehavior == null }
    BasicRhmiCatalog.PROFILE_VEHICLE, BasicRhmiCatalog.PROFILE_REFERENCE -> imported(profile)
    else -> null
}
