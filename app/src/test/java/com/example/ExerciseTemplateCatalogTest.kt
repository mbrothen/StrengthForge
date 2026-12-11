package com.example

import com.example.data.analytics.AnatomyMuscle
import com.example.data.analytics.BarEquipmentCatalog
import com.example.data.analytics.ExerciseTemplateCatalog
import com.example.data.model.ExerciseTrackingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseTemplateCatalogTest {

    private val validCategories = setOf("Chest", "Back", "Legs", "Shoulders", "Arms", "Core")

    @Test
    fun `all templates have unique ids and names plus valid muscles category and equipment`() {
        val templates = ExerciseTemplateCatalog.TEMPLATES
        assertTrue("Catalog should contain a broad exercise selection", templates.size >= 60)

        val ids = templates.map { it.id }
        assertEquals("Template IDs must be unique", ids.size, ids.toSet().size)

        val names = templates.map { it.name.lowercase() }
        assertEquals("Template names must be unique", names.size, names.toSet().size)

        templates.forEach { tpl ->
            assertTrue("Blank name for ${tpl.id}", tpl.name.isNotBlank())
            assertTrue("Invalid category '${tpl.category}' for ${tpl.id}", tpl.category in validCategories)
            assertTrue("Missing primary muscles for ${tpl.id}", tpl.primaryMuscles.isNotEmpty())
            assertTrue(
                "Invalid equipmentId '${tpl.equipmentId}' for ${tpl.id}",
                tpl.equipmentId in BarEquipmentCatalog.DEFAULT_IDS
            )
            assertTrue("Default sets must be >= 1 for ${tpl.id}", tpl.defaultSets >= 1)
        }
    }

    @Test
    fun `search returns empty list for blank query and ranks prefix or alias matches at top`() {
        assertTrue(ExerciseTemplateCatalog.search("").isEmpty())
        assertTrue(ExerciseTemplateCatalog.search("   ").isEmpty())

        val benchResults = ExerciseTemplateCatalog.search("bench")
        assertTrue(benchResults.isNotEmpty())
        assertTrue(benchResults.any { it.name == "Barbell Bench Press" })

        val rdlResults = ExerciseTemplateCatalog.search("rdl")
        assertTrue(rdlResults.isNotEmpty())
        assertEquals("Romanian Deadlift", rdlResults.first().name)
        assertEquals("Legs", rdlResults.first().category)
        assertTrue(AnatomyMuscle.HAMSTRINGS in rdlResults.first().primaryMuscles)
        assertTrue(AnatomyMuscle.GLUTES in rdlResults.first().primaryMuscles)
        assertEquals(BarEquipmentCatalog.ID_STANDARD_BAR, rdlResults.first().equipmentId)

        val ezResults = ExerciseTemplateCatalog.search("ez curl")
        assertTrue(ezResults.isNotEmpty())
        assertEquals("EZ Bar Bicep Curl", ezResults.first().name)
        assertEquals("Arms", ezResults.first().category)
        assertEquals(BarEquipmentCatalog.ID_EZ_CURL_BAR, ezResults.first().equipmentId)
        assertTrue(AnatomyMuscle.BICEPS in ezResults.first().primaryMuscles)
    }

    @Test
    fun `bodyweight and timed hold templates configure tracking type and non-bar equipment`() {
        val plankResults = ExerciseTemplateCatalog.search("plank")
        val plank = plankResults.firstOrNull { it.name == "Plank" }
        assertNotNull(plank)
        assertEquals(ExerciseTrackingType.TIMED_HOLD, plank!!.trackingType)
        assertEquals("Core", plank.category)
        assertEquals(BarEquipmentCatalog.ID_NO_BAR, plank.equipmentId)
        assertEquals("Timed Hold", plank.equipmentShortLabel())

        val pullUpResults = ExerciseTemplateCatalog.search("pull up")
        val pullUps = pullUpResults.firstOrNull { it.name == "Pull-Ups" }
        assertNotNull(pullUps)
        assertEquals(ExerciseTrackingType.BODYWEIGHT_REPS, pullUps!!.trackingType)
        assertEquals("Back", pullUps.category)
        assertTrue(AnatomyMuscle.LATS in pullUps.primaryMuscles)
        assertEquals("Bodyweight", pullUps.equipmentShortLabel())
    }

    @Test
    fun `search supports muscle and multi-token queries`() {
        val lateralResults = ExerciseTemplateCatalog.search("cable lateral")
        assertTrue(lateralResults.isNotEmpty())
        assertEquals("Cable Lateral Raise", lateralResults.first().name)
        assertEquals("Shoulders", lateralResults.first().category)
        assertEquals(BarEquipmentCatalog.ID_NO_BAR, lateralResults.first().equipmentId)
        assertFalse(ExerciseTemplateCatalog.search("xyz_nonexistent_movement_123").isNotEmpty())
    }
}
