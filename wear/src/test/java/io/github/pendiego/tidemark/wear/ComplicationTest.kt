package io.github.pendiego.tidemark.wear

import android.content.Context
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR")
class ComplicationTest {
    private val app: Context get() = RuntimeEnvironment.getApplication()

    private fun window(kind: String, percent: Int, inSeconds: Long = 3_600) =
        JSONObject()
            .put("kind", kind)
            .put("percent", percent)
            .put("reset_at", System.currentTimeMillis() / 1000 + inSeconds)

    private fun seed(vararg accounts: JSONObject) {
        app.getSharedPreferences("wear_snapshot", Context.MODE_PRIVATE)
            .edit()
            .putString("accounts", JSONArray(accounts.toList()).toString())
            .commit()
    }

    private fun account(id: String, label: String, vararg windows: JSONObject): JSONObject =
        JSONObject()
            .put("id", id)
            .put("provider", id)
            .put("label", label)
            .put("active", true)
            .put("slotted", true)
            .put("signed_in", true)
            .put("has_usage", true)
            .put("updated_at", System.currentTimeMillis())
            .put("windows", JSONArray(windows.toList()))

    private fun <T : UsageComplicationService> service(cls: Class<T>): T =
        Robolectric.buildService(cls).create().get()

    private suspend fun request(service: UsageComplicationService, type: ComplicationType) =
        service.onComplicationRequest(ComplicationRequest(0, type))

    private fun textOf(service: UsageComplicationService, type: ComplicationType): String = runBlocking {
        when (val data = request(service, type)) {
            is ShortTextComplicationData -> data.text.getTextAt(service.resources, Instant.EPOCH).toString()
            is LongTextComplicationData -> data.text.getTextAt(service.resources, Instant.EPOCH).toString()
            else -> error("unexpected data $data")
        }
    }

    private fun allTexts(service: UsageComplicationService): List<String> = runBlocking {
        listOf(ComplicationType.SHORT_TEXT, ComplicationType.LONG_TEXT, ComplicationType.RANGED_VALUE).flatMap { type ->
            val data = request(service, type)!!
            when (data) {
                is ShortTextComplicationData -> listOf(
                    data.text.getTextAt(service.resources, Instant.EPOCH).toString(),
                    data.contentDescription!!.getTextAt(service.resources, Instant.EPOCH).toString(),
                )
                is LongTextComplicationData -> listOf(
                    data.text.getTextAt(service.resources, Instant.EPOCH).toString(),
                    data.contentDescription!!.getTextAt(service.resources, Instant.EPOCH).toString(),
                )
                else -> emptyList()
            }
        }
    }

    @Before
    fun seedDefault() {
        seed(account("copilot", "Copilot", window("month", 41, 11 * 86_400)))
    }

    @Test
    fun copilotMonthOnly() {
        val service = service(CopilotComplicationService::class.java)
        assertEquals("41%", textOf(service, ComplicationType.SHORT_TEXT))
        assertEquals("Copilot · Mês 41%", textOf(service, ComplicationType.LONG_TEXT))
        assertFalse(allTexts(service).any { it.contains("null") })
    }

    @Test
    fun openCodeShowsMainMonthAndOtherSevenDays() {
        seed(account("opencode", "OpenCode Go", window("5h", 20), window("7d", 48), window("month", 91, 11 * 86_400)))
        val service = service(OpenCodeComplicationService::class.java)
        assertEquals("91%", textOf(service, ComplicationType.SHORT_TEXT))
        assertEquals("OpenCode Go · Mês 91% · 7d 48%", textOf(service, ComplicationType.LONG_TEXT))
        assertFalse(allTexts(service).any { it.contains("null") })
    }

    @Test
    fun closestUsesAccountWithFullestWindow() {
        seed(
            account("claude", "Claude", window("5h", 72), window("7d", 40)),
            account("codex", "Codex", window("5h", 34), window("7d", 88)),
        )
        val service = service(ClosestComplicationService::class.java)
        assertEquals("Codex", service.usage().name)
        assertEquals("88%", textOf(service, ComplicationType.SHORT_TEXT))
    }

    @Test
    fun allFiveWithoutDataShowPlaceholder() {
        seed()
        val classes = listOf(
            ClaudeComplicationService::class.java,
            CodexComplicationService::class.java,
            OpenCodeComplicationService::class.java,
            CopilotComplicationService::class.java,
            ClosestComplicationService::class.java,
        )
        classes.forEach { cls ->
            val service = service(cls)
            assertEquals(cls.simpleName, "--", textOf(service, ComplicationType.SHORT_TEXT))
        }
    }

    @Test
    fun previewsExistForAllTypesAndServices() {
        seed()
        val classes = listOf(
            ClaudeComplicationService::class.java,
            CodexComplicationService::class.java,
            OpenCodeComplicationService::class.java,
            CopilotComplicationService::class.java,
            ClosestComplicationService::class.java,
        )
        classes.forEach { cls ->
            val service = service(cls)
            listOf(ComplicationType.SHORT_TEXT, ComplicationType.LONG_TEXT, ComplicationType.RANGED_VALUE)
                .forEach { type -> assertNotNull("$cls $type", service.getPreviewData(type)) }
        }
    }
}
