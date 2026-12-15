package com.tileshell.feature.start

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards against a bug class that shipped once (wallpaper pick, snapshot, reset layout): Personalize and the
 * hubs run as their own hub task, which finishes ~330 ms after its last hub layer closes
 * (`HubTaskActivity`). A function that closes a hub layer and then opens something that only the main Start
 * can keep alive (a setup wizard, the what's-new card, a pending screenshot) loses it with the task, unless it
 * hands over to the main Start when `inHubTask`.
 *
 * Source-structure checks, not behaviour: they fail the build for the pattern, wherever it is added next.
 */
class HubTaskSafetyTest {

    private val closesHubLayer = Regex(
        """HubOpen\.value = false|_personalizeOpen\.value = false|_panchangOpen\.value = false|closePersonalize\(|close\w+Hub\(""",
    )
    private val opensMainScreenOnlyState = Regex(
        """_homeStyleWizardOpen\.value = true|_whatsNewOpen\.value = true|_setupReset\.value = true""",
    )

    /** Member functions (4-space indent) of [source] as name to body text. */
    private fun functions(source: String): Map<String, String> {
        val lines = source.lines()
        val out = LinkedHashMap<String, String>()
        var i = 0
        while (i < lines.size) {
            val m = Regex("""^    (?:private |internal |override )?(?:suspend )?fun (?:<[^>]*> )?(\w+)""").find(lines[i])
            if (m != null) {
                val body = StringBuilder(lines[i]).append('\n')
                var j = i + 1
                while (j < lines.size && !lines[j].startsWith("    }") && !Regex("""^    \S""").containsMatchIn(lines[j])) {
                    body.append(lines[j]).append('\n'); j++
                }
                if (j < lines.size && lines[j].startsWith("    }")) body.append(lines[j]).append('\n')
                out[m.groupValues[1]] = body.toString()
                i = j
            } else i++
        }
        return out
    }

    /** Functions that close a hub layer and open main-screen-only state without an `inHubTask` hand-over. */
    internal fun violations(source: String): List<String> =
        functions(source).filter { (_, body) ->
            closesHubLayer.containsMatchIn(body) &&
                opensMainScreenOnlyState.containsMatchIn(body) &&
                "inHubTask" !in body
        }.keys.toList()

    private fun source(path: String): String {
        // Unit tests run with the module as working directory.
        val f = listOf(File(path), File("feature/start/$path")).firstOrNull { it.exists() }
            ?: error("source not found: $path")
        return f.readText()
    }

    @Test
    fun `no view model function closes a hub layer then opens main-screen-only state without handing over`() {
        val bad = violations(source("src/main/java/com/tileshell/feature/start/StartViewModel.kt"))
        assertTrue(
            "These close a hub layer and then open a wizard / card the finishing hub task would take with it; " +
                "hand over to the main Start when inHubTask (see openResetSetup, reopenWhatsNew): $bad",
            bad.isEmpty(),
        )
    }

    @Test
    fun `the check catches the pre-fix reset layout`() {
        val src = "class VM {\n    fun openResetSetup() {\n        _personalizeOpen.value = false\n        _setupReset.value = true\n    }\n}\n"
        assertEquals(listOf("openResetSetup"), violations(src))
        val fixed = "class VM {\n    fun openResetSetup() {\n        _personalizeOpen.value = false\n        if (inHubTask) { return }\n        _setupReset.value = true\n    }\n}\n"
        assertTrue(violations(fixed).isEmpty())
    }

    @Test
    fun `a hub task stays open while a wallpaper is waiting for its chooser`() {
        val activity = listOf(File("../../app/src/main/java/com/tileshell/HubTaskActivity.kt"), File("app/src/main/java/com/tileshell/HubTaskActivity.kt"))
            .firstOrNull { it.exists() }?.readText() ?: error("HubTaskActivity.kt not found")
        assertTrue("HubTaskActivity must not finish while wallpaperFlowActive", "wallpaperFlowActive" in activity)
        val screen = source("src/main/java/com/tileshell/feature/start/StartScreen.kt")
        assertTrue("StartScreen must report the pending wallpaper flow", "setWallpaperFlowActive" in screen)
    }

    @Test
    fun `a hub task waits for pending saves before it finishes`() {
        val activity = listOf(File("../../app/src/main/java/com/tileshell/HubTaskActivity.kt"), File("app/src/main/java/com/tileshell/HubTaskActivity.kt"))
            .firstOrNull { it.exists() }?.readText() ?: error("HubTaskActivity.kt not found")
        val finish = activity.indexOf("finishAndRemoveTask()")
        assertTrue(finish >= 0)
        assertTrue(
            "awaitPendingWrites() must run before finishAndRemoveTask() (finishing cancels a save started just before the close)",
            activity.substring(0, finish).contains("awaitPendingWrites()"),
        )
    }

    @Test
    fun `snapshot from a hub task is handed to the main start`() {
        val screen = source("src/main/java/com/tileshell/feature/start/StartScreen.kt")
        val at = screen.indexOf("onSaveSnapshot = {")
        assertTrue(at >= 0)
        assertTrue(
            "save-snapshot must hand over when inHubTask (the task is gone before the picture is taken)",
            "inHubTask" in screen.substring(at, at + 600),
        )
    }
}
