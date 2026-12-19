package ai.achaialabs.helios.personalai.engine

import ai.achaialabs.helios.personalai.model.ContextItem

/** The kinds of things a user usually wants to change in a prompt. */
enum class PointKind(val label: String, val suggestions: List<String> = emptyList()) {
    TEXT("Text"),
    PERSON("Person"),
    OUTFIT("Outfit"),
    BACKGROUND("Background colour", listOf("white", "black", "pastel pink", "deep navy blue", "warm beige")),
    SETTING("Setting", listOf("a busy city street", "a beach at sunset", "a cosy café", "a rooftop at night")),
    STYLE("Style", listOf("photorealistic", "anime", "3D Pixar-style", "watercolor", "cinematic")),
    LIGHTING("Lighting", listOf("golden hour", "soft studio light", "neon night lights", "dramatic low-key light")),
    ERA("Era", listOf("1970s", "1980s", "1990s", "2000s")),
    RATIO("Aspect ratio", listOf("1:1", "4:5", "9:16", "16:9"))
}

/**
 * One thing in a prompt the user can keep or change.
 *
 * @param original the text as it appears in the prompt (null when the request
 *                 asks for something new, like "…with my name").
 * @param value    what goes in the final prompt; starts as the default
 *                 (the original, or a value from My Context).
 * @param slot     set for text the user types (names, brand, …): those use
 *                 [TextSlots] rules and can be remembered in My Context.
 */
data class KeyPoint(
    val key: String,
    val kind: PointKind,
    val label: String,
    val original: String?,
    val value: String,
    val hint: String = "",
    val suggestions: List<String> = emptyList(),
    val slot: TextSlot? = null,
    /** True when the value came from My Context. */
    val fromContext: Boolean = false
) {
    /** A value is needed (a placeholder or "my name" with nothing to fall back on). */
    val required: Boolean get() = slot != null && (original == null || isPlaceholder(original))
    val changed: Boolean get() = value.isNotBlank() && value != original

    companion object {
        internal fun isPlaceholder(text: String) = text.firstOrNull() in setOf('[', '{', '<')
    }
}

/**
 * Finds the key points of a prompt (text, person, outfit, colours, style, …),
 * so the user can keep each default or change it before Helios builds the
 * final prompt. Pure text rules: instant and fully offline.
 */
object KeyPoints {

    private const val MAX_VISUAL = 6

    private val colorWords = Regex(
        "\\b(red|orange|yellow|green|blue|cyan|teal|turquoise|purple|violet|lavender|pink|magenta|black|white|" +
            "grey|gray|beige|cream|gold|golden|silver|brown|navy|maroon|pastel|sky-blue|peach|mint|olive)\\b",
        RegexOption.IGNORE_CASE
    )

    private val ratio = Regex("""(?<![\d:])(1:1|4:5|5:4|9:16|16:9|3:4|4:3|2:3|3:2|21:9)(?![\d:])""")
    private val era = Regex("""\b(?:(?:early|mid|late)[- ])?(?:19|20)\d0s\b""", RegexOption.IGNORE_CASE)
    private val person = Regex(
        """\b(?:(?:young|old|elderly|middle-aged|teenage|handsome|beautiful|stylish|confident)\s+){0,2}""" +
            """(?:(?:indian|south asian|asian|african|european|american|desi|korean|japanese)\s+)?""" +
            """(?:man|male|woman|female|boy|girl|guy|lady|couple)\b""",
        RegexOption.IGNORE_CASE
    )
    private val outfit = Regex(
        """\b(?:wearing|wears|dressed in|styled in)\s+((?:an?\s+|the\s+)?[^,.;:\n]{2,60}?\b""" +
            """(?:t-shirt|shirt|suit|dress|saree|sari|kurta|jacket|hoodie|blazer|lehenga|sherwani|jeans|outfit|coat|gown|sweater|tee|top))\b""",
        RegexOption.IGNORE_CASE
    )
    private val background = Regex(
        """((?:[a-z/-]+\s+){1,3})(?:solid\s+|plain\s+|gradient\s+)?background\b""",
        RegexOption.IGNORE_CASE
    )
    private val setting = Regex(
        """\b(?:in|at|on)\s+(?:a|an|the)\s+((?:[a-z'-]+\s+){0,3}(?:street|streets|cafe|café|beach|city|park|studio|garden|""" +
            """room|forest|rooftop|market|desert|mountains?|field|office|library|station|road|bridge|alley|lake|river|""" +
            """temple|palace|mall|club|stadium|classroom|kitchen|balcony|terrace|highway))\b""",
        RegexOption.IGNORE_CASE
    )
    private val styles = listOf(
        "ultra-photorealistic", "hyper-realistic", "photorealistic", "anime-inspired", "anime", "cartoon",
        "pixar-style", "3d render", "watercolor", "watercolour", "oil painting", "pencil sketch",
        "digital illustration", "vector illustration", "comic book", "pop art", "cyberpunk", "minimalist",
        "film photography", "polaroid", "vintage", "retro", "cinematic"
    )
    private val lightings = listOf(
        "golden hour", "soft natural light", "natural light", "soft light", "studio lighting", "neon lighting",
        "dramatic lighting", "moody lighting", "cinematic lighting", "warm light", "backlit", "rim light",
        "low-key lighting", "high-key lighting", "sunset light"
    )
    private val articles = setOf("a", "an", "the", "use", "with", "and", "on", "in", "set", "against", "solid", "plain")

    /**
     * Key points for a request: text the prompt needs (from [TextSlots]) plus,
     * for library prompts, the visual details worth changing.
     */
    fun detect(
        task: String,
        basePrompt: String?,
        context: List<ContextItem>,
        answers: Map<String, String>
    ): List<KeyPoint> {
        val slots = TextSlots.resolve(TextSlots.detect(task, basePrompt), context, emptyMap())
        val textPoints = slots.map { slot ->
            val contextValue = slot.value
            val default = contextValue
                ?: slot.original?.takeUnless { KeyPoint.isPlaceholder(it) }
                ?: ""
            val answered = answers[slot.key] ?: answers["kind:${slot.kind.name}"]
            KeyPoint(
                key = slot.key,
                kind = PointKind.TEXT,
                label = if (slot.kind == SlotKind.TEXT) slot.label else slot.kind.question,
                original = slot.original,
                value = answered?.ifBlank { default } ?: default,
                hint = slot.kind.hint,
                slot = slot,
                fromContext = answered == null && contextValue != null
            )
        }

        val visual = if (basePrompt.isNullOrBlank()) emptyList() else visualPoints(basePrompt, textPoints)
            .map { p -> answers[p.key]?.takeIf { it.isNotBlank() }?.let { p.copy(value = it) } ?: p }
        return textPoints + visual
    }

    private fun visualPoints(prompt: String, textPoints: List<KeyPoint>): List<KeyPoint> {
        val taken = textPoints.mapNotNull { it.original?.lowercase() }.toMutableSet()
        val found = mutableListOf<Pair<Int, KeyPoint>>()

        fun add(kind: PointKind, original: String, at: Int, suggestions: List<String> = kind.suggestions) {
            val clean = original.trim()
            if (clean.length < 2 || clean.lowercase() in taken) return
            if (found.any { it.second.kind == kind }) return
            taken += clean.lowercase()
            found += at to KeyPoint(
                key = "kp:${kind.name}:${clean.lowercase()}",
                kind = kind,
                label = kind.label,
                original = clean,
                value = clean,
                suggestions = suggestions.filterNot { it.equals(clean, ignoreCase = true) }
            )
        }

        person.find(prompt)?.let { m -> add(PointKind.PERSON, m.value, m.range.first, personSuggestions(m.value)) }
        outfit.find(prompt)?.let { m ->
            val g = m.groups[1]!!
            add(PointKind.OUTFIT, g.value.replace(Regex("^(?:an?|the)\\s+", RegexOption.IGNORE_CASE), ""), g.range.first,
                listOf("black leather jacket", "white linen shirt", "traditional kurta", "elegant saree"))
        }
        background.findAll(prompt).firstNotNullOfOrNull { m ->
            val words = m.groups[1]!!.value.trim().split(Regex("\\s+")).dropWhile { it.lowercase() in articles }
            val phrase = words.joinToString(" ")
            if (colorWords.containsMatchIn(phrase)) phrase to m.range.first else null
        }?.let { (phrase, at) -> add(PointKind.BACKGROUND, phrase, at) }
        setting.find(prompt)?.let { m -> add(PointKind.SETTING, m.groups[1]!!.value, m.range.first) }
        firstOf(prompt, styles)?.let { (s, at) -> add(PointKind.STYLE, s, at) }
        firstOf(prompt, lightings)?.let { (s, at) -> add(PointKind.LIGHTING, s, at) }
        era.find(prompt)?.let { m -> add(PointKind.ERA, m.value, m.range.first) }
        ratio.find(prompt)?.let { m -> add(PointKind.RATIO, m.value, m.range.first) }

        return found.sortedBy { it.first }.map { it.second }.take(MAX_VISUAL)
    }

    /** The first listed phrase found in the prompt, as written there. */
    private fun firstOf(prompt: String, phrases: List<String>): Pair<String, Int>? =
        phrases.mapNotNull { p ->
            Regex("(?<![\\p{L}-])" + Regex.escape(p) + "(?![\\p{L}-])", RegexOption.IGNORE_CASE)
                .find(prompt)?.let { it.value to it.range.first }
        }.minByOrNull { it.second }

    private val genderSwap = mapOf(
        "man" to "woman", "woman" to "man", "male" to "female", "female" to "male",
        "boy" to "girl", "girl" to "boy", "guy" to "lady", "lady" to "guy"
    )

    private fun personSuggestions(original: String): List<String> {
        val words = original.split(" ")
        val last = words.last().lowercase()
        val swapped = genderSwap[last]?.let { (words.dropLast(1) + it).joinToString(" ") }
        return listOfNotNull(swapped, "young woman", "young man", "couple").distinct()
    }

    /** Builds the final text: user text first, then each changed visual detail. */
    fun apply(text: String, points: List<KeyPoint>): String {
        var out = TextSlots.apply(text, points.mapNotNull { p -> p.slot?.copy(value = p.value.takeIf { it.isNotBlank() }) })
        points.filter { it.slot == null && it.changed && it.original != null }.forEach { p ->
            val pattern = Regex(
                "(?<![\\p{L}\\p{N}])" + Regex.escape(p.original!!) + "(?![\\p{L}\\p{N}])",
                RegexOption.IGNORE_CASE
            )
            out = pattern.replace(out) { p.value }
            if (p.kind == PointKind.PERSON) out = swapPronouns(out, p.original, p.value)
        }
        return out
    }

    private val male = setOf("man", "male", "boy", "guy")
    private val female = setOf("woman", "female", "girl", "lady")

    /** "young man" → "young woman" also turns his/him/he into her/she (and back). */
    private fun swapPronouns(text: String, from: String, to: String): String {
        val a = from.substringAfterLast(' ').lowercase()
        val b = to.substringAfterLast(' ').lowercase()
        val pairs = when {
            a in male && b in female -> listOf("his" to "her", "him" to "her", "he" to "she", "himself" to "herself")
            a in female && b in male -> listOf("her" to "his", "she" to "he", "herself" to "himself")
            else -> return text
        }
        var out = text
        pairs.forEach { (x, y) ->
            out = Regex("\\b$x\\b", RegexOption.IGNORE_CASE).replace(out) { m ->
                if (m.value.first().isUpperCase()) y.replaceFirstChar { it.uppercase() } else y
            }
        }
        return out
    }
}

/** Short, friendly replies for messages that aren't a prompt request ("hi", "thanks"). */
object SmallTalk {
    private val greetings = setOf(
        "hi", "hii", "hiii", "hello", "helo", "hey", "heyy", "hey there", "hi there", "hello there", "yo", "hola",
        "namaste", "good morning", "good afternoon", "good evening", "sup", "whats up", "what's up", "hi helios",
        "hello helios", "hey helios"
    )
    private val thanks = setOf(
        "thanks", "thank you", "thx", "ty", "thanks a lot", "great", "nice", "cool", "awesome", "perfect", "ok",
        "okay", "good", "super", "wow", "love it"
    )
    private val about = setOf(
        "who are you", "what are you", "what can you do", "help", "what is this", "how does this work",
        "what do you do", "how to use"
    )

    /** Too short or vague to build a prompt from ("hllo", "idk", "test"). */
    fun isUnclear(text: String, intent: ai.achaialabs.helios.personalai.model.TaskIntent): Boolean {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return intent == ai.achaialabs.helios.personalai.model.TaskIntent.GENERAL && words.size <= 2
    }

    fun reply(text: String): String? {
        val t = text.lowercase().trim().trim('!', '.', '?', ' ', ',').replace(Regex("\\s+"), " ")
        return when {
            t in greetings -> "Hi! What would you like to create? Try \"Instagram post for my café\", " +
                "\"poster with my name\", or pick a Helios prompt and I'll make it yours."
            t in thanks -> "Glad it helps! Ask for another change, or tell me what to create next."
            t == "how are you" || t == "how r u" -> "Doing great, thanks! What would you like to create today?"
            t in about -> "I turn what you want into a great prompt for Gemini, ChatGPT and other AI tools. " +
                "Tell me what you'd like to make, or start from a Helios prompt: I'll show its key details " +
                "(name, text, colours, style) so you can keep or change each one."
            else -> null
        }
    }
}
