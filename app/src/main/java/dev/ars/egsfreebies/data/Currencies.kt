package dev.ars.egsfreebies.data

import java.util.Locale

data class CurrencyOption(
    val code: String,
    val name: String,
    val symbol: String,
)

object Currencies {
    val options: List<CurrencyOption> = listOf(
        CurrencyOption("USD", "Доллар США", "$"),
        CurrencyOption("EUR", "Евро", "€"),
        CurrencyOption("GBP", "Фунт стерлингов", "£"),
        CurrencyOption("RUB", "Российский рубль", "₽"),
        CurrencyOption("UAH", "Украинская гривна", "₴"),
        CurrencyOption("KZT", "Казахстанский тенге", "₸"),
        CurrencyOption("UZS", "Узбекский сум", "сум"),
        CurrencyOption("TRY", "Турецкая лира", "₺"),
        CurrencyOption("PLN", "Польский злотый", "zł"),
        CurrencyOption("CZK", "Чешская крона", "Kč"),
        CurrencyOption("CHF", "Швейцарский франк", "CHF"),
        CurrencyOption("NOK", "Норвежская крона", "kr"),
        CurrencyOption("SEK", "Шведская крона", "kr"),
        CurrencyOption("DKK", "Датская крона", "kr"),
        CurrencyOption("HUF", "Венгерский форинт", "Ft"),
        CurrencyOption("RON", "Румынский лей", "lei"),
        CurrencyOption("BRL", "Бразильский реал", "R$"),
        CurrencyOption("MXN", "Мексиканское песо", "MX$"),
        CurrencyOption("CAD", "Канадский доллар", "C$"),
        CurrencyOption("AUD", "Австралийский доллар", "A$"),
        CurrencyOption("NZD", "Новозеландский доллар", "NZ$"),
        CurrencyOption("JPY", "Японская иена", "¥"),
        CurrencyOption("KRW", "Южнокорейская вона", "₩"),
        CurrencyOption("CNY", "Китайский юань", "¥"),
        CurrencyOption("INR", "Индийская рупия", "₹"),
        CurrencyOption("SGD", "Сингапурский доллар", "S$"),
        CurrencyOption("HKD", "Гонконгский доллар", "HK$"),
    )

    private val byCode = options.associateBy { it.code }

    /** Валюты, цены в которых принято показывать без дробной части. */
    private val zeroDecimalDisplay = setOf(
        "JPY", "KRW", "HUF", "UZS", "VND", "IDR", "CLP", "ISK",
    )

    /** Валюты без разменной единицы: в API Epic Games суммы приходят не в сотых. */
    private val noMinorUnit = setOf(
        "JPY", "KRW", "VND", "CLP", "IDR", "ISK",
    )

    fun find(code: String?): CurrencyOption? =
        byCode[code?.trim()?.uppercase(Locale.ROOT)]

    fun nameFor(code: String): String =
        find(code)?.name ?: code.uppercase(Locale.ROOT)

    fun symbolFor(code: String): String =
        find(code)?.symbol ?: code.uppercase(Locale.ROOT)

    fun isZeroDecimalDisplay(code: String): Boolean =
        code.uppercase(Locale.ROOT) in zeroDecimalDisplay

    fun hasNoMinorUnit(code: String): Boolean =
        code.uppercase(Locale.ROOT) in noMinorUnit

    /** Валюта по символу в локализованной строке цены (нужна для Steam без карты региона и Humble). */
    fun inferFromPriceText(text: String): String? {
        val value = text.replace('\u00A0', ' ').replace('\u202F', ' ')
        return when {
            value.contains("₸") -> "KZT"
            value.contains("руб", ignoreCase = true) || value.contains("₽") -> "RUB"
            value.contains("₴") -> "UAH"
            value.contains("₹") -> "INR"
            value.contains("€") -> "EUR"
            value.contains("£") -> "GBP"
            value.contains("zł", ignoreCase = true) -> "PLN"
            value.contains("Kč") -> "CZK"
            value.contains("CHF", ignoreCase = true) -> "CHF"
            value.contains("R$") -> "BRL"
            value.contains("Mex$") -> "MXN"
            value.contains("C$") -> "CAD"
            value.contains("A$") -> "AUD"
            value.contains("NZ$") -> "NZD"
            value.contains("HK$") -> "HKD"
            value.contains("S$") -> "SGD"
            value.contains("₩") -> "KRW"
            value.contains("￥") || value.contains("¥") -> "JPY"
            value.contains("$") -> "USD"
            else -> null
        }
    }
}
