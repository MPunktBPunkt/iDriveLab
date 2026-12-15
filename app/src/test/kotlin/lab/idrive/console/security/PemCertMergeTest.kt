package lab.idrive.console.security

import java.nio.file.Files
import java.nio.file.Path
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test

class PemCertMergeTest {
    private fun fixtureDir(): Path? {
        val fromEnv = System.getenv("IDRIVELAB_SAS_FIXTURES")?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
        val home = Path.of(System.getProperty("user.home"), "idrive-lab", "dist")
        return when {
            fromEnv != null && Files.isDirectory(fromEnv) -> fromEnv
            Files.isDirectory(home) -> home
            else -> null
        }
    }

    @Test
    fun cmsKitMerge_smartthingsPlusOemGet_matches6774WireBand() {
        val dir = fixtureDir() ?: return assumeTrue(false) { "No SAS fixtures (set IDRIVELAB_SAS_FIXTURES)" }
        val app = dir.resolve("sas-app-smartthings.p7b")
        val inbox = Path.of(System.getProperty("user.home"), "idrive-lab", "inbox")
        val bmwSide = inbox.resolve("aaidrive-lab-20261215-075511/sas-wire/bundle-bmwSide_bmw.p7b")
        assumeTrue(Files.isRegularFile(app) && Files.isRegularFile(bmwSide))
        val merged = PemCertMerge.mergeBmwCert(Files.readAllBytes(app), Files.readAllBytes(bmwSide))
        assertNotNull(merged)
        assertTrue(merged!!.size in 6700..6850) { "Expected ~6774 B AAIdrive mergedWire, got ${merged.size}" }
    }

    @Test
    fun cmsKitMerge_externalApp_matchesAaidriveWireSizeBand() {
        val dir = fixtureDir() ?: return assumeTrue(false) { "No SAS fixtures (set IDRIVELAB_SAS_FIXTURES)" }
        val app = dir.resolve("sas-app-smartthings.p7b")
        val wireRef = dir.resolve("b3-gateb-reference.p7b").takeIf { Files.isRegularFile(it) }
            ?: dir.resolve("sas-bundle-golden.p7b")
        assumeTrue(Files.isRegularFile(app) && Files.isRegularFile(wireRef))
        val merged = PemCertMerge.mergeBmwCert(
            Files.readAllBytes(app),
            Files.readAllBytes(wireRef),
        )
        assertNotNull(merged)
        val size = merged!!.size
        assertTrue(size in 6200..6900) {
            "Kit merge size $size outside expected band (CMS ~6774 B, PEM-fallback ~6232 B)"
        }
    }
}