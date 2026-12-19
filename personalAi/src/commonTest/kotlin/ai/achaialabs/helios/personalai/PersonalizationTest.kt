package ai.achaialabs.helios.personalai

import ai.achaialabs.helios.personalai.engine.ContextRetriever
import ai.achaialabs.helios.personalai.engine.Explanations
import ai.achaialabs.helios.personalai.engine.LocalRulesEngine
import ai.achaialabs.helios.personalai.engine.RequestAnalyzer
import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.PersonalizationRequest
import ai.achaialabs.helios.personalai.model.SourceDocument
import ai.achaialabs.helios.personalai.model.TaskIntent
import ai.achaialabs.helios.personalai.sources.ContextExtractor
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PersonalizationTest {

    private fun item(category: ContextCategory, label: String, value: String, enabled: Boolean = true, pending: Boolean = false) =
        ContextItem(
            id = label + value, category = category, label = label, value = value,
            source = ContextSource.MANUAL, enabled = enabled, pendingReview = pending, updatedAt = 1
        )

    private val me = listOf(
        item(ContextCategory.BUSINESS, "Business name", "Nova Threads, a clothing brand"),
        item(ContextCategory.AUDIENCE, "Audience", "Young professionals in Mumbai"),
        item(ContextCategory.WRITING_STYLE, "Tone", "Friendly and playful")
    )

    @Test
    fun understandsInstagramSalePost() {
        val a = RequestAnalyzer.analyze("I want to create an Instagram post for my clothing business announcing a winter sale.")
        assertEquals(TaskIntent.SOCIAL_POST, a.intent)
        assertEquals("Instagram", a.platform)
    }

    @Test
    fun retrievesBusinessAudienceAndTone() {
        val a = RequestAnalyzer.analyze("Instagram post announcing a winter sale")
        val used = ContextRetriever.retrieve(a, me, emptySet())
        assertEquals(
            setOf(ContextCategory.BUSINESS, ContextCategory.AUDIENCE, ContextCategory.WRITING_STYLE),
            used.map { it.category }.toSet()
        )
        assertEquals(
            "I've personalised your request using your business details, audience and preferred tone.",
            Explanations.forContext(used)
        )
    }

    @Test
    fun neverUsesUnapprovedDisabledOrBlockedContext() {
        val items = me + listOf(
            item(ContextCategory.GOALS, "Goal", "Secret goal", pending = true),
            item(ContextCategory.PREFERENCES, "Pref", "Switched off", enabled = false)
        )
        val a = RequestAnalyzer.analyze("Marketing campaign for my winter sale")
        val used = ContextRetriever.retrieve(a, items, disabledCategories = setOf(ContextCategory.AUDIENCE))
        assertTrue(used.none { it.pendingReview || !it.enabled || it.category == ContextCategory.AUDIENCE })
    }

    @Test
    fun rulesEnginePromptContainsContextAndTask() = runTest {
        val req = PersonalizationRequest(task = "Instagram post announcing a winter sale")
        val a = RequestAnalyzer.analyze(req.task)
        val result = LocalRulesEngine().personalize(req, a, ContextRetriever.retrieve(a, me, emptySet()))
        assertTrue("Nova Threads" in result.prompt)
        assertTrue("winter sale" in result.prompt)
        assertTrue("hashtags" in result.prompt)
    }

    @Test
    fun extractorSuggestsFactsForReview() {
        val docs = listOf(
            SourceDocument(
                ContextSource.DOCUMENT, "About",
                "Hi! I'm a fashion designer at Nova Threads. We sell handmade winter jackets. " +
                    "Our customers are young professionals in Mumbai. Visit novathreads.in"
            )
        )
        val found = ContextExtractor.extract(docs)
        assertTrue(found.all { it.pendingReview && !it.enabled })
        assertTrue(found.any { it.category == ContextCategory.PROFESSION && "designer" in it.value.lowercase() })
        assertTrue(found.any { it.category == ContextCategory.BUSINESS && "jackets" in it.value })
        assertTrue(found.any { it.category == ContextCategory.AUDIENCE })
        assertTrue(found.any { it.value == "Novathreads.in" })
        assertFalse(found.any { it.value.isBlank() })
    }

    @Test
    fun birthdayWishReadsNaturallyAndOffersOptions() = runTest {
        val req = PersonalizationRequest(task = "birthday wish for my bestie")
        val a = RequestAnalyzer.analyze(req.task)
        val result = LocalRulesEngine().personalize(req, a, emptyList())
        assertTrue(result.prompt.startsWith("Write a birthday wish for my bestie."), result.prompt)
        assertFalse("Help me with this" in result.prompt)
        assertTrue("3 options" in result.prompt)
    }
}
