// ItemsPage.kt

package com.nguyenms.music.models

import com.nguyenms.music.module.catalog.CatalogItem

data class ItemsPage(
    val items: List<CatalogItem>,
    val continuation: String?,
)
