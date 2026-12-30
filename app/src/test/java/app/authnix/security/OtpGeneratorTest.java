package app.authnix.security;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import app.authnix.model.OtpAlgorithm;

import static org.junit.Assert.assertEquals;

/**
 * Official RFC 4226 (Appendix D) and RFC 6238 (Appendix B) test vectors.
 */
public class OtpGeneratorTest {
    private static final byte[] RFC4226_SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] RFC6238_SECRET_SHA256 = "12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] RFC6238_SECRET_SHA512 =
            "1234567890123456789012345678901234567890123456789012345678901234".getBytes(StandardCharsets.US_ASCII);

    @Test
    public void testRfc4226HotpVectors() {
        String[] expected = {
                "755224", "287082", "359152", "969429", "338314",
                "254676", "287922", "162583", "399871", "520489"
        };
        for (int counter = 0; counter < expected.length; counter++) {
            assertEquals(
                    "HOTP mismatch at counter " + counter,
                    expected[counter],
                    HotpGenerator.generateFromKey(RFC4226_SECRET, counter, 6, OtpAlgorithm.SHA1)
            );
        }
    }

    @Test
    public void testRfc6238TotpSha1Vectors() {
        assertEquals("94287082", TotpGenerator.generateFromKey(RFC4226_SECRET, 59L, 30, 8, OtpAlgorithm.SHA1));
        assertEquals("07081804", TotpGenerator.generateFromKey(RFC4226_SECRET, 1111111109L, 30, 8, OtpAlgorithm.SHA1));
        assertEquals("14050471", TotpGenerator.generateFromKey(RFC4226_SECRET, 1111111111L, 30, 8, OtpAlgorithm.SHA1));
        assertEquals("89005924", TotpGenerator.generateFromKey(RFC4226_SECRET, 1234567890L, 30, 8, OtpAlgorithm.SHA1));
        assertEquals("69279037", TotpGenerator.generateFromKey(RFC4226_SECRET, 2000000000L, 30, 8, OtpAlgorithm.SHA1));
        assertEquals("65353130", TotpGenerator.generateFromKey(RFC4226_SECRET, 20000000000L, 30, 8, OtpAlgorithm.SHA1));
    }

    @Test
    public void testRfc6238TotpSha256Vectors() {
        assertEquals("46119246", TotpGenerator.generateFromKey(RFC6238_SECRET_SHA256, 59L, 30, 8, OtpAlgorithm.SHA256));
        assertEquals("68084774", TotpGenerator.generateFromKey(RFC6238_SECRET_SHA256, 1111111109L, 30, 8, OtpAlgorithm.SHA256));
        assertEquals("91819424", TotpGenerator.generateFromKey(RFC6238_SECRET_SHA256, 1234567890L, 30, 8, OtpAlgorithm.SHA256));
    }

    @Test
    public void testRfc6238TotpSha512Vectors() {
        assertEquals("90693936", TotpGenerator.generateFromKey(RFC6238_SECRET_SHA512, 59L, 30, 8, OtpAlgorithm.SHA512));
        assertEquals("25091201", TotpGenerator.generateFromKey(RFC6238_SECRET_SHA512, 1111111109L, 30, 8, OtpAlgorithm.SHA512));
        assertEquals("93441116", TotpGenerator.generateFromKey(RFC6238_SECRET_SHA512, 1234567890L, 30, 8, OtpAlgorithm.SHA512));
    }

    @Test
    public void testRemainingSecondsAndFormatting() {
        assertEquals(30, TotpGenerator.getRemainingSeconds(0L, 30));
        assertEquals(1, TotpGenerator.getRemainingSeconds(29L, 30));
        assertEquals("123 456", TotpGenerator.formatCode("123456"));
        assertEquals("1234 5678", TotpGenerator.formatCode("12345678"));
    }
}
