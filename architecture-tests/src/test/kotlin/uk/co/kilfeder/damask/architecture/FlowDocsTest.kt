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
    fun `every code link reaches a file that has the symbol it names`() {
        val broken = docs.flatMap { doc ->
            LINK.findAll(doc.readText()).mapNotNull { match ->
                val (text, target) = match.destructured
                val file = File(doc.parentFile, target.substringBefore('#'))
                val symbol = text.trim('`').substringBefore('(').substringAfterLast('.').trim()
                when {
                    target.startsWith("http") -> null
                    !file.exists() -> "${doc.name}: $target doesn't exist"
                    file.isDirectory || !text.startsWith("`") -> null
                    !Regex("""\b${Regex.escape(symbol)}\b""").containsMatchIn(file.readText()) ->
                        "${doc.name}: ${file.name} has no `$symbol`"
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

    private companion object {
        val LINK = Regex("""\[([^\]]+)]\(([^)\s]+)\)""")
        val CODE = Regex("""`[^`]*`""")
        val DIGIT = Regex("""\d""")
    }
}
