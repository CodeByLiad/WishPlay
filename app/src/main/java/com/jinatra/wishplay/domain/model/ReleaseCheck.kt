package com.jinatra.wishplay.domain.model

import java.time.LocalDate

/**
 * The daily check asks one source, which may know only some of a game's platforms. Its dates win;
 * platforms it does not mention are kept. A missing date clears a known one only when the source that
 * gave the old date is the one now saying it has none.
 */
fun mergeCheckedDates(
    old: Map<String, String?>,
    oldEvidence: Map<String, List<ReleaseEvidence>>,
    fresh: Map<String, String?>,
    freshEvidence: Map<String, List<ReleaseEvidence>>
): Map<String, String?> = old + fresh.mapValues { (platform, date) ->
    date ?: run {
        val before = oldEvidence[platform].orEmpty().filter { it.date != null }.map { it.source }
        val now = freshEvidence[platform].orEmpty().filter { it.date == null }.map { it.source }
        if (before.isNotEmpty() && now.containsAll(before)) null else old[platform]
    }
}

enum class DateChange(val headline: String) {
    LATER("was delayed"),
    EARLIER("is coming sooner"),
    ANNOUNCED("has a release date"),
    WITHDRAWN("no longer has a date")
}

/** What happened to the dates of the platforms both lists know, or null when nothing a player cares about did. */
fun dateChange(old: Map<String, String?>, new: Map<String, String?>): DateChange? {
    val changed = (old.keys + new.keys).filter { old[it] != new[it] }
    return when {
        changed.any { old[it] != null && new[it] != null && new[it]!! > old[it]!! } -> DateChange.LATER
        changed.any { old[it] != null && new[it] != null } -> DateChange.EARLIER
        changed.any { old[it] != null && it in new } -> DateChange.WITHDRAWN
        changed.any { old[it] == null && new[it] != null } -> DateChange.ANNOUNCED
        else -> null
    }
}

/** The reminder setting holds one or more of "1 day", "3 days" and "1 week", separated by commas. */
val REMINDER_LEADS = listOf("1 day" to 1L, "3 days" to 3L, "1 week" to 7L)

fun reminderLeads(preference: String): List<Pair<String, Long>> =
    preference.split(",").map { it.trim() }.let { chosen -> REMINDER_LEADS.filter { it.first in chosen } }
        .ifEmpty { listOf("1 week" to 7L) }

/** Adds or removes one lead; the last one cannot be removed. */
fun toggleReminderLead(preference: String, lead: String): String {
    val chosen = reminderLeads(preference).map { it.first }
    val next = if (lead in chosen) chosen - lead else chosen + lead
    return REMINDER_LEADS.map { it.first }.filter { it in next.ifEmpty { chosen } }.joinToString(",")
}

/** A release alert that was due but never shown is still worth showing on the day and the day after. */
fun stillWorthShowing(release: LocalDate, today: LocalDate = LocalDate.now()): Boolean =
    !release.isAfter(today) && !release.isBefore(today.minusDays(1))
