package ai.achaialabs.helios.personalai.sources

import ai.achaialabs.helios.personalai.data.PersonalContextRepository
import ai.achaialabs.helios.personalai.engine.StopWords
import ai.achaialabs.helios.personalai.model.ContextCategory
import ai.achaialabs.helios.personalai.model.ContextItem
import ai.achaialabs.helios.personalai.model.ContextSource
import ai.achaialabs.helios.personalai.model.SourceDocument

/**
 * Offline extraction of useful facts from documents, emails, calendar titles,
 * file names and photo text. Runs entirely on the device; only the resulting
 * short facts are kept, never the raw content. Everything it finds becomes a
 * *suggestion* the user must approve before Helios uses it.
 */
object ContextExtractor {

    private data class Pattern(val category: ContextCategory, val label: String, val regex: Regex)

    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val sentencePatterns = listOf(
        Pattern(ContextCategory.PROFESSION, "Profession",
            rx("""\b(?:i am|i'm|i work as|working as|my role is|my job is)\s+(?:an?\s+)?([a-z][a-z\s\-&/]{2,40}?)(?:\s+at\s+([A-Z][\w&.\- ]{1,40}))?(?:[.,!\n]|$)""")),
        Pattern(ContextCategory.BUSINESS, "Business",
            rx("""\bmy (?:business|company|startup|brand|shop|store|agency|studio)\s+(?:is\s+)?(?:called\s+|named\s+)?([A-Z][\w&'.\- ]{1,40})""")),
        Pattern(ContextCategory.BUSINESS, "What we offer",
            rx("""\bwe (?:sell|offer|make|provide|build|design)\s+([^.!\n]{3,80})""")),
        Pattern(ContextCategory.AUDIENCE, "Audience",
            rx("""\bour (?:customers|clients|audience|users|followers) (?:are\s+)?([^.!\n]{3,80})""")),
        Pattern(ContextCategory.INTERESTS, "Interest",
            rx("""\bi (?:love|enjoy|am passionate about|am into)\s+([^.!\n]{3,60})""")),
        Pattern(ContextCategory.GOALS, "Goal",
            rx("""\b(?:my goal is to|i want to|i'm planning to|i am planning to|we aim to)\s+([^.!\n]{3,80})""")),
        Pattern(ContextCategory.PREFERENCES, "Preference",
            rx("""\bi (?:prefer|always use|usually use)\s+([^.!\n]{3,60})"""))
    )

    private val titleWords = listOf(
        "founder", "co-founder", "ceo", "cto", "owner", "manager", "director", "engineer",
        "developer", "designer", "consultant", "marketer", "freelancer", "photographer",
        "teacher", "student", "doctor", "lawyer", "writer", "creator", "artist", "analyst",
        "architect", "coach", "chef", "nurse", "accountant", "entrepreneur", "product manager"
    )

    private val urlRegex = Regex("""\b(?:https?://)?(?:www\.)?([a-z0-9\-]{2,}\.(?:com|in|co|io|ai|net|org|store|shop|app|tech|studio|design))\b""", RegexOption.IGNORE_CASE)
    private val emojiRegex = Regex("[\\x{1F300}-\\x{1FAFF}\\x{2600}-\\x{27BF}]")

    fun extract(documents: List<SourceDocument>): List<ContextItem> {
        if (documents.isEmpty()) return emptyList()
        val now = PersonalContextRepository.now()
        val found = LinkedHashMap<String, ContextItem>()

        fun add(category: ContextCategory, label: String, value: String, source: ContextSource) {
            val clean = value.trim().trim(',', '.', ';', ':', '-').replace(Regex("\\s+"), " ")
            if (clean.length < 2 || clean.length > 120) return
            val key = category.name + "|" + clean.lowercase()
            if (key !in found) {
                found[key] = ContextItem(
                    id = PersonalContextRepository.newId(),
                    category = category,
                    label = label,
                    value = clean.replaceFirstChar { it.uppercase() },
                    source = source,
                    enabled = false,
                    pendingReview = true,
                    updatedAt = now
                )
            }
        }

        documents.forEach { doc ->
            val text = doc.title + "\n" + doc.text

            sentencePatterns.forEach { p ->
                p.regex.findAll(text).take(3).forEach { m ->
                    val main = m.groupValues[1]
                    if (p.category == ContextCategory.PROFESSION) {
                        if (titleWords.none { main.lowercase().contains(it) }) return@forEach
                        val at = m.groupValues.getOrNull(2).orEmpty()
                        add(p.category, p.label, if (at.isNotBlank()) "$main at $at" else main, doc.source)
                    } else {
                        add(p.category, p.label, main, doc.source)
                    }
                }
            }

            // Signature-style lines: "Asha Rao | Founder, Nova Threads"
            text.lines().map { it.trim() }.filter { it.length in 6..90 }.forEach { line ->
                val lower = line.lowercase()
                val title = titleWords.firstOrNull { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(lower) }
                if (title != null && (line.contains('|') || line.contains(',') || line.contains(" at "))) {
                    add(ContextCategory.PROFESSION, "Role", line.substringAfter('|').trim(), doc.source)
                }
            }

            urlRegex.findAll(text).take(2).forEach { m ->
                val domain = m.groupValues[1].lowercase()
                if (domain !in IGNORED_DOMAINS) add(ContextCategory.BUSINESS, "Website", domain, doc.source)
            }
        }

        recurringTopics(documents).forEach { (topic, source) ->
            val category = if (source == ContextSource.CALENDAR || source == ContextSource.DRIVE)
                ContextCategory.PROJECTS else ContextCategory.INTERESTS
            add(category, if (category == ContextCategory.PROJECTS) "Project" else "Topic", topic, source)
        }

        writingStyle(documents)?.let { (style, source) ->
            add(ContextCategory.WRITING_STYLE, "Writing style", style, source)
        }

        return found.values.take(MAX_SUGGESTIONS)
    }

    /** Words/phrases that keep coming up in titles (events, files, subjects). */
    private fun recurringTopics(documents: List<SourceDocument>): List<Pair<String, ContextSource>> {
        val counts = HashMap<String, Pair<Int, ContextSource>>()
        documents.forEach { doc ->
            doc.title.lowercase()
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 4 && it !in StopWords.all && it !in GENERIC_TITLE_WORDS && !it.all(Char::isDigit) }
                .distinct()
                .forEach { word ->
                    val (c, s) = counts[word] ?: (0 to doc.source)
                    counts[word] = (c + 1) to s
                }
        }
        return counts.entries
            .filter { it.value.first >= 3 }
            .sortedByDescending { it.value.first }
            .take(5)
            .map { it.key.replaceFirstChar(Char::uppercase) to it.value.second }
    }

    /** Rough tone from the user's own writing (sent emails, documents). */
    private fun writingStyle(documents: List<SourceDocument>): Pair<String, ContextSource>? {
        val writing = documents.filter { it.source == ContextSource.GMAIL || it.source == ContextSource.DOCUMENT }
        val text = writing.joinToString("\n") { it.text }
        if (text.length < 300) return null

        val sentences = text.split(Regex("[.!?]+\\s")).filter { it.isNotBlank() }
        val avgWords = sentences.map { it.split(Regex("\\s+")).size }.average()
        val lower = text.lowercase()
        val casual = listOf("hey", "hi ", "thanks!", "cheers", "lol", "awesome", "cool").count { lower.contains(it) }
        val formal = listOf("dear", "regards", "sincerely", "kindly", "please find").count { lower.contains(it) }
        val emoji = emojiRegex.findAll(text).count()
        val exclaim = text.count { it == '!' }

        val traits = buildList {
            add(if (formal > casual) "Professional and polite" else "Friendly and conversational")
            add(if (avgWords < 14) "short, clear sentences" else "detailed explanations")
            if (emoji >= 3) add("uses emoji")
            if (exclaim >= 5) add("energetic")
        }
        return traits.joinToString(", ") to writing.first().source
    }

    private const val MAX_SUGGESTIONS = 25
    private val IGNORED_DOMAINS = setOf("gmail.com", "google.com", "outlook.com", "yahoo.com", "zoom.us", "youtube.com")
    private val GENERIC_TITLE_WORDS = setOf(
        "meeting", "call", "sync", "weekly", "daily", "untitled", "document", "copy", "final",
        "draft", "invitation", "updated", "reminder", "event", "lunch", "busy", "holiday", "birthday",
        "spreadsheet", "presentation", "folder", "image", "screenshot", "notes", "fwd", "re"
    )
}
