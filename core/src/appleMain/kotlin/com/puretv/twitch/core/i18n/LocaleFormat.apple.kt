package com.puretv.twitch.core.i18n

import platform.Foundation.*

actual fun systemLanguageTags(): List<String> = NSLocale.preferredLanguages.map { it as String }

private fun formatNumber(number: NSNumber, digits: Int, languageTag: String): String {
    val formatter = NSNumberFormatter().apply {
        locale = NSLocale(localeIdentifier = languageTag)
        numberStyle = NSNumberFormatterDecimalStyle
        minimumFractionDigits = digits.toULong()
        maximumFractionDigits = digits.toULong()
    }
    return checkNotNull(formatter.stringFromNumber(number)).replace('\u202F', '\u00A0')
}

internal actual fun platformFormatInteger(value: Long, languageTag: String): String =
    formatNumber(NSNumber(longLong = value), 0, languageTag)

internal actual fun platformFormatDecimal(value: Double, fractionDigits: Int, languageTag: String): String =
    formatNumber(NSNumber(double = value), fractionDigits, languageTag)

internal actual fun platformFormatDate(epochMs: Long, withYear: Boolean, languageTag: String): String =
    NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = languageTag)
        setLocalizedDateFormatFromTemplate(if (withYear) "yMMMd" else "MMMd")
    }.stringFromDate(NSDate.dateWithTimeIntervalSince1970(epochMs / 1000.0))

internal actual fun platformParseIsoMillis(iso: String): Long? {
    val formatter = NSISO8601DateFormatter()
    if ('.' in iso) formatter.formatOptions = formatter.formatOptions or NSISO8601DateFormatWithFractionalSeconds
    return formatter.dateFromString(iso)?.let { (it.timeIntervalSince1970 * 1000).toLong() }
}
