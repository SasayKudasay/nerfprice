package dev.ars.egsfreebies.data

import java.time.Instant

enum class StoreId(
    val key: String,
    val label: String,
    val shortLabel: String,
    val actionLabel: String,
) {
    EPIC("epic", "Epic Games", "Epic", "В Epic"),
    STEAM("steam", "Steam", "Steam", "В Steam"),
    GOG("gog", "GOG", "GOG", "В GOG"),
    PRIME("prime", "Prime Gaming", "Prime", "В Prime"),
    HUMBLE("humble", "Humble Bundle", "Humble", "В Humble"),
    ;

    companion object {
        fun fromKey(key: String?): StoreId? = entries.firstOrNull { it.key == key }
    }
}

/** Временная бесплатная раздача с датами начала и окончания. */
data class Freebie(
    val store: StoreId = StoreId.EPIC,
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

/** Скидка или бесплатная позиция магазина. */
data class Deal(
    val store: StoreId,
    val id: String,
    val title: String,
    val url: String,
    val imageUrl: String,
    val fallbackImageUrl: String = "",
    val imageAspectRatio: Float = 16f / 9f,
    val discountPercent: Int = 0,
    val originalPrice: String = "",
    val finalPrice: String = "",
    val originalAmount: Double? = null,
    val finalAmount: Double? = null,
    /** Валюта числовых сумм originalAmount/finalAmount. */
    val priceCurrency: String = "",
    val isFree: Boolean = false,
    val requiresSubscription: Boolean = false,
    /** Цена пересчитана из другой валюты и помечена знаком «≈». */
    val isConverted: Boolean = false,
    /** Срок окончания акции, если магазин его сообщает. */
    val end: Instant? = null,
)

const val DISCOUNT_PAGE_SIZE = 30

/** Страница скидок: deals — позиции после разбора, scanned — сколько записей вернул API. */
data class DealsPage(
    val deals: List<Deal>,
    val scanned: Int,
)

data class StoredFreebies(
    val current: List<Freebie>,
    val upcoming: List<Freebie>,
)
