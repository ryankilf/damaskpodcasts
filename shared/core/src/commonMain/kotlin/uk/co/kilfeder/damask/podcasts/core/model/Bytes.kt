package uk.co.kilfeder.damask.podcasts.core.model

/** Sizes, defined once for the whole app: binary units, as phones' storage screens use. */
const val KIBIBYTE: Long = 1024
const val MEBIBYTE: Long = 1024 * KIBIBYTE
const val GIBIBYTE: Long = 1024 * MEBIBYTE

/** How much audio is copied to a file at a time: a download, or Android's copy of what it streamed. */
const val COPY_CHUNK_BYTES: Int = (64 * KIBIBYTE).toInt()
