package io.github.trysac.baseline_profile_helper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ProfileParserTest {
    @Test
    fun `parses method rule with flags`() {
        val text = "HSPLcom/example/Main;->start(I)V\n"
        val profile = ProfileParser.parse(text)
        assertEquals(1, profile.rules.size)
        val rule = profile.rules[0]
        assertEquals("HSP", rule.flags)
        assertEquals(setOf('H', 'S', 'P'), rule.flags.toSet())
        assertEquals("Lcom/example/Main;", rule.classPattern, "class com.example.Main")
        assertEquals("start", rule.methodName)
        assertEquals("(I)V", rule.methodDescriptor)
        assertEquals(emptyList<String>(), profile.headerComments)
    }

    @Test
    fun `parses class rule with wildcards`() {
        val text = "# header\nHPLcom/example/**;\n"
        val profile = ProfileParser.parse(text)
        assertEquals(1, profile.rules.size)
        assertEquals(listOf("# header"), profile.headerComments)
        val rule = profile.rules[0]
        assertEquals("HP", rule.flags)
        assertEquals("Lcom/example/**;", rule.classPattern)
        assertNull(rule.methodName)
        assertNull(rule.methodDescriptor)
    }

    @Test
    fun `ignores empty lines and comments after rules`() {
        val text = "HPLcom/example/Main;\n\n# comment after\nSLcom/example/Main;->start(I)V\n"
        val profile = ProfileParser.parse(text)
        assertEquals(2, profile.rules.size)
        assertEquals(emptyList<String>(), profile.headerComments)
    }

    @Test
    fun `throws syntax exception with line number for bad line`() {
        val text = "HLcom/example/Main;\nbad line without pattern\n"
        val exception = assertThrows<ProfileSyntaxException> { ProfileParser.parse(text) }
        assertEquals(2, exception.lineNumber)
        assertEquals("bad line without pattern", exception.line)
    }

    @Test
    fun `parses class rule without flags`() {
        val rule = ProfileParser.parse("Lcom/example/Main;\n").rules.single()
        assertEquals("", rule.flags)
        assertEquals("Lcom/example/Main;", rule.classPattern)
        assertNull(rule.methodName)
    }

    @Test
    fun `parses method rule with wildcards`() {
        val rule = ProfileParser.parse("HSPLcom/example/**;->**(**)**\n").rules.single()
        assertEquals("Lcom/example/**;", rule.classPattern)
        assertEquals("**", rule.methodName)
        assertEquals("(**)**", rule.methodDescriptor)
    }

    @Test
    fun `throws syntax exception for a rule that is not complete`() {
        val lines =
            listOf(
                "Lcom/example/Main;->start(I)V",
                "HL;",
                "HLcom/example/Main",
                "HLcom/example/Main;Lcom/example/Other;",
                "HLcom/example/Main;->**(**",
                "HLcom/example/Main;->**(**)",
                "HLcom/example/Main;->**",
            )
        for (line in lines) {
            val exception = assertThrows<ProfileSyntaxException>(line) { ProfileParser.parse(line) }
            assertEquals(1, exception.lineNumber, line)
        }
    }

    @Test
    fun `throws syntax exception for non-upper-case flags`() {
        val text = "aSPLcom/example/Main;\n"
        val exception = assertThrows<ProfileSyntaxException> { ProfileParser.parse(text) }
        assertEquals(1, exception.lineNumber)
    }

    @Test
    fun `throws syntax exception for malformed method descriptor`() {
        val text = "HLcom/example/Main;->start(I\n"
        val exception = assertThrows<ProfileSyntaxException> { ProfileParser.parse(text) }
        assertEquals(1, exception.lineNumber)
    }
}
