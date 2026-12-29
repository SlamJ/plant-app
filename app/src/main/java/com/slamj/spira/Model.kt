package com.slamj.spira

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.roundToInt

/** How much light a spot gets, or a plant likes. */
enum class Light(val label: String, val hint: String) {
    LOW("Low", "Far from a window, or a north window"),
    MEDIUM("Medium", "Near a window, with no direct sun"),
    BRIGHT("Bright", "Right by a bright window, little direct sun"),
    SUN("Direct sun", "The sun shines on the leaves for hours"),
}

/** "Likes bright light", but "likes direct sun". */
val Light.phrase get() = if (this == Light.SUN) "direct sun" else "${label.lowercase()} light"

enum class Kind(val label: String) { WATER("Water"), FEED("Feed"), REPOT("Repot"), TURN("Turn"), MIST("Mist"), OTHER("To do") }

/** What a job was before the last thing you did with it, to take that back. */
data class Before(val due: Long?, val last: Long?, val factor: Double, val entry: Long)

/**
 * Something a plant needs. [every] is days between times; 0 means Spira works it out (water, feed, repot), or only once (OTHER).
 * [due] is an epoch day, or null when a one-off is done. [last] is the day it was last done.
 */
data class Job(val id: Long, val kind: Kind, val title: String = "", val every: Int = 0, val due: Long? = null, val last: Long? = null, val before: Before? = null) {
    val once get() = kind == Kind.OTHER && every == 0
}

/** One line of the history. */
data class Entry(val id: Long, val day: Long, val text: String)

/** [factor] is what watering has taught: above 1 means this plant dries slower than usual. [drains]: the pot has a hole. */
data class Plant(
    val id: Long, val name: String, val species: String = "other", val spot: String = "", val light: Light = Light.MEDIUM, val potCm: Int = 0,
    val drains: Boolean = true, val photo: String = "", val added: Long = 0, val notes: String = "", val factor: Double = 1.0,
    val jobs: List<Job> = emptyList(), val log: List<Entry> = emptyList(),
) {
    val kind get() = speciesOf(species)
    val water get() = jobs.firstOrNull { it.kind == Kind.WATER }
    fun job(id: Long) = jobs.firstOrNull { it.id == id }
}

/** [last] is the highest number given out, for plants, jobs and history lines alike. */
data class Data(val plants: List<Plant> = emptyList(), val last: Long = 0)

fun Data.plant(id: Long) = plants.firstOrNull { it.id == id }
fun Data.edit(id: Long, f: (Plant) -> Plant) = copy(plants = plants.map { if (it.id == id) f(it) else it })

// The schedule

/** Indoors, plants drink less in the dark half of the year. Northern hemisphere. */
private fun season(day: Long) = when (LocalDate.ofEpochDay(day).monthValue) { 11, 12, 1, 2 -> 1.4; 3, 10 -> 1.15; 6, 7, 8 -> 0.9; else -> 1.0 }
fun growing(day: Long) = LocalDate.ofEpochDay(day).monthValue in 3..9

/** Days from one time to the next. */
fun Plant.interval(j: Job, today: Long): Int {
    if (j.every > 0) return j.every
    return when (j.kind) {
        Kind.WATER -> {
            val spotLight = when (light) { Light.LOW -> 1.25; Light.MEDIUM -> 1.0; Light.BRIGHT -> 0.9; Light.SUN -> 0.8 }
            val pot = when { potCm in 1..10 -> 0.8; potCm >= 24 -> 1.2; else -> 1.0 }
            (kind.water * season(today) * spotLight * pot * factor).roundToInt().coerceIn(2, 60)
        }
        Kind.FEED -> kind.feed.takeIf { it > 0 } ?: 60
        Kind.REPOT -> 540
        Kind.TURN -> 14
        Kind.MIST -> 3
        Kind.OTHER -> 0
    }
}

/** Food does a resting plant no good, so feeding waits for March. */
private fun inSeason(j: Job, day: Long): Long {
    if (j.kind != Kind.FEED || growing(day)) return day
    val d = LocalDate.ofEpochDay(day)
    return LocalDate.of(if (d.monthValue > 9) d.year + 1 else d.year, 3, 1).toEpochDay()
}
private fun Plant.next(j: Job, today: Long) = inSeason(j, today + interval(j, today))

/** Adds a plant with water and feeding. [watered] is how many days ago it last got water, or null when you don't know. */
fun Data.addPlant(p: Plant, watered: Int?, today: Long): Data {
    val id = last + 1
    val plant = p.copy(id = id, added = today)
    val water = Job(last + 2, Kind.WATER, last = watered?.let { today - it })
    val due = if (watered == null) today else maxOf(today, today - watered + plant.interval(water, today))
    val feed = Job(last + 3, Kind.FEED)
    val jobs = listOf(water.copy(due = due)) + if (plant.kind.feed > 0) listOf(feed.copy(due = inSeason(feed, today + 30))) else emptyList()
    return copy(plants = plants + plant.copy(jobs = jobs, log = listOf(Entry(last + 4, today, "Added to Spira"))), last = last + 4)
}

fun Data.removePlant(id: Long) = copy(plants = plants.filter { it.id != id })
/** Takes back a delete. */
fun Data.putBack(p: Plant) = if (plant(p.id) != null) this else copy(plants = plants + p, last = maxOf(last, p.id))

/** A new thing to do with a plant. */
fun Data.addJob(plant: Long, kind: Kind, title: String, every: Int, due: Long): Data =
    if (plant(plant) == null) this else edit(plant) { it.copy(jobs = it.jobs + Job(last + 1, kind, title.trim(), every, due)) }.copy(last = last + 1)

fun Data.removeJob(plant: Long, job: Long) = edit(plant) { p -> p.copy(jobs = p.jobs.filter { it.id != job }) }

/** Sets how often and when. */
fun Data.setJob(plant: Long, job: Long, every: Int, due: Long) = edit(plant) { p ->
    p.copy(jobs = p.jobs.map { if (it.id == job) it.copy(every = every, due = due, before = null) else it })
}

/** After the plant's light, pot or kind changed: water again counts from the last time. */
fun Data.reschedule(plant: Long, today: Long) = edit(plant) { p ->
    p.copy(jobs = p.jobs.map { j -> if (j.kind == Kind.WATER && j.last != null && j.due != null) j.copy(due = maxOf(today, j.last + p.interval(j, today)), before = null) else j })
}

const val LOG_KEPT = 200

private fun Data.act(plant: Long, job: Long, today: Long, text: String, f: (Plant, Job) -> Pair<Plant, Job>): Data {
    val p = plant(plant) ?: return this
    val j = p.job(job) ?: return this
    val entry = last + 1
    val (np, nj) = f(p, j)
    val done = nj.copy(before = Before(j.due, j.last, p.factor, entry))
    return edit(plant) { np.copy(jobs = p.jobs.map { if (it.id == job) done else it }, log = (p.log + Entry(entry, today, text)).takeLast(LOG_KEPT)) }.copy(last = entry)
}

/** Done today already, and not due again since. */
fun Job.did(today: Long) = last == today && due != null && due > today

fun Job.name() = if (kind == Kind.OTHER) title else kind.label
private fun Job.did() = when (kind) { Kind.WATER -> "Watered"; Kind.FEED -> "Fed"; Kind.REPOT -> "Repotted"; Kind.TURN -> "Turned"; Kind.MIST -> "Misted"; Kind.OTHER -> "Done: $title" }

/** Done today. A second tick on the same day changes nothing. */
fun Data.done(plant: Long, job: Long, today: Long): Data {
    val j = plant(plant)?.job(job) ?: return this
    if (j.due == null || j.did(today)) return this
    return act(plant, job, today, j.did()) { p, it -> p to it.copy(last = today, due = if (it.once) null else p.next(it, today)) }
}

/** It was bone dry, so water now and come back sooner from now on. */
fun Data.wasDry(plant: Long, today: Long): Data {
    val j = plant(plant)?.water ?: return this
    if (j.did(today)) return this
    return act(plant, j.id, today, "Watered, the soil was bone dry") { p, it ->
        val q = p.copy(factor = (p.factor * 0.85).coerceIn(0.5, 2.0))
        q to it.copy(last = today, due = q.next(it, today))
    }
}

/** Time to water, but the soil is still wet: wait a little, and longer between waterings from now on. */
fun Data.stillWet(plant: Long, today: Long): Data {
    val j = plant(plant)?.water ?: return this
    if (j.due == null || j.due > today + 1) return this
    return act(plant, j.id, today, "Soil still wet, watering waits") { p, it ->
        val q = p.copy(factor = (p.factor * 1.15).coerceIn(0.5, 2.0))
        q to it.copy(due = today + maxOf(2, q.interval(it, today) / 4))
    }
}

/** Not this time. It comes the usual days after it would have; a one-off is dropped. */
fun Data.skip(plant: Long, job: Long, today: Long): Data {
    val j = plant(plant)?.job(job) ?: return this
    if (j.due == null) return this
    return act(plant, job, today, "Skipped: ${j.name().lowercase()}") { p, it -> p to it.copy(due = if (it.once) null else p.next(it, maxOf(today, it.due!!))) }
}

/** Takes back the last thing you did with this job. */
fun Data.undo(plant: Long, job: Long): Data {
    val j = plant(plant)?.job(job) ?: return this
    val b = j.before ?: return this
    return edit(plant) { p ->
        p.copy(factor = if (j.kind == Kind.WATER) b.factor else p.factor, jobs = p.jobs.map { if (it.id == job) it.copy(due = b.due, last = b.last, before = null) else it }, log = p.log.filter { it.id != b.entry })
    }
}

fun Data.note(plant: Long, text: String, today: Long) =
    if (plant(plant) == null || text.isBlank()) this else edit(plant) { it.copy(log = (it.log + Entry(last + 1, today, text.trim())).takeLast(LOG_KEPT)) }.copy(last = last + 1)

/** What needs doing on [today] or before, the most overdue first. */
fun Data.due(today: Long): List<Pair<Plant, Job>> =
    plants.flatMap { p -> p.jobs.filter { it.due != null && it.due <= today }.map { p to it } }
        .sortedWith(compareBy({ it.second.due }, { it.second.kind.ordinal }, { it.first.name.lowercase() }))

fun dayText(day: Long, today: Long): String = when (val n = day - today) {
    0L -> "today"
    1L -> "tomorrow"
    -1L -> "yesterday"
    else -> if (n in 2..13) "in $n days" else if (n in -13..-2) "${-n} days ago"
    else LocalDate.ofEpochDay(day).let { "${it.dayOfMonth} ${it.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)}" + if (it.year != LocalDate.ofEpochDay(today).year) " ${it.year}" else "" }
}

// What Klar sees

/** One job as the to-do app gets it. [due] is null once a one-off is done. [done] is the day it was last done, or null. */
data class Shared(val key: String, val title: String, val due: Long?, val done: Long?)

fun Data.shared(today: Long): List<Shared> = plants.flatMap { p ->
    p.jobs.filter { it.due != null || it.last == today }.map { j ->
        val title = if (j.kind == Kind.OTHER) "${p.name}: ${j.title}" else "${j.kind.label} ${p.name}"
        Shared("${p.id}:${j.id}", title, j.due, j.last)
    }
}

/** What Klar says you did: "done", "undo", "skip" or, for water, "wet" (the soil still is). */
fun Data.report(what: String, key: String, today: Long): Data {
    val ids = key.split(":").mapNotNull { it.toLongOrNull() }
    if (ids.size != 2) return this
    val (p, j) = ids
    return when (what) { "done" -> done(p, j, today); "undo" -> undo(p, j); "skip" -> skip(p, j, today); "wet" -> if (plant(p)?.water?.id == j) stillWet(p, today) else this; else -> this }
}

// The file

private fun <T> JSONArray.each(f: (JSONObject) -> T) = (0 until length()).map { f(getJSONObject(it)) }
private fun JSONObject.longOrNull(name: String) = if (has(name)) getLong(name) else null

fun Data.write(): String = JSONObject().put("app", "spira").put("last", last).put("plants", JSONArray(plants.map { p ->
    JSONObject().put("id", p.id).put("name", p.name).put("species", p.species).put("spot", p.spot).put("light", p.light.name).put("potCm", p.potCm)
        .put("drains", p.drains).put("photo", p.photo).put("added", p.added).put("notes", p.notes).put("factor", p.factor)
        .put("jobs", JSONArray(p.jobs.map { j ->
            JSONObject().put("id", j.id).put("kind", j.kind.name).put("title", j.title).put("every", j.every).putOpt("due", j.due).putOpt("last", j.last)
                .putOpt("before", j.before?.let { JSONObject().putOpt("due", it.due).putOpt("last", it.last).put("factor", it.factor).put("entry", it.entry) })
        }))
        .put("log", JSONArray(p.log.map { JSONObject().put("id", it.id).put("day", it.day).put("text", it.text) }))
})).toString()

/** Throws when this isn't a file from Spira. */
fun read(text: String): Data {
    val o = JSONObject(text)
    require(o.getString("app") == "spira")
    return Data(o.getJSONArray("plants").each { p ->
        Plant(p.getLong("id"), p.getString("name"), p.getString("species"), p.getString("spot"), Light.valueOf(p.getString("light")), p.getInt("potCm"),
            p.getBoolean("drains"), p.getString("photo"), p.getLong("added"), p.getString("notes"), p.getDouble("factor"),
            p.getJSONArray("jobs").each { j ->
                Job(j.getLong("id"), Kind.valueOf(j.getString("kind")), j.getString("title"), j.getInt("every"), j.longOrNull("due"), j.longOrNull("last"),
                    j.optJSONObject("before")?.let { Before(it.longOrNull("due"), it.longOrNull("last"), it.getDouble("factor"), it.getLong("entry")) })
            },
            p.getJSONArray("log").each { Entry(it.getLong("id"), it.getLong("day"), it.getString("text")) })
    }, o.getLong("last"))
}

/** A one-off that was done before today is over. */
fun Data.tidy(today: Long): Data {
    fun over(j: Job) = j.due == null && (j.last ?: 0) < today
    return if (plants.none { p -> p.jobs.any(::over) }) this else copy(plants = plants.map { p -> p.copy(jobs = p.jobs.filterNot(::over)) })
}

/**
 * Puts what a diagnosis suggests on the list. With [adjust] it also changes the watering: for too much water the next one waits,
 * for too little the plant's own water job is due today, so that ticking it counts.
 */
fun Data.advise(plant: Long, cause: Cause, adjust: Boolean, today: Long): Data {
    val p = plant(plant) ?: return this
    var d = note(plant, "Checked: ${cause.title.lowercase()}", today)
    if (adjust && cause.water != 0) d = d.edit(plant) { it.copy(factor = (it.factor * if (cause.water > 0) 1.2 else 0.85).coerceIn(0.5, 2.0)) }.reschedule(plant, today)
    val water = d.plant(plant)!!.water
    if (cause.water < 0 && water != null) return d.setJob(plant, water.id, water.every, today)
    if (adjust && cause.water > 0 && water?.due != null) {
        val wait = today + maxOf(3, d.plant(plant)!!.interval(water, today) / 4)
        if (water.due < wait) d = d.setJob(plant, water.id, water.every, wait)
    }
    if (p.jobs.any { it.kind == Kind.OTHER && it.title == cause.task && it.due != null }) return d
    return d.addJob(plant, Kind.OTHER, cause.task, 0, adviceDay(cause, today))
}

/** Food waits for March, everything else is for today. */
fun adviceDay(cause: Cause, today: Long): Long = if (!cause.feeds || growing(today)) today else
    LocalDate.ofEpochDay(today).let { LocalDate.of(if (it.monthValue > 9) it.year + 1 else it.year, 3, 1).toEpochDay() }
