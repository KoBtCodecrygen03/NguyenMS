// ArtistListRecommendation.kt

package com.nguyenms.music.models

import com.nguyenms.music.module.catalog.CatalogItem

data class ArtistGroup(
    val artistName: String,
    val artistId: String?,
    val artistThumbnailUrl: String?,
    val items: List<CatalogItem>,
)
