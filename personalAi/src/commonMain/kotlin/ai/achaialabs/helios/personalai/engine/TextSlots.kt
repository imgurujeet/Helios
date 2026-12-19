package ai.achaialabs.helios.personalai.engine

import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem

/** What kind of text a prompt needs from the user. */
enum class SlotKind(
    val question: String,
    val hint: String,
    /** Where a "remember" answer is saved in My Context (null = don't save). */
    val saveAs: ContextCategory?,
    val saveLabel: String,
    /** Words in a context label that mean it holds this value. */
    private val labelWords: List<String>
) {
    NAME("Your name", "e.g. Aaryan", ContextCategory.PERSONAL, "Name", listOf("name", "full name", "my name")),
    BRAND("Brand or business name", "e.g. Aaryan Studios", ContextCategory.BUSINESS, "Business name", listOf("business name", "brand", "company", "shop", "store")),
    TAGLINE("Tagline or slogan", "e.g. Style that speaks", ContextCategory.BUSINESS, "Tagline", listOf("tagline", "slogan")),
    PHONE("Phone number", "e.g. +91 98765 43210", ContextCategory.BUSINESS, "Phone", listOf("phone", "whatsapp", "mobile", "contact number")),
    WEBSITE("Website or handle", "e.g. aaryan.studio or @aaryan", ContextCategory.BUSINESS, "Website", listOf("website", "site", "url", "instagram", "handle")),
    EMAIL("Email", "e.g. hello@aaryan.studio", ContextCategory.BUSINESS, "Email", listOf("email", "e-mail")),
    LOCATION("Place or address", "e.g. Mumbai", ContextCategory.BUSINESS, "Location", listOf("location", "city", "address")),
    DATE("Date or time", "e.g. 25 December, 7 PM", null, "", emptyList()),
    PRICE("Price or offer", "e.g. 50% off", null, "", emptyList()),
    TEXT("Text to show", "What should it say?", null, "", emptyList());

    fun matchesLabel(label: String): Boolean {
        val l = label.lowercase()
        if (this == NAME) {
            // "Name" alone, or a personal name, but not "business name".
            return ("name" in l) && listOf("business", "brand", "company", "shop", "store", "project", "user").none { it in l }
        }
        return labelWords.any { it in l }
    }

    companion object {
        fun guess(text: String): SlotKind {
            val t = text.lowercase()
            return when {
                listOf("brand", "business", "company", "shop", "store", "logo text").any { it in t } -> BRAND
                listOf("tagline", "slogan").any { it in t } -> TAGLINE
                listOf("phone", "number", "whatsapp", "mobile", "contact").any { it in t } -> PHONE
                listOf("website", "url", "site", "handle", "instagram", "@").any { it in t } -> WEBSITE
                "email" in t -> EMAIL
                listOf("city", "location", "address", "place", "venue").any { it in t } -> LOCATION
                listOf("date", "time", "day").any { it in t } -> DATE
                listOf("price", "offer", "discount", "%").any { it in t } -> PRICE
                "name" in t -> NAME
                else -> TEXT
            }
        }
    }
}

/**
 * A piece of text the final prompt needs from the user.
 *
 * @param original text to replace in the prompt (a placeholder like "[Name]" or
 *                 sample text like "AARYAN"); null when it comes from the request
 *                 itself ("…with my name") and is added instead of replaced.
 */
data class TextSlot(
    val key: String,
    val kind: SlotKind,
    val label: String,
    val original: String?,
    val value: String? = null
)

/** Finds, fills and applies the text a prompt needs (names, brand, dates, ...). */
object TextSlots {

    private val bracketed = listOf(
        Regex("""\[([^\[\]\n]{2,40})\]"""),
        Regex("""\{([^\{\}\n]{2,40})\}"""),
        Regex("""<([A-Za-z][^<>\n]{1,40})>""")
    )

    /** `text "AARYAN"`, `reads 'Grand Opening'`, `name: "Riya"` … */
    private val quotedText = Regex(
        """\b(text|texts|reads|reading|says|saying|written|writing|name|named|title|titled|word|words|caption|typography|lettering|letters|logo|headline|signage|sign)\b[^"“”'\n]{0,24}["“']([^"“”'\n]{1,40})["”']""",
        RegexOption.IGNORE_CASE
    )

    private val requestMentions = listOf(
        Regex("""\bmy\s+(?:full\s+)?name\b""", RegexOption.IGNORE_CASE) to SlotKind.NAME,
        Regex("""\bmy\s+(?:brand|business|company|shop|store)(?:'s)?\s+name\b|\bmy\s+brand\b""", RegexOption.IGNORE_CASE) to SlotKind.BRAND,
        Regex("""\bmy\s+(?:phone|mobile|whatsapp|contact)(?:\s+number)?\b""", RegexOption.IGNORE_CASE) to SlotKind.PHONE,
        Regex("""\bmy\s+(?:website|site|instagram|handle)\b""", RegexOption.IGNORE_CASE) to SlotKind.WEBSITE,
        Regex("""\bmy\s+email\b""", RegexOption.IGNORE_CASE) to SlotKind.EMAIL
    )

    /** Placeholder words that are clearly not real content. */
    private val placeholderWords = setOf(
        "your", "name", "text", "here", "brand", "logo", "title", "insert", "add", "date", "phone",
        "number", "website", "tagline", "slogan", "company", "business", "xxx", "xxxx", "subject"
    )

    fun detect(task: String, basePrompt: String?): List<TextSlot> {
        val found = linkedMapOf<String, TextSlot>()
        val prompt = basePrompt.orEmpty()

        // 1. Placeholders in the library prompt: [Your Name], {brand}, <TEXT>.
        bracketed.forEach { regex ->
            regex.findAll(prompt).forEach { m ->
                val inner = m.groupValues[1].trim()
                val words = inner.lowercase().split(Regex("\\W+")).filter { it.isNotBlank() }
                val looksLikePlaceholder = inner.uppercase() == inner && inner.any { it.isLetter() } ||
                    words.any { it in placeholderWords }
                if (looksLikePlaceholder && words.size <= 5) {
                    val kind = SlotKind.guess(inner)
                    found.getOrPut(m.value) {
                        TextSlot(key = m.value, kind = kind, label = labelFor(kind, inner), original = m.value)
                    }
                }
            }
        }

        // 2. Sample text written into the image: text "AARYAN", title "Grand Opening".
        quotedText.findAll(prompt).forEach { m ->
            val keyword = m.groupValues[1].lowercase()
            val sample = m.groupValues[2].trim()
            if (sample.isBlank() || found.values.any { it.original == sample }) return@forEach
            val kind = when {
                keyword.startsWith("name") -> SlotKind.NAME
                keyword == "logo" -> SlotKind.BRAND
                else -> {
                    val g = SlotKind.guess(sample)
                    if (g != SlotKind.TEXT) g
                    // One or two words in capitals, like a name on a poster.
                    else if (sample.split(' ').size <= 2 && sample.all { it.isLetter() || it == ' ' } &&
                        sample.firstOrNull()?.isUpperCase() == true
                    ) SlotKind.NAME
                    else SlotKind.TEXT
                }
            }
            found[sample] = TextSlot(
                key = sample,
                kind = kind,
                label = if (kind == SlotKind.TEXT) "Text instead of “$sample”" else "${kind.question} (replaces “$sample”)",
                original = sample
            )
        }

        // 3. The request itself mentions personal text: "…poster with my name".
        requestMentions.forEach { (regex, kind) ->
            if (regex.containsMatchIn(task) && found.values.none { it.kind == kind }) {
                found["request:${kind.name}"] = TextSlot(
                    key = "request:${kind.name}", kind = kind, label = kind.question, original = null
                )
            }
        }
        return found.values.toList()
    }

    /** Fills slots from remembered answers first, then from My Context. */
    fun resolve(
        slots: List<TextSlot>,
        context: List<ContextItem>,
        answers: Map<String, String>
    ): List<TextSlot> = slots.map { slot ->
        val value = answers[slot.key]
            ?: answers["kind:${slot.kind.name}"]
            ?: if (slot.kind.saveAs != null) {
                context.firstOrNull { it.isUsable && slot.kind.matchesLabel(it.label) }?.value
            } else null
        slot.copy(value = value)
    }

    /** Puts the user's text into the prompt and the request. */
    fun apply(text: String, slots: List<TextSlot>): String {
        var out = text
        slots.forEach { slot ->
            val value = slot.value?.takeIf { it.isNotBlank() } ?: return@forEach
            val original = slot.original
            if (original != null) {
                // Replace every mention (quoted or bare, any case) as a whole word, keeping
                // ALL-CAPS styling when the prompt wrote the sample text in capitals.
                val styled = if (original.length > 1 && original == original.uppercase() && original != original.lowercase())
                    value.uppercase() else value
                val pattern = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(original) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
                out = pattern.replace(out) { styled }
            } else {
                requestMentions.firstOrNull { it.second == slot.kind }?.first?.let { regex ->
                    out = regex.replace(out) { m -> "${m.value} \"$value\"" }
                }
            }
        }
        return out
    }

    private fun labelFor(kind: SlotKind, placeholder: String): String =
        if (kind == SlotKind.TEXT) placeholder.trim('[', ']', '{', '}', '<', '>').replaceFirstChar { it.uppercase() }
        else kind.question
}
