package app.authnix.security;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.model.OtpType;

import static org.junit.Assert.assertEquals;

public class GoogleMigrationParserTest {

    @Test
    public void testDecodeSyntheticMigrationPayload() {
        // Build a synthetic protobuf payload matching Google Authenticator's schema
        byte[] secret = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
        byte[] name = "alice@example.com".getBytes(StandardCharsets.UTF_8);
        byte[] issuer = "DemoService".getBytes(StandardCharsets.UTF_8);

        ByteArrayOutputStream entry = new ByteArrayOutputStream();
        writeBytesField(entry, 1, secret);
        writeBytesField(entry, 2, name);
        writeBytesField(entry, 3, issuer);
        writeVarintField(entry, 4, 2); // SHA256
        writeVarintField(entry, 5, 2); // 8 digits
        writeVarintField(entry, 6, 2); // TOTP

        ByteArrayOutputStream payload = new ByteArrayOutputStream();
        writeBytesField(payload, 1, entry.toByteArray());
        writeVarintField(payload, 2, 1); // version

        String b64 = Base64.getEncoder().encodeToString(payload.toByteArray());
        String uri = "otpauth-migration://offline?data=" + b64;

        List<OtpAccount> accounts = GoogleMigrationParser.parseUri(uri);
        assertEquals(1, accounts.size());
        OtpAccount a = accounts.get(0);
        assertEquals("DemoService", a.getIssuer());
        assertEquals("alice@example.com", a.getAccountName());
        assertEquals(Base32Codec.encode(secret), a.getSecretBase32());
        assertEquals(OtpAlgorithm.SHA256, a.getAlgorithm());
        assertEquals(8, a.getDigits());
        assertEquals(OtpType.TOTP, a.getType());
    }

    private static void writeVarint(ByteArrayOutputStream out, long value) {
        while ((value & ~0x7FL) != 0) {
            out.write((int) ((value & 0x7F) | 0x80));
            value >>>= 7;
        }
        out.write((int) value);
    }

    private static void writeVarintField(ByteArrayOutputStream out, int fieldNum, long value) {
        writeVarint(out, ((long) fieldNum << 3));
        writeVarint(out, value);
    }

    private static void writeBytesField(ByteArrayOutputStream out, int fieldNum, byte[] bytes) {
        writeVarint(out, ((long) fieldNum << 3) | 2);
        writeVarint(out, bytes.length);
        out.write(bytes, 0, bytes.length);
    }
}
