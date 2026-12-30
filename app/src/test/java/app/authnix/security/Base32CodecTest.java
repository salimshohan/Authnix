package app.authnix.security;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class Base32CodecTest {

    @Test
    public void testRfc4648Vectors() {
        assertEquals("", Base32Codec.encode("".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MY", Base32Codec.encode("f".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MZXQ", Base32Codec.encode("fo".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MZXW6", Base32Codec.encode("foo".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MZXW6YQ", Base32Codec.encode("foob".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MZXW6YTB", Base32Codec.encode("fooba".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MZXW6YTBOI", Base32Codec.encode("foobar".getBytes(StandardCharsets.US_ASCII)));
        assertEquals("MZXW6YTBOI======", Base32Codec.encode("foobar".getBytes(StandardCharsets.US_ASCII), true));
    }

    @Test
    public void testDecodeWhitespaceAndCaseTolerance() {
        byte[] decoded = Base32Codec.decode("mzxw 6ytb-oi==");
        assertArrayEquals("foobar".getBytes(StandardCharsets.US_ASCII), decoded);
    }

    @Test
    public void testValidation() {
        assertTrue(Base32Codec.isValid("JBSWY3DPEHPK3PXP"));
        assertTrue(Base32Codec.isValid("jbsw y3dp ehpk 3pxp"));
        assertFalse(Base32Codec.isValid(""));
        assertFalse(Base32Codec.isValid("NOT-VALID-0189"));
    }
}
