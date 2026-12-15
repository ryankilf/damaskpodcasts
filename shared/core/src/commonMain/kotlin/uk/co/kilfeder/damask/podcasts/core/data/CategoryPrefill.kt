package uk.co.kilfeder.damask.podcasts.core.data

import uk.co.kilfeder.damask.podcasts.core.db.DamaskDatabase
import uk.co.kilfeder.damask.podcasts.core.feed.AppleCategories
import uk.co.kilfeder.damask.podcasts.core.feed.FeedDocument
import uk.co.kilfeder.damask.podcasts.core.model.Category
import uk.co.kilfeder.damask.podcasts.core.model.CategoryId

/**
 * The starting categories and the import prefill (spec › Core concepts › Assignment): each show's
 * suggestion comes from mapping the feed's first `itunes:category` and subcategory through
 * `apple_category_map`. The user confirms or changes every one.
 */
class CategoryPrefill(private val db: DamaskDatabase) {

    /**
     * Seeds Apple's top-level categories and their `apple_category_map` rows. Idempotent: seeded
     * rows have fixed IDs and HLC 0, so they never overwrite a user's rename or delete.
     */
    fun seedAppleCategories() = db.transaction {
        AppleCategories.TOP_LEVEL.forEach { name ->
            val id = AppleCategories.categoryId(name).value
            db.categoryQueries.upsert(id = id, name = name, is_system = 0, deleted = 0, hlc = 0)
            db.appleCategoryMapQueries.upsert(name, "", id, deleted = 0, hlc = 0)
        }
    }

    /**
     * The genre for Apple's [genres] (main one first; [AppleCategories.mainOf] picks the category),
     * through the same Apple-category mapping as a feed's own category. null when none of them is
     * one of Apple's.
     */
    fun categoryForAppleGenres(genres: List<String>): CategoryId? {
        val (apple, subcategory) = AppleCategories.mainOf(genres) ?: return null
        return mapped(apple, subcategory)
    }

    /**
     * The import prefill: the feed's first `itunes:category` (normalised from legacy or misspelled
     * values) and subcategory, looked up in `apple_category_map`. Uncategorised if nothing maps.
     */
    fun prefillCategory(feed: FeedDocument?): CategoryId {
        val first = feed?.categories?.firstOrNull() ?: return Category.UNCATEGORISED_ID
        val apple = AppleCategories.normalise(first.category) ?: return Category.UNCATEGORISED_ID
        return mapped(apple, first.subcategory) ?: Category.UNCATEGORISED_ID
    }

    /** What `apple_category_map` maps Apple's [apple] category and [subcategory] to, if anything. */
    private fun mapped(apple: String, subcategory: String): CategoryId? =
        db.appleCategoryMapQueries.selectPrefill(apple, subcategory).executeAsOneOrNull()?.let(::CategoryId)
}
