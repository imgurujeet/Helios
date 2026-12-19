package ai.achaialabs.helios.personalai

import ai.achaialabs.helios.personalai.engine.PromptComposer
import ai.achaialabs.helios.personalai.engine.RequestAnalyzer
import ai.achaialabs.helios.personalai.engine.SlotKind
import ai.achaialabs.helios.personalai.engine.TextSlots
import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextSlotsTest {

    private fun item(category: ContextCategory, label: String, value: String) = ContextItem(
        id = label, category = category, label = label, value = value,
        source = ContextSource.MANUAL, updatedAt = 1
    )

    @Test
    fun findsBracketPlaceholders() {
        val slots = TextSlots.detect("", "A neon sign that says [YOUR NAME] above {Brand Name} logo, shot at night")
        assertEquals(listOf(SlotKind.NAME, SlotKind.BRAND), slots.map { it.kind })
    }

    @Test
    fun findsSampleNameWrittenOnThePoster() {
        val prompt = "Cinematic portrait of a young man, huge bold text \"AARYAN\" behind him, blue background"
        val slot = TextSlots.detect("", prompt).single()
        assertEquals(SlotKind.NAME, slot.kind)
        assertEquals("AARYAN", slot.original)
    }

    @Test
    fun findsMyNameInTheRequest() {
        val slot = TextSlots.detect("Make a poster with my name on it", null).single()
        assertEquals(SlotKind.NAME, slot.kind)
        assertNull(slot.original)
    }

    @Test
    fun ignoresOrdinaryBrackets() {
        assertTrue(TextSlots.detect("", "A cat (sitting) on a sofa [shot on 35mm film, soft light]").isEmpty())
    }

    @Test
    fun fillsFromContextButNotBusinessNameForPersonalName() {
        val context = listOf(
            item(ContextCategory.BUSINESS, "Business name", "Nova Threads"),
            item(ContextCategory.PERSONAL, "Name", "Riya")
        )
        val slots = TextSlots.resolve(
            TextSlots.detect("", "Poster with text \"AARYAN\" and [Brand Name] tag"),
            context,
            emptyMap()
        )
        assertEquals("Riya", slots.first { it.kind == SlotKind.NAME }.value)
        assertEquals("Nova Threads", slots.first { it.kind == SlotKind.BRAND }.value)
    }

    @Test
    fun appliesAnswersAndKeepsOriginalWhenBlank() {
        val slots = TextSlots.resolve(
            TextSlots.detect("", "Big text \"AARYAN\" and title \"SUMMER\""),
            emptyList(),
            mapOf("AARYAN" to "Riya", "SUMMER" to "")
        )
        val out = TextSlots.apply("Big text \"AARYAN\" and title \"SUMMER\"", slots)
        assertEquals("Big text \"RIYA\" and title \"SUMMER\"", out)
    }

    @Test
    fun replacesBareAndCurlyQuotedMentions() {
        val prompt = "place the word \u201cARYAN\u201d in VERY LARGE letters. The word ARYAN must be spelled exactly; Aryan-style font"
        val slots = TextSlots.resolve(TextSlots.detect("", prompt), emptyList(), mapOf("ARYAN" to "Riya"))
        val out = TextSlots.apply(prompt, slots)
        assertFalse(out.contains("aryan", ignoreCase = true))
        assertTrue(out.contains("\u201cRIYA\u201d") && out.contains("The word RIYA must"))
    }

    @Test
    fun libraryPromptIsKeptIntactNotWrapped() {
        val base = "Cinematic portrait, golden hour, 85mm lens, bold text \"Riya\""
        val request = PersonalizationRequest(task = PromptComposer.DEFAULT_ADAPT_TASK, basePrompt = base, baseTitle = "Poster")
        val out = PromptComposer.compose(request, RequestAnalyzer.analyze(request.task, base), emptyList())
        assertTrue(out.startsWith(base))
        assertFalse(out.contains("Act as"))
    }
}
