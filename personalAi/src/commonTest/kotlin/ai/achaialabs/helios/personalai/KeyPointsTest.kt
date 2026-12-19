package ai.achaialabs.helios.personalai

import ai.achaialabs.helios.personalai.engine.KeyPoints
import ai.achaialabs.helios.personalai.engine.PointKind
import ai.achaialabs.helios.personalai.engine.SmallTalk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyPointsTest {

    private val poster = "Create a high-quality square 1:1 digital illustration. Show a young Indian male taking a " +
        "mirror selfie, wearing an oversized off-white T-shirt. Use clean bold outlines and a premium " +
        "anime-inspired digital illustration style. BACKGROUND DESIGN: Use a bright cyan/sky-blue solid background. " +
        "Behind the subject, place the word “ARYAN” in VERY LARGE letters. The word ARYAN must be spelled exactly. " +
        "His hair is curly."

    @Test
    fun findsKeyPointsOfALibraryPrompt() {
        val points = KeyPoints.detect("Make this prompt mine", poster, emptyList(), emptyMap())
        val byKind = points.associateBy { it.kind }
        assertEquals("ARYAN", points.first { it.slot != null }.original)
        assertEquals("young Indian male", byKind[PointKind.PERSON]?.original)
        assertEquals("oversized off-white T-shirt", byKind[PointKind.OUTFIT]?.original)
        assertEquals("bright cyan/sky-blue", byKind[PointKind.BACKGROUND]?.original)
        assertEquals("1:1", byKind[PointKind.RATIO]?.original)
        assertNotNull(byKind[PointKind.STYLE])
        // Defaults are the prompt's own values.
        assertTrue(points.all { it.value == (it.original ?: "") || it.slot != null })
    }

    @Test
    fun appliesChangesAndKeepsDefaults() {
        val points = KeyPoints.detect("Make this prompt mine", poster, emptyList(), emptyMap()).map {
            when (it.kind) {
                PointKind.PERSON -> it.copy(value = "young Indian female")
                PointKind.RATIO -> it.copy(value = "9:16")
                else -> if (it.slot != null) it.copy(value = "Riya") else it
            }
        }
        val out = KeyPoints.apply(poster, points)
        assertTrue("young Indian female" in out)
        assertTrue("9:16" in out && "1:1" !in out)
        assertTrue("“RIYA”" in out && "ARYAN" !in out)
        assertTrue("Her hair" in out)
        assertTrue("bright cyan/sky-blue" in out) // unchanged default stays
    }

    @Test
    fun greetingsGetAChatReplyNotAPrompt() {
        assertNotNull(SmallTalk.reply("hi"))
        assertNotNull(SmallTalk.reply("Hello!"))
        assertNotNull(SmallTalk.reply("thanks"))
        assertNull(SmallTalk.reply("Instagram post for my cafe"))
    }
}
