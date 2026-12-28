package app.papertrail.reader.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceGeneratorTest {

  @Test
  fun challenge_matchesRfc7636AppendixBTestVector() {
    // RFC 7636, Appendix B.
    val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
    assertEquals(
      "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
      PkceGenerator.generateChallenge(verifier),
    )
  }

  @Test
  fun verifier_isWithinRfc7636LengthBounds() {
    assertTrue(PkceGenerator.generateVerifier().length in 43..128)
  }

  @Test
  fun verifiersAreUnique() {
    assertNotEquals(PkceGenerator.generateVerifier(), PkceGenerator.generateVerifier())
  }

  @Test
  fun statesAreUnique() {
    assertNotEquals(PkceGenerator.generateState(), PkceGenerator.generateState())
  }
}
