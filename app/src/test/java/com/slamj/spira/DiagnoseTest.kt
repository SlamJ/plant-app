package com.slamj.spira

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DiagnoseTest {
    private val may = LocalDate.of(2027, 5, 10).toEpochDay()
    private fun plant(species: String = "monstera", light: Light = Light.BRIGHT, drains: Boolean = true) = Plant(1, "x", species, light = light, drains = drains)
    private fun top(seen: Set<Symptom>, soil: Soil = Soil.UNSURE, p: Plant = plant()) = diagnose(p, seen, soil, may).firstOrNull()?.cause?.title

    @Test fun wetSoilAndYellowLeavesIsTooMuchWater() = assertEquals("Too much water", top(setOf(Symptom.YELLOW_LOWER, Symptom.DROOPING), Soil.WET))
    @Test fun dryAndDroopingIsTooLittle() = assertEquals("Too little water", top(setOf(Symptom.DROOPING), Soil.BONE_DRY))
    @Test fun scorchedIsSun() = assertEquals("Too much sun", top(setOf(Symptom.SCORCHED), p = plant(light = Light.SUN)))
    @Test fun leggyIsDark() = assertEquals("Too little light", top(setOf(Symptom.LEGGY), p = plant(light = Light.LOW)))
    @Test fun websAreMites() = assertEquals("Spider mites", top(setOf(Symptom.WEBS)))
    @Test fun mushAndSmellIsRot() = assertEquals("Root rot", top(setOf(Symptom.MUSHY, Symptom.SMELL), Soil.WET))
    @Test fun brownTipsOnAFernIsDryAir() = assertEquals("Air too dry", top(setOf(Symptom.BROWN_TIPS), Soil.MOIST, plant("fern", Light.MEDIUM)))
    @Test fun aPotWithoutAHoleIsNeverFlushed() {
        val closed = plant(drains = false)
        Symptom.entries.forEach { s -> Soil.entries.forEach { soil -> diagnose(closed, setOf(s), soil, may).forEach {
            assertFalse(it.cause.fix, "runs out of the bottom" in it.cause.fix || "Flush the pot" in it.cause.fix)
        } } }
    }
    @Test fun foodPlantsGetAWarningWithSprays() = assertTrue("You eat this" in diagnose(plant("basil", Light.SUN), setOf(Symptom.BUGS), Soil.MOIST, may).first().cause.fix)
    @Test fun droopingWithUnknownSoilDoesNotStartWithASoak() = assertEquals("Too much water", top(setOf(Symptom.DROOPING)))
    @Test fun nothingSeenSaysNothing() = assertTrue(diagnose(plant(), emptySet(), Soil.WET, may).isEmpty())
    @Test fun everyFindingSaysWhyAndEverySymptomFindsSomething() {
        Symptom.entries.forEach { s ->
            Soil.entries.forEach { soil ->
                val found = diagnose(plant(), setOf(s), soil, may)
                assertTrue("$s $soil", found.size <= 3)
                found.forEach { assertTrue("$s $soil ${it.cause.title}", it.why.isNotEmpty()) }
            }
            assertTrue(s.name, diagnose(plant(), setOf(s), Soil.UNSURE, may).isNotEmpty())
        }
    }
}
