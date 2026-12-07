// SimilarRecommendation.kt

package com.nguyenms.music.models

import com.nguyenms.music.module.catalog.CatalogItem
import com.nguyenms.music.db.entities.LocalItem

data class SimilarRecommendation(
    val title: LocalItem,
    val items: List<CatalogItem>,
)
