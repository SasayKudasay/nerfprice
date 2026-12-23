package dev.ars.egsfreebies.data

import java.time.Instant

data class Freebie(
    val kind: String,
    val id: String,
    val title: String,
    val url: String,
    val imageUrl: String,
    val start: Instant,
    val end: Instant,
    val startText: String,
    val endText: String,
)

data class EpicDiscount(
    val id: String,
    val title: String,
    val url: String,
    val imageUrl: String,
    val discountPercent: Int,
    val originalPrice: String,
    val finalPrice: String,
)

data class SteamItem(
    val kind: String,
    val appId: String,
    val title: String,
    val url: String,
    val imageUrl: String,
    val discountPercent: Int,
    val originalPrice: String,
    val finalPrice: String,
) {
    val isFree: Boolean get() = kind == "steam_free"

    /** Steam отдаёт в поиске маленькую капсулу 231×87; для карточки берём header.jpg 460×215. */
    val headerImageUrl: String
        get() = "https://shared.fastly.steamstatic.com/store_item_assets/steam/apps/$appId/header.jpg"
}

data class StoredFreebies(
    val current: List<Freebie>,
    val upcoming: List<Freebie>,
)
