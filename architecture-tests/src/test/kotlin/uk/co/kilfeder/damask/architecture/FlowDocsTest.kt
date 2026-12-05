package uk.co.kilfeder.damask.architecture

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * docs/flows trace each user-visible flow through the code, by file and symbol, so a change
 * finds the one place a rule lives instead of writing a second copy. These checks keep them true:
 * every link must reach a file that still declares the symbol it names, and the prose carries no
 * exact values (those live in code, and a copied number is the kind that drifts).
 */
class FlowDocsTest {
    // Gradle runs tests from the module's directory.
    private val flows = File("../docs/flows")

    private val docs: List<File> by lazy {
        flows.walkTopDown().filter { it.isFile && it.extension == "md" }.toList().also {
            assertTrue(it.isNotEmpty(), "No flow docs found in ${flows.canonicalPath}")
        }
    }

    @Test
    fun `every code link reaches a file that declares the symbol it names`() {
        val broken = docs.flatMap { doc ->
            LINK.findAll(doc.readText()).mapNotNull { match ->
                val (text, target) = match.destructured
                val file = File(doc.parentFile, target.substringBefore('#'))
                val symbol = text.trim('`').substringBefore('(').substringAfterLast('.').trim()
                when {
                    target.startsWith("http") -> null
                    !file.exists() -> "${doc.name}: $target doesn't exist"
                    file.isDirectory || !text.startsWith("`") -> null
                    !declares(file.readText(), symbol) -> "${doc.name}: ${file.name} doesn't declare `$symbol`"
                    else -> null
                }
            }.toList()
        }
        if (broken.isNotEmpty()) fail("Flow docs point at code that has moved:\n  " + broken.joinToString("\n  "))
    }

    @Test
    fun `flows name rules, not values`() {
        val offenders = docs.flatMap { doc ->
            doc.readLines().withIndex()
                .filterNot { (_, line) -> line.startsWith("#") }
                .mapNotNull { (index, line) ->
                    val prose = line.replace(LINK) { "" }.replace(CODE) { "" }
                    if (DIGIT.containsMatchIn(prose)) "${doc.name}:${index + 1}: $line" else null
                }
        }
        if (offenders.isNotEmpty()) {
            fail(
                "Flow docs mustn't copy values from the code; name the constant instead:\n  " +
                    offenders.joinToString("\n  "),
            )
        }
    }

    /**
     * [text] declares [symbol], not merely mentions it: a function, property or type (an
     * extension's receiver allowed), an enum entry, or an SQLDelight query label.
     */
    private fun declares(text: String, symbol: String): Boolean {
        val name = Regex.escape(symbol)
        return listOf(
            """\b(fun|val|var|class|object|interface|typealias)\s+(<[^>]*>\s*)?([\w.<>?, ]+\.)?$name\b""",
            """^\s*$name\s*[,({;]?\s*$""",
            """^\s*$name\s*\(""",
            """^$name:\s*$""",
        ).any { Regex(it, RegexOption.MULTILINE).containsMatchIn(text) }
    }

    private companion object {
        val LINK = Regex("""\[([^\]]+)]\(([^)\s]+)\)""")
        val CODE = Regex("""`[^`]*`""")
        val DIGIT = Regex("""\d""")
    }
}
