package com.slamj.spira

/**
 * A kind of indoor plant. [water] is days between waterings in spring, in medium light and a medium pot.
 * [feed] is days between feedings while it grows, or 0 for none. [light] is what it likes, [least] what it puts up with.
 * [soak]: how dry the soil should get first. [dryAir]: it dislikes dry air.
 */
data class Species(
    val id: String, val name: String, val latin: String, val water: Int, val feed: Int, val light: Light, val least: Light,
    val soak: String, val tip: String, val dryAir: Boolean = false,
) {
    /** What to know with pets or small children about. */
    val safety: String get() {
        val text = when (id) {
            "herb" -> "Chives are poisonous to cats and dogs. Mint can upset them too."
            "succulent", "cactus", "other" -> "Some plants like this are poisonous or prickly. Check yours if pets or small children can reach it."
            in PET_HERBS -> "Poisonous to cats and dogs, according to the ASPCA. Keep it out of their reach."
            in POISONOUS, in MORE_POISONOUS -> "Poisonous if chewed. Keep it away from pets and small children."
            in HARMLESS, in MORE_HARMLESS -> "Not poisonous to cats and dogs, according to the ASPCA. Still don't let pets or children eat it."
            else -> "Not on the ASPCA's lists, so don't count on it being safe. Check before pets or small children can reach it."
        }
        return if (id in PRICKLY) "$text It is prickly." else text
    }
    val edible get() = id in EDIBLE

    /** Plants that store water and rot easily. */
    val thrifty get() = water >= 14
}

private val POISONOUS = setOf(
    "monstera", "pothos", "philodendron", "snake", "zz", "peacelily", "aglaonema", "dieffenbachia", "rubber", "fiddle", "benjamin",
    "dracaena", "yucca", "ivy", "anthurium", "begonia", "kalanchoe", "aloe", "jade", "tradescantia", "syngonium", "schefflera",
    "croton", "alocasia", "lemon",
)
private val HARMLESS = setOf(
    "spider", "palm", "areca", "kentia", "calathea", "prayer", "fern", "birdsnest", "orchid", "violet", "christmas", "haworthia",
    "hoya", "peperomia", "pilea", "basil",
)
private val PET_HERBS = setOf("mint", "parsley", "oregano", "chives", "bay", "tomato")
private val PRICKLY = setOf("pricklypear", "mammillaria", "barrel", "bunnyears", "crownthorns", "agave", "foxtail")
private val EDIBLE = setOf(
    "lemon", "basil", "herb", "chili", "tomato", "strawberry", "rosemary", "thyme", "sage", "oregano", "mint", "parsley", "chives",
    "lavender", "lemonbalm", "fig", "bay", "olive", "avocado", "ginger", "pineapple", "coffee",
)
internal const val TOP = "when the top 2–3 cm are dry"
internal const val DAMP = "when the surface is just dry, never bone dry"
internal const val HALF = "when the soil is dry halfway down"
internal const val ALL = "when the soil is dry all the way through"

internal fun s(id: String, name: String, latin: String, water: Int, feed: Int, light: Light, least: Light, soak: String, tip: String, dryAir: Boolean = false) =
    Species(id, name, latin, water, feed, light, least, soak, tip, dryAir)

private val FIRST_SPECIES: List<Species> = listOf(
    s("monstera", "Monstera", "Monstera deliciosa", 8, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Give it a pole to climb and wipe the big leaves now and then."),
    s("pothos", "Pothos", "Epipremnum aureum", 8, 30, Light.MEDIUM, Light.LOW, TOP, "Very forgiving. Cut long vines to make it bushier."),
    s("philodendron", "Heartleaf philodendron", "Philodendron hederaceum", 8, 30, Light.MEDIUM, Light.LOW, TOP, "Easy going. Pinch the tips to keep it full."),
    s("snake", "Snake plant", "Dracaena trifasciata", 18, 60, Light.BRIGHT, Light.LOW, ALL, "Rather too dry than too wet. Keep water out of the middle."),
    s("zz", "ZZ plant", "Zamioculcas zamiifolia", 18, 60, Light.MEDIUM, Light.LOW, ALL, "Stores water in its roots. Leave it be."),
    s("spider", "Spider plant", "Chlorophytum comosum", 7, 30, Light.MEDIUM, Light.LOW, TOP, "Brown tips often come from hard tap water or dry air."),
    s("peacelily", "Peace lily", "Spathiphyllum", 6, 40, Light.MEDIUM, Light.LOW, DAMP, "Droops when thirsty and recovers within hours."),
    s("aglaonema", "Chinese evergreen", "Aglaonema", 9, 40, Light.MEDIUM, Light.LOW, TOP, "Likes warmth. Keep it away from cold windows."),
    s("dieffenbachia", "Dumb cane", "Dieffenbachia", 8, 30, Light.MEDIUM, Light.MEDIUM, TOP, "The sap stings. Wash your hands after cutting it."),
    s("rubber", "Rubber plant", "Ficus elastica", 9, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Dislikes being moved. Wipe the leaves."),
    s("fiddle", "Fiddle-leaf fig", "Ficus lyrata", 8, 30, Light.BRIGHT, Light.BRIGHT, TOP, "Wants a steady, bright spot without draughts."),
    s("benjamin", "Weeping fig", "Ficus benjamina", 8, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Drops leaves after a move. Give it time."),
    s("dracaena", "Dragon tree", "Dracaena marginata", 11, 45, Light.MEDIUM, Light.LOW, HALF, "Sensitive to fluoride in water, which browns the tips."),
    s("yucca", "Yucca", "Yucca elephantipes", 14, 45, Light.SUN, Light.BRIGHT, HALF, "Loves sun and hates wet feet."),
    s("palm", "Parlor palm", "Chamaedorea elegans", 8, 45, Light.MEDIUM, Light.LOW, TOP, "Don't cut the top of a stem; it can't grow again.", true),
    s("areca", "Areca palm", "Dypsis lutescens", 6, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Likes humid air and even watering.", true),
    s("kentia", "Kentia palm", "Howea forsteriana", 9, 45, Light.MEDIUM, Light.LOW, TOP, "Slow and patient. Don't repot often."),
    s("calathea", "Calathea", "Goeppertia", 6, 40, Light.MEDIUM, Light.MEDIUM, DAMP, "Use lukewarm, soft water. Crisp edges mean dry air.", true),
    s("prayer", "Prayer plant", "Maranta leuconeura", 6, 40, Light.MEDIUM, Light.MEDIUM, DAMP, "Folds its leaves at night. Likes humid air.", true),
    s("fern", "Boston fern", "Nephrolepis exaltata", 4, 40, Light.MEDIUM, Light.MEDIUM, DAMP, "Never let it dry out. A bathroom suits it.", true),
    s("birdsnest", "Bird's nest fern", "Asplenium nidus", 7, 45, Light.MEDIUM, Light.LOW, DAMP, "Water the soil, not the nest in the middle.", true),
    s("ivy", "English ivy", "Hedera helix", 6, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Prefers it cool. Watch for spider mites.", true),
    s("anthurium", "Flamingo flower", "Anthurium andraeanum", 7, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Airy soil and warmth keep it flowering.", true),
    s("orchid", "Moth orchid", "Phalaenopsis", 9, 30, Light.BRIGHT, Light.MEDIUM, "when the roots look silvery", "Dunk the bark pot, then let it drain fully. No water in the crown."),
    s("violet", "African violet", "Saintpaulia", 7, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Water from below and keep the leaves dry."),
    s("begonia", "Begonia", "Begonia", 6, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Keep water off the leaves to avoid mildew."),
    s("kalanchoe", "Kalanchoe", "Kalanchoe blossfeldiana", 14, 45, Light.SUN, Light.BRIGHT, ALL, "Cut off faded flowers."),
    s("christmas", "Christmas cactus", "Schlumbergera", 9, 30, Light.BRIGHT, Light.MEDIUM, HALF, "Cool nights in autumn set the buds. Don't move it in bud."),
    s("cactus", "Cactus", "Cactaceae", 21, 60, Light.SUN, Light.BRIGHT, ALL, "Give it a cool, dry rest in winter."),
    s("succulent", "Succulent", "Echeveria and others", 16, 60, Light.SUN, Light.BRIGHT, ALL, "Gritty soil and a draining pot matter most."),
    s("aloe", "Aloe vera", "Aloe vera", 18, 60, Light.SUN, Light.BRIGHT, ALL, "Soft, flat leaves mean too little water or light."),
    s("jade", "Jade plant", "Crassula ovata", 16, 60, Light.SUN, Light.BRIGHT, ALL, "Wrinkled leaves mean it is thirsty."),
    s("haworthia", "Haworthia", "Haworthiopsis", 16, 60, Light.BRIGHT, Light.MEDIUM, ALL, "Keep water out of the rosette."),
    s("hoya", "Wax plant", "Hoya carnosa", 12, 40, Light.BRIGHT, Light.MEDIUM, HALF, "Leave the old flower stalks; it blooms from them again."),
    s("peperomia", "Peperomia", "Peperomia", 11, 40, Light.MEDIUM, Light.MEDIUM, HALF, "Small roots, so a small pot."),
    s("pilea", "Chinese money plant", "Pilea peperomioides", 8, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Turn it weekly so it grows evenly."),
    s("tradescantia", "Inch plant", "Tradescantia", 7, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Root the cuttings to keep it dense."),
    s("syngonium", "Arrowhead plant", "Syngonium", 7, 30, Light.MEDIUM, Light.LOW, TOP, "Trim it if you want it bushy."),
    s("schefflera", "Umbrella plant", "Schefflera", 9, 30, Light.BRIGHT, Light.MEDIUM, TOP, "Leaf drop often means wet soil."),
    s("croton", "Croton", "Codiaeum variegatum", 6, 30, Light.BRIGHT, Light.BRIGHT, TOP, "Colours fade without light.", true),
    s("alocasia", "Elephant ear", "Alocasia", 7, 30, Light.BRIGHT, Light.MEDIUM, TOP, "May rest and drop leaves in winter.", true),
    s("lemon", "Lemon or other citrus", "Citrus", 6, 21, Light.SUN, Light.BRIGHT, TOP, "A cool, bright winter suits it best."),
    s("basil", "Basil", "Ocimum basilicum", 3, 21, Light.SUN, Light.BRIGHT, DAMP, "Pick from the top and pinch off flowers."),
    s("herb", "Kitchen herb", "Mint, parsley, chives", 3, 21, Light.SUN, Light.BRIGHT, DAMP, "Cut often, but never more than a third."),
    s("other", "Something else", "", 8, 45, Light.MEDIUM, Light.LOW, TOP, "Feel the soil before you water, and see how it likes its spot."),
)

/** A getter, so that it does not matter which file is read first. */
val SPECIES: List<Species> by lazy { FIRST_SPECIES + MORE_SPECIES }

private val byId by lazy { SPECIES.associateBy { it.id } }
fun speciesOf(id: String) = byId[id] ?: byId.getValue("other")
