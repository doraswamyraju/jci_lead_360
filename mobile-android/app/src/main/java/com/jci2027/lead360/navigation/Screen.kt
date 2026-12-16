package com.jci2027.lead360.navigation

sealed class Screen(val id: String, val title: String, val icon: String) {
    object Dashboard : Screen("dashboard", "Home", "🏛️")
    object Projects : Screen("projects", "Projects", "🚀")
    object Members : Screen("members", "Members", "👥")
    object ScanCard : Screen("scan_card", "Scan Card", "📇")
    object Flyers : Screen("flyers", "Flyers", "⚡")
    object Celebrations : Screen("celebrations", "Celebrations", "🎉")
    object Store : Screen("store", "Store", "🛍️")
    object WebsitePortal : Screen("website_portal", "Chapter Website", "🌐")
    object Resources : Screen("resources", "Brand Resources", "🗂️")
    object Calendar : Screen("calendar", "Calendar", "📅")
    object Lgb : Screen("lgb", "Board & Officers", "🪪")
    object Frames : Screen("frames", "Frames", "📸")
    object Profile : Screen("profile", "Profile", "👤")
    object Vendor : Screen("vendor", "Vendor Portal", "🏪")
}
