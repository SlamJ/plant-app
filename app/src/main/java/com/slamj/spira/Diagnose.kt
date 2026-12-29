package com.slamj.spira

/** Something you can see on a plant. */
enum class Symptom(val group: String, val label: String) {
    YELLOW_LOWER("Leaves", "Lower leaves turn yellow"),
    YELLOW_NEW("Leaves", "New leaves are pale or yellow"),
    BROWN_TIPS("Leaves", "Brown, dry tips or edges"),
    BROWN_SOFT("Leaves", "Brown or black soft patches"),
    SCORCHED("Leaves", "Bleached or scorched patches"),
    SPOTS("Leaves", "Spots, often with a yellow ring"),
    CURLING("Leaves", "Leaves curl or fold"),
    DROOPING("Leaves", "Drooping or limp"),
    WRINKLED("Leaves", "Thin or wrinkled leaves"),
    DROPPING("Leaves", "Leaves fall off"),
    FADED("Leaves", "Patterns or colours fade"),
    LEGGY("Growth", "Long, thin stems reaching for light"),
    SMALL("Growth", "New leaves are small, or nothing grows"),
    MUSHY("Stem and soil", "Soft, mushy stem or base"),
    SMELL("Stem and soil", "The soil smells sour or rotten"),
    MOULD("Stem and soil", "Mould on the soil"),
    ROOTS_OUT("Stem and soil", "Roots come out of the pot"),
    CRUST("Stem and soil", "White crust on the soil or pot"),
    FLIES("Pests", "Tiny black flies around the soil"),
    WEBS("Pests", "Fine webs or tiny pale dots"),
    COTTON("Pests", "White cottony tufts"),
    BUMPS("Pests", "Brown bumps on stems or leaves"),
    STICKY("Pests", "Sticky leaves"),
    BUGS("Pests", "Small green or black bugs on new growth"),
}

enum class Soil(val label: String) { WET("Wet"), MOIST("Slightly moist"), DRY("Dry"), BONE_DRY("Bone dry"), UNSURE("Not sure") }

/** [fix] is what to do. [task] goes on the to-do list if you want it to. [water] is +1 to water more seldom, -1 more often. */
data class Cause(val title: String, val fix: String, val task: String, val water: Int = 0, val feeds: Boolean = false, val spray: Boolean = false)

data class Finding(val cause: Cause, val score: Int, val why: List<String>)

private val OVER = Cause("Too much water", "Let the soil dry well before the next watering. Empty any water from the saucer.", "Check that the soil has dried", 1)
private val ROT = Cause("Root rot", "Take it out of the pot. Cut away brown, mushy roots and repot in fresh, airy soil in a pot with a hole. Water sparingly afterwards.", "Check the roots for rot", 1)
private val UNDER = Cause("Too little water", "Feel the soil first. If it is dry, water thoroughly until it runs out of the bottom. If the soil has shrunk from the pot, stand it in water for half an hour.", "Give it a good soak", -1)
private val SUN = Cause("Too much sun", "Move it a step back from the window, or hang a thin curtain. Burnt patches don't heal, but new leaves will be fine.", "Move it out of the strong sun")
private val DARK = Cause("Too little light", "Move it closer to a window. Turn it now and then. In the dark months a grow lamp helps.", "Move it closer to a window")
private val AIR = Cause("Air too dry", "Group it with other plants, set the pot on a tray of wet pebbles, or use a humidifier. Keep it away from radiators.", "Raise the humidity around it")
private val COLD = Cause("Cold or draughts", "Move it away from cold glass, open doors and heat from radiators. Most indoor plants like 18–24 °C.", "Move it away from the draught")
private val HUNGRY = Cause("Hungry", "Feed it with half-strength plant food while it is growing, from March to September.", "Feed it at half strength", feeds = true)
private val SALT = Cause("Salt from food or hard water", "Flush the pot with plenty of water and let it drain. Feed less, or use filtered or rain water.", "Flush the soil", 0)
private val ROOTS = Cause("Pot too small", "Repot into a pot 2–5 cm wider, ideally in spring.", "Repot into a bigger pot")
private val MITES = Cause("Spider mites", "Shower the leaves, both sides. Then wipe with mild soapy water or neem oil, weekly for a month. Keep it apart from other plants.", "Treat for spider mites", spray = true)
private val MEALY = Cause("Mealybugs", "Dab each tuft with a cotton swab dipped in rubbing alcohol. Try one leaf first, and keep the alcohol away from flames. Check weekly. Keep it apart from other plants.", "Treat for mealybugs", spray = true)
private val SCALE = Cause("Scale insects", "Scrape or wipe the bumps off, then treat with soapy water or neem oil for a few weeks. Keep it apart.", "Treat for scale", spray = true)
private val APHID = Cause("Aphids", "Rinse them off, then spray with mild soapy water every few days until they are gone.", "Treat for aphids", spray = true)
private val GNAT = Cause("Fungus gnats", "Let the top of the soil dry out between waterings. Yellow sticky traps catch the adults.", "Put up sticky traps for gnats", 1)
private val SPOT = Cause("Leaf spot disease", "Cut off the spotted leaves, keep the leaves dry and give it more air. Don't mist it.", "Remove spotted leaves")
private val OLD = Cause("Normal ageing", "An old leaf now and then is nothing to worry about. Pick it off and keep an eye on the rest.", "Look again for more yellow leaves")

val DOCTOR_CAUSES = listOf(OVER, ROT, UNDER, SUN, DARK, AIR, COLD, HUNGRY, SALT, ROOTS, MITES, MEALY, SCALE, APHID, GNAT, SPOT, OLD)

/**
 * The likeliest reasons, best first, at most three. Every point comes with a reason that can be shown.
 * This is a set of rules of thumb, not a lab: it says what to check first.
 */
fun diagnose(p: Plant, seen: Set<Symptom>, soil: Soil, today: Long): List<Finding> {
    if (seen.isEmpty()) return emptyList()
    val kind = p.kind
    val score = linkedMapOf<Cause, Int>(); val why = mutableMapOf<Cause, MutableList<String>>()
    fun add(c: Cause, points: Int, reason: String) { score[c] = (score[c] ?: 0) + points; if (points > 0) why.getOrPut(c) { mutableListOf() }.let { if (reason !in it) it.add(reason) } }
    fun sign(s: Symptom, vararg causes: Pair<Cause, Int>) { if (s in seen) causes.forEach { (c, n) -> add(c, n, s.label) } }

    sign(Symptom.YELLOW_LOWER, OVER to 3, UNDER to 1, HUNGRY to 1, OLD to 2, DARK to 1)
    sign(Symptom.YELLOW_NEW, HUNGRY to 3, DARK to 1, SALT to 1)
    sign(Symptom.BROWN_TIPS, UNDER to 2, AIR to 3, SALT to 2)
    sign(Symptom.BROWN_SOFT, OVER to 3, ROT to 2, SPOT to 1, COLD to 1)
    sign(Symptom.SCORCHED, SUN to 5)
    sign(Symptom.SPOTS, SPOT to 4, OVER to 1)
    sign(Symptom.CURLING, UNDER to 2, AIR to 1, COLD to 1, MITES to 1, APHID to 1, SUN to 1)
    sign(Symptom.DROOPING, OVER to 2, UNDER to 2, COLD to 1, ROOTS to 1)
    sign(Symptom.WRINKLED, UNDER to 3, ROT to 1, SUN to 1)
    sign(Symptom.DROPPING, OVER to 2, COLD to 2, DARK to 1, UNDER to 1)
    sign(Symptom.FADED, DARK to 4, SUN to 2, HUNGRY to 1)
    sign(Symptom.LEGGY, DARK to 5)
    sign(Symptom.SMALL, DARK to 2, HUNGRY to 2, ROOTS to 2)
    sign(Symptom.MUSHY, ROT to 6, OVER to 3)
    sign(Symptom.SMELL, ROT to 5, OVER to 2)
    sign(Symptom.MOULD, OVER to 3, GNAT to 1)
    sign(Symptom.ROOTS_OUT, ROOTS to 5)
    sign(Symptom.CRUST, SALT to 4)
    sign(Symptom.FLIES, GNAT to 6, OVER to 2)
    sign(Symptom.WEBS, MITES to 6, AIR to 1)
    sign(Symptom.COTTON, MEALY to 6)
    sign(Symptom.BUMPS, SCALE to 6)
    sign(Symptom.STICKY, SCALE to 2, APHID to 2, MEALY to 2)
    sign(Symptom.BUGS, APHID to 6)

    // What else is known only counts for causes that something you saw points to.
    fun also(c: Cause, points: Int, reason: String) { if ((score[c] ?: 0) > 0) add(c, points, reason) }
    when (soil) {
        Soil.WET -> { also(OVER, 3, "The soil is wet"); also(ROT, 2, "The soil is wet"); also(GNAT, 1, "The soil is wet"); add(UNDER, -6, "") }
        Soil.MOIST -> { also(OVER, if (kind.thrifty) 2 else 0, "This plant likes to dry out more"); add(UNDER, -3, "") }
        Soil.DRY -> { also(UNDER, if (kind.thrifty) 0 else 2, "The soil is dry"); add(OVER, -2, "") }
        Soil.BONE_DRY -> { also(UNDER, 4, "The soil is bone dry"); add(OVER, -4, ""); add(ROT, -2, "") }
        Soil.UNSURE -> {}
    }
    if (kind.thrifty) { also(OVER, 1, "${kind.name} rots easily when wet"); also(ROT, 1, "${kind.name} rots easily when wet") }
    if (!p.drains) { also(OVER, 2, "The pot has no hole"); also(ROT, 2, "The pot has no hole") }
    if (p.light < kind.least) also(DARK, 3, "Its spot is darker than ${kind.name.lowercase()} likes")
    if (p.light > kind.light) also(SUN, 3, "Its spot is brighter than ${kind.name.lowercase()} likes")
    if (p.light >= kind.light) add(DARK, -2, "")
    if (p.light < Light.BRIGHT) add(SUN, -3, "")
    if (kind.dryAir) also(AIR, 2, "${kind.name} likes humid air")
    val month = java.time.LocalDate.ofEpochDay(today).monthValue
    if (month >= 11 || month <= 3) { also(AIR, 1, "Heated indoor air is dry in winter"); also(DARK, 1, "There is little daylight this time of year"); also(COLD, 1, "Windows are cold this time of year") }
    if (p.factor < 0.9) also(UNDER, 1, "It has often been bone dry")
    if (p.factor > 1.2) also(OVER, 1, "The soil has often stayed wet")
    if (seen.size > 2 && Symptom.YELLOW_LOWER in seen) add(OLD, -3, "")

    // Carnivorous plants and bulbs in flower are not fed.
    if (kind.feed == 0) score.remove(HUNGRY)

    return score.entries.filter { it.value >= 2 }.sortedByDescending { it.value }.take(3).map { Finding(suited(it.key, p, soil), it.value, why[it.key].orEmpty()) }
}

/** The same advice, made safe for this pot and this plant. */
private fun suited(c: Cause, p: Plant, soil: Soil): Cause {
    var fix = c.fix
    if (c == SALT && !p.drains) fix = "Don't flush a pot without a hole. Repot into fresh soil in a pot with one. Feed less, or use filtered or rain water."
    else if (c == SALT && soil == Soil.WET) fix = "Wait until the soil has dried. Then flush the pot with plenty of water and let it drain. Feed less, or use filtered or rain water."
    if (c == UNDER && !p.drains) fix = "Feel the soil first. If it is dry, water a little at a time until it is damp all through. The pot has no hole, so never let water stand in the bottom."
    if (c.spray && p.kind.edible) fix += " You eat this plant: use only products meant for food plants, and rinse before eating."
    return if (fix == c.fix) c else c.copy(fix = fix)
}
