package uk.co.kilfeder.damask.podcasts.presentation.app

import java.io.File

/**
 * Space free where [folder] is, or will be: before the first download the folder may not exist
 * yet, so its parent's disk is asked instead. Android and desktop downloads both use it.
 */
fun freeBytesAt(folder: File): Long = (if (folder.exists()) folder else folder.parentFile ?: folder).usableSpace
