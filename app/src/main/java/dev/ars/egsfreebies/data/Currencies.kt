package dev.ars.egsfreebies.data

import dev.ars.egsfreebies.Loc
import dev.ars.egsfreebies.R
import java.util.Locale

data class CurrencyOption(
    val code: String,
    val name: String,
    val symbol: String,
)

object Currencies {
    val options: List<CurrencyOption>
        get() = listOf(
            CurrencyOption("USD", Loc.s(R.string.currency_usd), "$"),
            CurrencyOption("EUR", Loc.s(R.string.currency_eur), "€"),
            CurrencyOption("GBP", Loc.s(R.string.currency_gbp), "£"),
            CurrencyOption("RUB", Loc.s(R.string.currency_rub), "₽"),
            CurrencyOption("UAH", Loc.s(R.string.currency_uah), "₴"),
            CurrencyOption("KZT", Loc.s(R.string.currency_kzt), "₸"),
            CurrencyOption("UZS", Loc.s(R.string.currency_uzs), Loc.s(R.string.currency_symbol_uzs)),
            CurrencyOption("TRY", Loc.s(R.string.currency_try), "₺"),
            CurrencyOption("PLN", Loc.s(R.string.currency_pln), "zł"),
            CurrencyOption("CZK", Loc.s(R.string.currency_czk), "Kč"),
            CurrencyOption("CHF", Loc.s(R.string.currency_chf), "CHF"),
            CurrencyOption("NOK", Loc.s(R.string.currency_nok), "kr"),
            CurrencyOption("SEK", Loc.s(R.string.currency_sek), "kr"),
            CurrencyOption("DKK", Loc.s(R.string.currency_dkk), "kr"),
            CurrencyOption("HUF", Loc.s(R.string.currency_huf), "Ft"),
            CurrencyOption("RON", Loc.s(R.string.currency_ron), "lei"),
            CurrencyOption("BRL", Loc.s(R.string.currency_brl), "R$"),
            CurrencyOption("MXN", Loc.s(R.string.currency_mxn), "MX$"),
            CurrencyOption("CAD", Loc.s(R.string.currency_cad), "C$"),
            CurrencyOption("AUD", Loc.s(R.string.currency_aud), "A$"),
            CurrencyOption("NZD", Loc.s(R.string.currency_nzd), "NZ$"),
            CurrencyOption("JPY", Loc.s(R.string.currency_jpy), "¥"),
            CurrencyOption("KRW", Loc.s(R.string.currency_krw), "₩"),
            CurrencyOption("CNY", Loc.s(R.string.currency_cny), "¥"),
            CurrencyOption("INR", Loc.s(R.string.currency_inr), "₹"),
            CurrencyOption("SGD", Loc.s(R.string.currency_sgd), "S$"),
            CurrencyOption("HKD", Loc.s(R.string.currency_hkd), "HK$"),
        )

    /** Валюты, цены в которых принято показывать без дробной части. */
    private val zeroDecimalDisplay = setOf(
        "JPY", "KRW", "HUF", "UZS", "VND", "IDR", "CLP", "ISK",
    )

    /** Валюты без разменной единицы: в API Epic Games суммы приходят не в сотых. */
    private val noMinorUnit = setOf(
        "JPY", "KRW", "VND", "CLP", "IDR", "ISK",
    )

    fun find(code: String?): CurrencyOption? {
        val normalized = code?.trim()?.uppercase(Locale.ROOT) ?: return null
        return options.firstOrNull { it.code == normalized }
    }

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
            value.contains("\u0440\u0443\u0431", ignoreCase = true) || value.contains("₽") -> "RUB"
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
