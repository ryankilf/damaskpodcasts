package uk.co.kilfeder.damask.podcasts.presentation.genres

import uk.co.kilfeder.damask.podcasts.core.model.GenreColour
import uk.co.kilfeder.damask.podcasts.core.rotation.Library
import uk.co.kilfeder.damask.podcasts.presentation.format.matchingName

/** A genre to choose in the genre sheet (Import's review, a show's page). */
data class CategoryOptionUi(
    val id: String,
    val name: String,
    /** The genre's colour, for the square beside its name. */
    val hue: GenreHue = GenreHue.GREY,
)

/** The categories matching a search, by the one name-search rule ([matchingName]). */
fun List<CategoryOptionUi>.matching(query: String): List<CategoryOptionUi> = matchingName(query) { it.name }

/**
 * The name a search would create a genre with ("Create “<name>”"): the trimmed [query], or null
 * when it's blank or a genre already has that name, whatever its case.
 */
fun List<CategoryOptionUi>.newGenreName(query: String): String? =
    query.trim().takeIf { name -> name.isNotEmpty() && none { it.name.equals(name, ignoreCase = true) } }

/** Every genre, as genres are listed for choosing or managing: A–Z, with Uncategorised last. */
internal fun Library.sortedCategories() = categories.sortedWith(compareBy({ it.isSystem }, { it.name.lowercase() }))

/** Every genre, as the genre sheet lists them everywhere. */
internal fun Library.categoryOptions(): List<CategoryOptionUi> =
    sortedCategories().map { CategoryOptionUi(it.id.value, it.name, it.colour.toHue()) }

/** The colour of the genre with [id] (grey if it's gone or has none). */
fun List<CategoryOptionUi>.hueOf(id: String): GenreHue = firstOrNull { it.id == id }?.hue ?: GenreHue.GREY

/** The name of the genre with [id], or "" if it's gone. */
fun List<CategoryOptionUi>.nameOf(id: String): String = firstOrNull { it.id == id }?.name.orEmpty()

/** The colour a new genre gets: the least used (Manage genres' New genre, the genre sheet's Create). */
internal fun Library.nextHue(): GenreHue = GenreColour.leastUsed(categories.mapNotNull { it.colour }).toHue()
