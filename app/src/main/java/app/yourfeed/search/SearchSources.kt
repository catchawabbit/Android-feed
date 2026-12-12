package app.yourfeed.search

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import app.yourfeed.data.Pkg

/** An app on the phone that shows in the app drawer. */
data class AppEntry(val pkg: String, val label: String, val intent: Intent)

/** A Settings page that can be opened directly, with words people search for it by. */
data class SettingEntry(val title: String, val keywords: String, val intent: Intent)

object SearchSources {

    /** Every app with an app-drawer icon, except this one. Slow-ish: call off the main thread. */
    fun apps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0)
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                val info = it.activityInfo
                AppEntry(
                    pkg = info.packageName,
                    label = it.loadLabel(pm).toString(),
                    intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(info.packageName, info.name),
                )
            }
            .distinctBy { it.pkg to it.label }
            .sortedBy { it.label.lowercase() }
    }

    /** Settings pages this phone can open. */
    fun settings(context: Context): List<SettingEntry> = listOf(
        SettingEntry("Battery", "battery power usage charge saver", Intent(Intent.ACTION_POWER_USAGE_SUMMARY)),
        SettingEntry("Battery saver", "battery saver power low", Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)),
        SettingEntry("Wi‑Fi", "wifi wi-fi wireless internet network", Intent(Settings.ACTION_WIFI_SETTINGS)),
        SettingEntry("Network & internet", "network internet mobile data sim", Intent(Settings.ACTION_WIRELESS_SETTINGS)),
        SettingEntry("Mobile data usage", "data usage mobile cellular", Intent(Settings.ACTION_DATA_USAGE_SETTINGS)),
        SettingEntry("Airplane mode", "airplane flight mode", Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)),
        SettingEntry("Bluetooth", "bluetooth headphones earbuds pair devices", Intent(Settings.ACTION_BLUETOOTH_SETTINGS)),
        SettingEntry("Connected devices", "connected devices cast nfc", Intent("android.settings.CONNECTED_DEVICE_SETTINGS")),
        SettingEntry("Display", "display brightness screen dark theme font size", Intent(Settings.ACTION_DISPLAY_SETTINGS)),
        SettingEntry("Night Light", "night light blue eye comfort", Intent(Settings.ACTION_NIGHT_DISPLAY_SETTINGS)),
        SettingEntry("Wallpaper & style", "wallpaper style colours colors theme icons", Intent(Intent.ACTION_SET_WALLPAPER)),
        SettingEntry("Sound & vibration", "sound volume ringtone vibration", Intent(Settings.ACTION_SOUND_SETTINGS)),
        SettingEntry("Do Not Disturb", "do not disturb dnd silence focus modes", Intent("android.settings.ZEN_MODE_SETTINGS")),
        SettingEntry("Notifications", "notifications alerts", Intent("android.settings.NOTIFICATION_SETTINGS")),
        SettingEntry("Apps", "apps applications uninstall permissions", Intent(Settings.ACTION_APPLICATION_SETTINGS)),
        SettingEntry("Default apps", "default apps browser launcher home", Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)),
        SettingEntry("Storage", "storage space free memory", Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)),
        SettingEntry("Location", "location gps", Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)),
        SettingEntry("Security", "security lock screen fingerprint face unlock", Intent(Settings.ACTION_SECURITY_SETTINGS)),
        SettingEntry("Privacy", "privacy permissions", Intent(Settings.ACTION_PRIVACY_SETTINGS)),
        SettingEntry("Accessibility", "accessibility talkback magnification", Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)),
        SettingEntry("Languages", "language languages keyboard", Intent(Settings.ACTION_LOCALE_SETTINGS)),
        SettingEntry("Date & time", "date time clock zone", Intent(Settings.ACTION_DATE_SETTINGS)),
        SettingEntry("VPN", "vpn private network", Intent(Settings.ACTION_VPN_SETTINGS)),
        SettingEntry("Digital Wellbeing", "screen time wellbeing bedtime focus", Intent().setPackage(Pkg.WELLBEING).setAction(Intent.ACTION_MAIN)),
        SettingEntry("Developer options", "developer options usb debugging", Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)),
        SettingEntry("About phone", "about phone android version model", Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)),
        SettingEntry("Settings", "settings", Intent(Settings.ACTION_SETTINGS)),
    ).filter { it.intent.resolveActivity(context.packageManager) != null }

    /** Best matches first: name starts with the query, then a word in it does, then it contains it. */
    fun matchApps(apps: List<AppEntry>, query: String): List<AppEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return apps.mapNotNull { app ->
            val label = app.label.lowercase()
            val rank = when {
                label.startsWith(q) -> 0
                label.split(' ', '-', '.').any { it.startsWith(q) } -> 1
                label.contains(q) -> 2
                else -> return@mapNotNull null
            }
            rank to app
        }.sortedBy { it.first }.map { it.second }
    }

    fun matchSettings(settings: List<SettingEntry>, query: String): List<SettingEntry> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return settings.mapNotNull { s ->
            val title = s.title.lowercase()
            val rank = when {
                title.startsWith(q) -> 0
                s.keywords.split(' ').any { it.startsWith(q) } -> 1
                title.contains(q) || s.keywords.contains(q) -> 2
                else -> return@mapNotNull null
            }
            rank to s
        }.sortedBy { it.first }.map { it.second }
    }

    /** Google search for [query], in the Google app when it is there. */
    fun webSearch(query: String): List<Intent> = listOf(
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query).setPackage(Pkg.GOOGLE),
        Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))),
    )

    /** "example.com" or "https://…": something to open as a website rather than search for. */
    fun asWebsite(query: String): Uri? {
        val q = query.trim()
        if (q.contains(' ') || !q.contains('.')) return null
        val withScheme = if (q.startsWith("http://") || q.startsWith("https://")) q else "https://$q"
        val uri = Uri.parse(withScheme)
        val host = uri.host ?: return null
        return if (host.substringAfterLast('.').length >= 2 && host.substringAfterLast('.').all { it.isLetter() }) uri else null
    }
}
