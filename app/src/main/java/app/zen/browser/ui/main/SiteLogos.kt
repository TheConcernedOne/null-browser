/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/. */

package app.zen.browser.ui.main

import androidx.annotation.DrawableRes
import app.zen.browser.R

/**
 * A well-known site's own mark, shipped with the app so no icon is ever fetched. [hosts] match exactly or as a parent
 * domain, never by name alone: a look-alike address must not get the real logo.
 */
class SiteLogo(@DrawableRes val icon: Int, val name: String, val color: Long, vararg val hosts: String)

/** The mark for a [displayHost], or null for a site without one. */
internal fun siteLogo(host: String): SiteLogo? {
    val name = host.lowercase().substringBefore(':')
    return siteLogos.firstOrNull { logo -> logo.hosts.any { name == it || name.endsWith(".$it") } }
}

internal val GOOGLE_SITES = arrayOf(
    "google.com", "google.co.uk", "google.com.ph", "google.de", "google.fr",
    "google.at", "google.ca", "google.co.in", "google.com.au",
)

/** First match wins, so a product (mail.google.com) comes before its company (google.com). */
internal val siteLogos = listOf(
    SiteLogo(R.drawable.logo_gmail, "Gmail", 0xFFEA4335, "mail.google.com", "gmail.com"),
    SiteLogo(R.drawable.logo_googlecalendar, "Calendar", 0xFF4285F4, "calendar.google.com"),
    SiteLogo(R.drawable.logo_googledrive, "Drive", 0xFF4285F4, "drive.google.com"),
    SiteLogo(R.drawable.logo_googledocs, "Docs", 0xFF4285F4, "docs.google.com"),
    SiteLogo(R.drawable.logo_googlemaps, "Maps", 0xFF4285F4, "maps.google.com"),
    SiteLogo(R.drawable.logo_googlephotos, "Photos", 0xFF4285F4, "photos.google.com"),
    SiteLogo(R.drawable.logo_googlemeet, "Meet", 0xFF00897B, "meet.google.com"),
    SiteLogo(R.drawable.logo_googletranslate, "Translate", 0xFF4285F4, "translate.google.com"),
    SiteLogo(R.drawable.logo_googlekeep, "Keep", 0xFFFFBB00, "keep.google.com"),
    SiteLogo(R.drawable.logo_googlegemini, "Gemini", 0xFF8E75B2, "gemini.google.com"),
    SiteLogo(R.drawable.logo_youtube, "YouTube", 0xFFFF0000, "youtube.com", "youtu.be"),
    SiteLogo(R.drawable.logo_github, "GitHub", 0xFF181717, "github.com"),
    SiteLogo(R.drawable.logo_gitlab, "GitLab", 0xFFFC6D26, "gitlab.com"),
    SiteLogo(R.drawable.logo_stackoverflow, "Stack Overflow", 0xFFF58025, "stackoverflow.com"),
    SiteLogo(R.drawable.logo_ycombinator, "Hacker News", 0xFFF0652F, "news.ycombinator.com"),
    SiteLogo(R.drawable.logo_npm, "npm", 0xFFCB3837, "npmjs.com"),
    SiteLogo(R.drawable.logo_wikipedia, "Wikipedia", 0xFF000000, "wikipedia.org"),
    SiteLogo(R.drawable.logo_reddit, "Reddit", 0xFFFF4500, "reddit.com"),
    SiteLogo(R.drawable.logo_x, "X", 0xFF000000, "x.com", "twitter.com"),
    SiteLogo(R.drawable.logo_facebook, "Facebook", 0xFF0866FF, "facebook.com"),
    SiteLogo(R.drawable.logo_messenger, "Messenger", 0xFF00B2FF, "messenger.com"),
    SiteLogo(R.drawable.logo_instagram, "Instagram", 0xFFFF0069, "instagram.com"),
    SiteLogo(R.drawable.logo_threads, "Threads", 0xFF000000, "threads.net", "threads.com"),
    SiteLogo(R.drawable.logo_whatsapp, "WhatsApp", 0xFF25D366, "whatsapp.com"),
    SiteLogo(R.drawable.logo_telegram, "Telegram", 0xFF26A5E4, "telegram.org", "t.me"),
    SiteLogo(R.drawable.logo_discord, "Discord", 0xFF5865F2, "discord.com"),
    SiteLogo(R.drawable.logo_slack, "Slack", 0xFF4A154B, "slack.com"),
    SiteLogo(R.drawable.logo_linkedin, "LinkedIn", 0xFF0A66C2, "linkedin.com"),
    SiteLogo(R.drawable.logo_pinterest, "Pinterest", 0xFFBD081C, "pinterest.com"),
    SiteLogo(R.drawable.logo_tiktok, "TikTok", 0xFF000000, "tiktok.com"),
    SiteLogo(R.drawable.logo_bluesky, "Bluesky", 0xFF0285FF, "bsky.app"),
    SiteLogo(R.drawable.logo_mastodon, "Mastodon", 0xFF6364FF, "mastodon.social"),
    SiteLogo(R.drawable.logo_quora, "Quora", 0xFFB92B27, "quora.com"),
    SiteLogo(R.drawable.logo_medium, "Medium", 0xFF000000, "medium.com"),
    SiteLogo(R.drawable.logo_twitch, "Twitch", 0xFF9146FF, "twitch.tv"),
    SiteLogo(R.drawable.logo_netflix, "Netflix", 0xFFE50914, "netflix.com"),
    SiteLogo(R.drawable.logo_spotify, "Spotify", 0xFF1ED760, "spotify.com"),
    SiteLogo(R.drawable.logo_soundcloud, "SoundCloud", 0xFFFF5500, "soundcloud.com"),
    SiteLogo(R.drawable.logo_applemusic, "Apple Music", 0xFFFA243C, "music.apple.com"),
    SiteLogo(R.drawable.logo_icloud, "iCloud", 0xFF3693F3, "icloud.com"),
    SiteLogo(R.drawable.logo_apple, "Apple", 0xFF000000, "apple.com"),
    SiteLogo(R.drawable.logo_amazon, "Amazon", 0xFFFF9900, "amazon.com", "amazon.co.uk", "amazon.de", "amazon.fr", "amazon.it", "amazon.es", "amazon.ca", "amazon.in", "amazon.co.jp", "amazon.com.au", "amazon.sg"),
    SiteLogo(R.drawable.logo_ebay, "eBay", 0xFFE53238, "ebay.com", "ebay.co.uk", "ebay.de", "ebay.com.au"),
    SiteLogo(R.drawable.logo_shopee, "Shopee", 0xFFEE4D2D, "shopee.com", "shopee.ph", "shopee.sg", "shopee.com.my", "shopee.co.id", "shopee.co.th", "shopee.vn", "shopee.tw", "shopee.com.br"),
    SiteLogo(R.drawable.logo_paypal, "PayPal", 0xFF003087, "paypal.com"),
    SiteLogo(R.drawable.logo_microsoftoutlook, "Outlook", 0xFF0078D4, "outlook.com", "outlook.live.com", "outlook.office.com", "outlook.office365.com"),
    SiteLogo(R.drawable.logo_microsoftteams, "Teams", 0xFF6264A7, "teams.microsoft.com", "teams.live.com"),
    SiteLogo(R.drawable.logo_microsoftonedrive, "OneDrive", 0xFF0078D4, "onedrive.live.com"),
    SiteLogo(R.drawable.logo_protonmail, "Proton Mail", 0xFF6D4AFF, "mail.proton.me"),
    SiteLogo(R.drawable.logo_proton, "Proton", 0xFF6D4AFF, "proton.me"),
    SiteLogo(R.drawable.logo_duckduckgo, "DuckDuckGo", 0xFFDE5833, "duckduckgo.com"),
    SiteLogo(R.drawable.logo_notion, "Notion", 0xFF000000, "notion.so", "notion.com"),
    SiteLogo(R.drawable.logo_figma, "Figma", 0xFFF24E1E, "figma.com"),
    SiteLogo(R.drawable.logo_canva, "Canva", 0xFF00C4CC, "canva.com"),
    SiteLogo(R.drawable.logo_trello, "Trello", 0xFF0052CC, "trello.com"),
    SiteLogo(R.drawable.logo_dropbox, "Dropbox", 0xFF0061FF, "dropbox.com"),
    SiteLogo(R.drawable.logo_zoom, "Zoom", 0xFF0B5CFF, "zoom.us", "zoom.com"),
    SiteLogo(R.drawable.logo_openai, "ChatGPT", 0xFF412991, "chatgpt.com", "chat.openai.com", "openai.com"),
    SiteLogo(R.drawable.logo_claude, "Claude", 0xFFD97757, "claude.ai"),
    SiteLogo(R.drawable.logo_perplexity, "Perplexity", 0xFF1FB8CD, "perplexity.ai"),
    SiteLogo(R.drawable.logo_imdb, "IMDb", 0xFFF5C518, "imdb.com"),
    SiteLogo(R.drawable.logo_steam, "Steam", 0xFF000000, "steampowered.com", "steamcommunity.com"),
    SiteLogo(R.drawable.logo_google, "Google", 0xFF4285F4, *GOOGLE_SITES),
)
