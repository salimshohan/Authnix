package app.authnix.security;

import org.junit.Test;

import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.model.OtpType;

import static org.junit.Assert.assertEquals;

public class OtpUriParserTest {

    @Test
    public void testParseAndBuildTotpUri() {
        String uri = "otpauth://totp/Example:alice@example.com?secret=JBSWY3DPEHPK3PXP&issuer=Example&algorithm=SHA256&digits=8&period=60";
        OtpAccount a = OtpUriParser.parse(uri);

        assertEquals(OtpType.TOTP, a.getType());
        assertEquals("Example", a.getIssuer());
        assertEquals("alice@example.com", a.getAccountName());
        assertEquals("JBSWY3DPEHPK3PXP", a.getSecretBase32());
        assertEquals(OtpAlgorithm.SHA256, a.getAlgorithm());
        assertEquals(8, a.getDigits());
        assertEquals(60, a.getPeriodSeconds());

        String rebuilt = OtpUriParser.build(a);
        OtpAccount reparsed = OtpUriParser.parse(rebuilt);
        assertEquals(a.getIssuer(), reparsed.getIssuer());
        assertEquals(a.getAccountName(), reparsed.getAccountName());
        assertEquals(a.getSecretBase32(), reparsed.getSecretBase32());
        assertEquals(a.getAlgorithm(), reparsed.getAlgorithm());
        assertEquals(a.getDigits(), reparsed.getDigits());
        assertEquals(a.getPeriodSeconds(), reparsed.getPeriodSeconds());
    }

    @Test
    public void testParseHotpUri() {
        String uri = "otpauth://hotp/TestIssuer:user1?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&counter=7&digits=6";
        OtpAccount a = OtpUriParser.parse(uri);

        assertEquals(OtpType.HOTP, a.getType());
        assertEquals("TestIssuer", a.getIssuer());
        assertEquals("user1", a.getAccountName());
        assertEquals(7L, a.getCounter());
        assertEquals(6, a.getDigits());
    }
}
