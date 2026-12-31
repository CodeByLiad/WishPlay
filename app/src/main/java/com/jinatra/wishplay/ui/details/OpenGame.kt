package com.jinatra.wishplay.ui.details

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jinatra.wishplay.domain.model.Game

/** The game's Android package, when it came from Google Play or a source linked its Play page. */
internal fun playPackage(game: Game): String? {
    if (game.id.startsWith("play_")) runCatching {
        return String(java.util.Base64.getUrlDecoder().decode(game.id.removePrefix("play_")))
    }
    return game.releaseEvidence.values.flatten().map { Uri.parse(it.url) }
        .firstOrNull { it.host == "play.google.com" && it.path == "/store/apps/details" }
        ?.getQueryParameter("id")
}

private fun plain(value: String) = value.lowercase().filter(Char::isLetterOrDigit)

/** Starts the installed game, found by its package or by the name under its launcher icon. */
internal fun installedGame(context: Context, game: Game): Intent? {
    val apps = context.packageManager
    playPackage(game)?.let { id -> apps.getLaunchIntentForPackage(id)?.let { return it } }
    val title = plain(game.title).ifEmpty { return null }
    val match = apps.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .firstOrNull { it.activityInfo.packageName != context.packageName && plain(it.loadLabel(apps).toString()) == title }
    return match?.let { apps.getLaunchIntentForPackage(it.activityInfo.packageName) }
}

internal fun playPage(game: Game): String = playPackage(game)
    ?.let { "https://play.google.com/store/apps/details?id=${Uri.encode(it)}" }
    ?: "https://play.google.com/store/search?q=${Uri.encode(game.title)}&c=apps"
