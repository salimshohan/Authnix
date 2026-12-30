package app.authnix.security;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.model.OtpType;

/**
 * Pure Java Protobuf wire decoder for Google Authenticator migration URIs:
 * {@code otpauth-migration://offline?data=<base64>}.
 *
 * Schema:
 * message MigrationPayload {
 *   repeated OtpParameters otp_parameters = 1;
 *   int32 version = 2;
 *   int32 batch_size = 3;
 *   int32 batch_index = 4;
 *   int32 batch_id = 5;
 * }
 * message OtpParameters {
 *   bytes secret = 1;
 *   string name = 2;
 *   string issuer = 3;
 *   Algorithm algorithm = 4; // 1=SHA1, 2=SHA256, 3=SHA512
 *   DigitCount digits = 5;   // 1=SIX, 2=EIGHT
 *   OtpType type = 6;        // 1=HOTP, 2=TOTP
 *   int64 counter = 7;
 * }
 */
public final class GoogleMigrationParser {
    private GoogleMigrationParser() {
    }

    /**
     * Parses a full {@code otpauth-migration://offline?data=...} URI into a list of accounts.
     */
    public static List<OtpAccount> parseUri(String uri) {
        if (!OtpUriParser.isGoogleMigrationUri(uri)) {
            throw new IllegalArgumentException("URI must start with otpauth-migration://");
        }
        String data = OtpUriParser.extractQueryParam(uri, "data");
        if (data == null || data.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing migration data parameter");
        }
        // Standard Base64 may contain spaces where '+' was decoded by URLDecoder
        String normalizedBase64 = data.trim().replace(' ', '+');
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(normalizedBase64);
        } catch (IllegalArgumentException e) {
            payload = Base64.getUrlDecoder().decode(normalizedBase64);
        }
        return parsePayload(payload);
    }

    /**
     * Parses raw protobuf bytes of a {@code MigrationPayload}.
     */
    public static List<OtpAccount> parsePayload(byte[] payload) {
        if (payload == null || payload.length == 0) {
            throw new IllegalArgumentException("Migration payload is empty");
        }
        List<OtpAccount> accounts = new ArrayList<>();
        WireReader reader = new WireReader(payload, 0, payload.length);

        while (reader.hasRemaining()) {
            long tag = reader.readVarint();
            int fieldNumber = (int) (tag >>> 3);
            int wireType = (int) (tag & 0x07);

            if (fieldNumber == 1 && wireType == 2) {
                byte[] entryBytes = reader.readLengthDelimited();
                OtpAccount account = parseOtpParameters(entryBytes);
                if (account != null) {
                    accounts.add(account);
                }
            } else {
                reader.skipField(wireType);
            }
        }
        return accounts;
    }

    private static OtpAccount parseOtpParameters(byte[] data) {
        WireReader reader = new WireReader(data, 0, data.length);
        byte[] secretBytes = null;
        String name = "";
        String issuer = "";
        int algorithm = 1;
        int digitsEnum = 1;
        int typeEnum = 2;
        long counter = 0L;

        while (reader.hasRemaining()) {
            long tag = reader.readVarint();
            int fieldNumber = (int) (tag >>> 3);
            int wireType = (int) (tag & 0x07);

            switch (fieldNumber) {
                case 1:
                    if (wireType == 2) {
                        secretBytes = reader.readLengthDelimited();
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                case 2:
                    if (wireType == 2) {
                        name = new String(reader.readLengthDelimited(), StandardCharsets.UTF_8);
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                case 3:
                    if (wireType == 2) {
                        issuer = new String(reader.readLengthDelimited(), StandardCharsets.UTF_8);
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                case 4:
                    if (wireType == 0) {
                        algorithm = (int) reader.readVarint();
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                case 5:
                    if (wireType == 0) {
                        digitsEnum = (int) reader.readVarint();
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                case 6:
                    if (wireType == 0) {
                        typeEnum = (int) reader.readVarint();
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                case 7:
                    if (wireType == 0) {
                        counter = reader.readVarint();
                    } else {
                        reader.skipField(wireType);
                    }
                    break;
                default:
                    reader.skipField(wireType);
                    break;
            }
        }

        if (secretBytes == null || secretBytes.length == 0) {
            return null;
        }

        // Split "Issuer:account" if issuer field is empty
        String finalIssuer = issuer.trim();
        String finalName = name.trim();
        if (finalIssuer.isEmpty() && finalName.contains(":")) {
            int idx = finalName.indexOf(':');
            finalIssuer = finalName.substring(0, idx).trim();
            finalName = finalName.substring(idx + 1).trim();
        }

        OtpAccount account = new OtpAccount();
        account.setIssuer(finalIssuer);
        account.setAccountName(finalName);
        account.setSecretBase32(Base32Codec.encode(secretBytes, false));
        account.setAlgorithm(mapAlgorithm(algorithm));
        account.setDigits(mapDigits(digitsEnum));
        account.setType(typeEnum == 1 ? OtpType.HOTP : OtpType.TOTP);
        account.setPeriodSeconds(30);
        account.setCounter(counter);
        account.setIconKey(finalIssuer);
        return account;
    }

    private static OtpAlgorithm mapAlgorithm(int value) {
        switch (value) {
            case 2:
                return OtpAlgorithm.SHA256;
            case 3:
                return OtpAlgorithm.SHA512;
            default:
                return OtpAlgorithm.SHA1;
        }
    }

    private static int mapDigits(int value) {
        return value == 2 ? 8 : 6;
    }

    private static final class WireReader {
        private final byte[] buf;
        private int pos;
        private final int limit;

        WireReader(byte[] buf, int offset, int length) {
            this.buf = buf;
            this.pos = offset;
            this.limit = offset + length;
        }

        boolean hasRemaining() {
            return pos < limit;
        }

        long readVarint() {
            long result = 0L;
            int shift = 0;
            while (shift < 64) {
                if (pos >= limit) {
                    throw new IllegalArgumentException("Truncated protobuf varint");
                }
                int b = buf[pos++] & 0xFF;
                result |= (long) (b & 0x7F) << shift;
                if ((b & 0x80) == 0) {
                    return result;
                }
                shift += 7;
            }
            throw new IllegalArgumentException("Malformed protobuf varint");
        }

        byte[] readLengthDelimited() {
            int len = (int) readVarint();
            if (len < 0 || pos + len > limit) {
                throw new IllegalArgumentException("Invalid protobuf length-delimited field");
            }
            byte[] slice = new byte[len];
            System.arraycopy(buf, pos, slice, 0, len);
            pos += len;
            return slice;
        }

        void skipField(int wireType) {
            switch (wireType) {
                case 0:
                    readVarint();
                    break;
                case 1:
                    pos += 8;
                    if (pos > limit) throw new IllegalArgumentException("Truncated 64-bit field");
                    break;
                case 2:
                    int len = (int) readVarint();
                    if (len < 0 || pos + len > limit) throw new IllegalArgumentException("Truncated bytes field");
                    pos += len;
                    break;
                case 5:
                    pos += 4;
                    if (pos > limit) throw new IllegalArgumentException("Truncated 32-bit field");
                    break;
                default:
                    throw new IllegalArgumentException("Unsupported protobuf wire type: " + wireType);
            }
        }
    }
}
