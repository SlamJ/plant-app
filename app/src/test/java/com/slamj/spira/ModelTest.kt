package com.slamj.spira

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.time.LocalDate

class ModelTest {
    private val may = LocalDate.of(2027, 5, 10).toEpochDay()
    private val dec = LocalDate.of(2026, 12, 29).toEpochDay()
    private fun one(species: String = "monstera", watered: Int? = 0, today: Long = may) = Data().addPlant(Plant(0, "Monty", species), watered, today)
    private val Data.p get() = plants.single()
    private val Data.water get() = p.water!!

    @Test fun aNewPlantGetsWaterAndFood() {
        val d = one()
        assertEquals(may + 8, d.water.due); assertEquals(listOf(Kind.WATER, Kind.FEED), d.p.jobs.map { it.kind })
        assertEquals(may, one(watered = null).water.due)
        assertEquals(may, one(watered = 14).water.due)
        assertEquals(1, one().p.id)
    }
    @Test fun winterWaitsLongerAndFeedingWaitsForSpring() {
        val d = one(today = dec)
        assertEquals(dec + 11, d.water.due)
        assertEquals(LocalDate.of(2027, 3, 1).toEpochDay(), d.p.jobs[1].due)
    }
    @Test fun wateringSetsTheNextTimeOnceADay() {
        var d = one(watered = null).done(1, 2, may)
        assertEquals(may + 8, d.water.due); assertEquals(may, d.water.last)
        assertSame(d, d.done(1, 2, may))
        d = d.undo(1, 2)
        assertEquals(may, d.water.due); assertNull(d.water.last); assertEquals(1, d.p.log.size)
    }
    @Test fun wetSoilMeansLessOftenAndBoneDryMoreOften() {
        val wet = one(watered = null).stillWet(1, may)
        assertTrue(wet.p.factor > 1); assertEquals(may + 2, wet.water.due); assertNull(wet.water.last)
        assertEquals(1.0, wet.undo(1, 2).p.factor, 0.0001)
        val dry = one(watered = null).wasDry(1, may)
        assertTrue(dry.p.factor < 1); assertEquals(may + 7, dry.water.due)
        val early = one()
        assertSame(early, early.stillWet(1, may))
    }
    @Test fun whatIsLearnedStaysInBounds() {
        var d = one(watered = null)
        for (i in 0L..20) d = d.stillWet(1, may + i * 100)
        assertEquals(2.0, d.p.factor, 0.0001)
    }
    @Test fun aOneOffGoesAwayTheDayAfter() {
        var d = one().addJob(1, Kind.OTHER, " Repot ", 0, may)
        val id = d.p.jobs.last().id
        d = d.done(1, id, may)
        assertNull(d.p.job(id)!!.due); assertEquals("Repot", d.p.job(id)!!.title)
        assertNotNull(d.tidy(may).p.job(id)); assertNull(d.tidy(may + 1).p.job(id))
    }
    @Test fun changingThePlantCountsFromTheLastWatering() {
        val d = one().edit(1) { it.copy(species = "cactus") }.reschedule(1, may)
        assertEquals(may + 21, d.water.due)
    }
    @Test fun dueListsTheMostOverdueFirst() {
        val d = one(watered = null).addPlant(Plant(0, "Aloe", "aloe"), null, may - 3)
        assertEquals(listOf("Aloe", "Monty"), d.due(may).map { it.first.name })
    }
    @Test fun skippingAFutureOneMovesItOn() = assertEquals(may + 16, one().report("skip", "1:2", may).water.due)
    @Test fun aJobDueAgainTheSameDayCanBeDoneAgain() {
        val d = one(watered = null).done(1, 2, may).setJob(1, 2, 0, may)
        assertEquals(may + 8, d.done(1, 2, may).water.due)
    }
    @Test fun undoingFoodKeepsWhatWaterTaught() {
        val d = one(watered = null).done(1, 3, may).wasDry(1, may).undo(1, 3)
        assertTrue(d.p.factor < 1)
    }
    @Test fun tooMuchWaterPushesTheNextOneAwayOnce() {
        val over = DOCTOR_CAUSES.first { it.title == "Too much water" }
        val d = one(watered = null).advise(1, over, true, may)
        assertTrue(d.water.due!! >= may + 3); assertEquals(may, d.p.jobs.last().due)
        val again = d.advise(1, over, false, may)
        assertEquals(d.p.factor, again.p.factor, 0.0001); assertEquals(d.p.jobs, again.p.jobs)
    }
    @Test fun tooLittleWaterMakesWaterDueToday() {
        val d = one().advise(1, DOCTOR_CAUSES.first { it.title == "Too little water" }, true, may)
        assertEquals(may, d.water.due); assertEquals(2, d.p.jobs.size)
    }
    @Test fun foodWaitsForMarch() = assertEquals(LocalDate.of(2027, 3, 1).toEpochDay(), adviceDay(DOCTOR_CAUSES.first { it.feeds }, dec))
    @Test fun klarCanSayTheSoilIsWet() {
        assertEquals(may + 2, one(watered = null).report("wet", "1:2", may).water.due)
        one(watered = null).let { assertSame(it, it.report("wet", "1:3", may)) }
    }
    @Test fun aDeleteCanBeTakenBack() = one().let { assertEquals(it.plants, it.removePlant(1).putBack(it.p).plants) }
    @Test fun klarReadsAndReports() {
        var d = one(watered = null)
        val shared = d.shared(may)
        assertEquals("Water Monty", shared[0].title); assertEquals("1:2", shared[0].key); assertEquals(may, shared[0].due)
        d = d.report("done", "1:2", may)
        assertEquals(may, d.shared(may)[0].done)
        assertEquals(may, d.report("undo", "1:2", may).water.due)
        assertEquals(may + 8, one(watered = null).report("skip", "1:2", may).water.due)
        assertSame(d, d.report("done", "nonsense", may)); assertSame(d, d.report("done", "9:9", may)); assertSame(d, d.report("boom", "1:2", may))
    }
    @Test fun aDoneOneOffIsStillToldTheSameDay() {
        var d = one().addJob(1, Kind.OTHER, "Prune", 0, may)
        val id = d.p.jobs.last().id
        d = d.done(1, id, may)
        assertEquals(Shared("1:$id", "Monty: Prune", null, may), d.shared(may).single { it.key == "1:$id" })
        assertTrue(d.shared(may + 1).none { it.key == "1:$id" })
    }
    @Test fun theFileKeepsEverything() {
        val d = one().done(1, 3, may).addJob(1, Kind.OTHER, "x", 5, may).note(1, "hi", may)
        assertEquals(d, read(d.write()))
        assertThrows(Exception::class.java) { read("""{"app":"klar","plants":[],"last":0}""") }
    }
    @Test fun theBackupHoldsThePhotos() {
        val from = Files.createTempDirectory("a").toFile(); val to = Files.createTempDirectory("b").toFile()
        File(from, "p1.jpg").writeText("picture")
        val d = one().edit(1) { it.copy(photo = "p1.jpg") }
        val zip = ByteArrayOutputStream().also { pack(it, d, from) }.toByteArray()
        assertEquals(d, unpack(ByteArrayInputStream(zip), to)); assertEquals("picture", File(to, "p1.jpg").readText())
        assertNull(unpack(ByteArrayInputStream("junk".toByteArray()), to))
    }
    @Test fun everyKindOfPlantIsSound() {
        assertEquals(195, SPECIES.size)
        assertEquals(SPECIES.size, SPECIES.map { it.id }.distinct().size)
        assertEquals(SPECIES.size, SPECIES.map { it.name.lowercase() }.distinct().size)
        assertTrue((MORE_POISONOUS intersect MORE_HARMLESS).isEmpty())
        assertTrue(SPECIES.map { it.id }.containsAll(MORE_POISONOUS + MORE_HARMLESS))
        assertTrue("Poisonous" in speciesOf("lily").safety); assertTrue("don't count on it" in speciesOf("aeonium").safety)
        assertTrue("Not poisonous" in speciesOf("thyme").safety); assertTrue("prickly" in speciesOf("bunnyears").safety)
        SPECIES.forEach { assertTrue(it.id, it.water in 2..30 && it.least <= it.light) }
        assertEquals("other", speciesOf("gone").id)
    }
}
