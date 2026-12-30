package io.github.trysac.baseline_profile_helper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class NormalizeTest {
    @Test
    fun `normalizing twice gives the same text`() {
        val profile =
            ProfileParser.parse(
                "# header\n" +
                    "HSPLcom/example/Main;->start(I)V\n" +
                    "HLcom/example/Main;->start(I)V\n" +
                    "PPLcom/example/Other;\n" +
                    "SPLcom/example/Other;\n",
            )
        val normalized1 = normalize(profile)
        val normalized2 = normalize(ProfileParser.parse(normalized1))
        assertEquals(normalized1, normalized2)
        // Assert specific expected output
        val expected = "# header\n\nHPSLcom/example/Main;->start(I)V\nPSLcom/example/Other;\n"
        assertEquals(expected, normalized1)
    }

    @Test
    fun `keeps header comments and merges flags`() {
        val profile =
            ProfileParser.parse(
                "# first\n# second\n" +
                    "HPLcom/example/List;\n" +
                    "SPLcom/example/List;\n",
            )
        val normalized = normalize(profile)
        assertEquals("# first\n# second\n\nHPSLcom/example/List;\n", normalized)
    }
}
