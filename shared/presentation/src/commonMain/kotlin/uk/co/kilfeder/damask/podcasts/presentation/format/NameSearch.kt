package uk.co.kilfeder.damask.podcasts.presentation.format

/**
 * Searching a list by name as you type, everywhere (the genre sheet, your shows): case-insensitive,
 * spaces tidied, and "&" matches "and" both ways, so "health and" finds "Health & Fitness". An
 * empty query matches everything.
 */
fun <T> List<T>.matchingName(query: String, name: (T) -> String): List<T> {
    val wanted = searchKey(query)
    return if (wanted.isEmpty()) this else filter { searchKey(name(it)).contains(wanted) }
}

private fun searchKey(text: String): String =
    text.lowercase().replace("&", " and ").split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
