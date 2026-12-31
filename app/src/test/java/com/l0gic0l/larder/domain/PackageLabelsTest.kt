package com.l0gic0l.larder.domain

import java.time.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageLabelsTest {
    private val text = "FRIENDLY FARMS\nGreek Yogurt\nplain nonfat\nNET WT 32 OZ\nBEST BY 03/14/2027"
    private val lines = listOf("NET WT 32 OZ", "Greek Yogurt", "FRIENDLY FARMS", "plain nonfat", "BEST BY 03/14/2027")

    @Test fun theModelNamesItAndTheRulesReadTheDate() {
        val p = PackageLabels.read(text, lines, """Sure: {"name":"Greek Yogurt 32 oz","brand":"Friendly Farms","category":"DAIRY","date":"2031-01-01"}""")!!
        assertEquals(PackageLabel("Greek Yogurt 32 oz", "Friendly Farms", Category.DAIRY, LocalDate.of(2027, 3, 14)), p)
    }

    @Test fun withoutAModelTheLargestWordsAreTheName() {
        for (reply in listOf(null, "I can't see it", "{broken", "{\"name\":[1],\"brand\":null}", "}{")) {
            val p = PackageLabels.read(text, lines, reply)!!
            assertEquals("$reply", "Greek Yogurt", p.name)
            assertEquals("", p.brand)
            assertEquals(Category.DAIRY, p.category)
            assertNotNull(p.expiry)
        }
    }

    @Test fun aNameThatIsNowhereOnThePackageIsNotBelieved() {
        assertEquals("Greek Yogurt", PackageLabels.read(text, lines, """{"name":"Laundry Detergent","brand":"Tide","category":"CLEANING"}""")!!.name)
        // A picture can say what the text reader has missed.
        assertEquals("Avocado", PackageLabels.read("4225", listOf("4225"), """{"name":"Avocado","brand":"","category":"PRODUCE"}""")!!.name)
    }

    @Test fun nothingComesOfNothing() {
        assertNull(PackageLabels.read("", emptyList(), null))
        val lid = PackageLabels.read("BEST BY DEC 2027", listOf("BEST BY DEC 2027"), null)!!
        assertEquals("" to LocalDate.of(2027, 12, 31), lid.name to lid.expiry)
        assertEquals(Category.OTHER, PackageLabels.read("Thing", listOf("Thing"), """{"name":"Thing","brand":"","category":"FEE"}""")!!.category)
    }

    @Test fun theFormIsASchema() {
        val f = Json.parseToJsonElement(PackageLabels.FORM).jsonObject
        assertEquals(setOf("name", "brand", "category"), f["properties"]!!.jsonObject.keys)
        assertTrue("photo" in PackageLabels.prompt("x", true) && "photo" !in PackageLabels.prompt("x", false))
        assertTrue(PackageLabels.prompt("word ".repeat(2_000), true).length < 2_500)
    }
}
