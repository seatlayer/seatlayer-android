package io.seatlayer.android.compose

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** How every amount in the native chrome is rendered. */
public fun interface SeatLayerMoneyFormatter {
    public fun format(amount: Double, currency: String): String

    public companion object {
        /**
         * The platform's own formatting for [locale].
         *
         * A currency this device does not know keeps its code beside the
         * number rather than being dressed as the locale's own money.
         *
         * It writes 0 as an amount. The picker says
         * [SeatLayerPickerStrings.free] there, unless the app has a formatter
         * of its own.
         */
        @JvmStatic
        @JvmOverloads
        public fun localized(locale: Locale = Locale.getDefault()): SeatLayerMoneyFormatter =
            LocalizedMoneyFormatter(locale)
    }
}

/** The SDK's own formatting, a type of its own to tell it from one of the app's. */
private class LocalizedMoneyFormatter(private val locale: Locale) : SeatLayerMoneyFormatter {
    override fun format(amount: Double, currency: String): String {
        val formatter = NumberFormat.getCurrencyInstance(locale)
        val known = runCatching { Currency.getInstance(currency) }.getOrNull()
        return if (known == null) {
            val number = NumberFormat.getNumberInstance(locale).apply {
                maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            }
            "${number.format(amount)} $currency".trim()
        } else {
            formatter.currency = known
            formatter.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            formatter.format(amount)
        }
    }
}

/**
 * An amount as the picker prints it. Exactly 0 reads "Free", as on the web; a
 * formatter of the app's own writes that amount too.
 */
internal fun SeatLayerPickerScope.pickerMoney(amount: Double, currency: String): String =
    if (amount == 0.0 && moneyFormatter is LocalizedMoneyFormatter) {
        strings.free
    } else {
        moneyFormatter.format(amount, currency)
    }

/** The name this formatter had before the four SDKs agreed on one. */
@Deprecated("Renamed to SeatLayerMoneyFormatter.", ReplaceWith("SeatLayerMoneyFormatter"))
public typealias SeatLayerPickerMoneyFormatter = SeatLayerMoneyFormatter
