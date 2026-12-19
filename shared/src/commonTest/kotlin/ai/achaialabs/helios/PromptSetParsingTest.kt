package ai.achaialabs.helios

import ai.achaialabs.helios.heliosApp.data.remote.response.parsePromptSet
import ai.achaialabs.helios.heliosApp.domain.model.FeedMedia
import ai.achaialabs.helios.heliosApp.domain.model.PromptSetType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PromptSetParsingTest {

    @Test
    fun carouselWithMediaIsParsed() {
        val set = parsePromptSet(
            """
            {"type":"carousel","title":"7 tips","main_label":"Cover","items":[
              {"id":"a","label":"Tip 1","prompt_text":" slide two ","media_url":"https://x/2.webp","media_aspect_ratio":0.8},
              {"label":"Tip 2","prompt_text":"slide three","media_type":"video","media_url":"https://x/3.mp4","media_thumbnail_url":"https://x/3.webp"}
            ],"future_key":1}
            """.trimIndent(),
            promptId = "p1"
        )!!
        assertEquals(PromptSetType.CAROUSEL, set.type)
        assertEquals("Cover", set.mainLabel)
        assertEquals(2, set.items.size)
        assertEquals("slide two", set.items[0].promptText)
        assertTrue(set.items[0].media is FeedMedia.Image)
        assertTrue(set.items[1].media is FeedMedia.Video)
        assertEquals("p1-1", set.items[1].id)
    }

    @Test
    fun itemsWithoutPromptAreDroppedAndEmptySetIsNull() {
        assertNull(parsePromptSet("""{"type":"carousel","items":[{"label":"x","prompt_text":"  "}]}""", "p"))
        assertNull(parsePromptSet("not json", "p"))
        assertNull(parsePromptSet(null, "p"))
    }

    @Test
    fun unknownTypeMeansVariantsAndMissingMediaReusesPrompt() {
        val set = parsePromptSet("""{"items":[{"prompt_text":"blue version"}]}""", "p")!!
        assertEquals(PromptSetType.VARIANTS, set.type)
        assertNull(set.items[0].media)
    }
}
