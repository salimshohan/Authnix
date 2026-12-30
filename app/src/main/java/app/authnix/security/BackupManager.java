package app.authnix.security;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

import app.authnix.model.AccountGroup;
import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.model.OtpType;
import app.authnix.storage.VaultData;

/**
 * Pure Java password-encrypted JSON backup/restore (PBKDF2WithHmacSHA256 + AES-256-GCM)
 * and unencrypted Aegis JSON importer.
 */
public final class BackupManager {
    private static final String FORMAT_ID = "authnix-backup-v1";
    private static final String KDF_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String CIPHER_ALGORITHM = "AES/GCM/NoPadding";
    private static final int DEFAULT_ITERATIONS = 210_000;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int KEY_BITS = 256;
    private static final int TAG_BITS = 128;

    private BackupManager() {
    }

    /**
     * Encrypts a {@link VaultData} snapshot into a password-protected JSON backup string.
     */
    public static String exportEncrypted(VaultData vault, char[] password) throws GeneralSecurityException, JSONException {
        return exportEncrypted(vault, password, DEFAULT_ITERATIONS);
    }

    /**
     * Encrypts a {@link VaultData} snapshot with a configurable PBKDF2 iteration count.
     */
    public static String exportEncrypted(VaultData vault, char[] password, int iterations) throws GeneralSecurityException, JSONException {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Backup password must not be empty");
        }
        String plainJson = serializeVault(vault).toString();
        byte[] plainBytes = plainJson.getBytes(StandardCharsets.UTF_8);

        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(salt);
        random.nextBytes(iv);

        byte[] keyBytes = deriveKey(password, salt, iterations);
        Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        byte[] ciphertext = cipher.doFinal(plainBytes);

        JSONObject envelope = new JSONObject();
        envelope.put("format", FORMAT_ID);
        envelope.put("kdf", KDF_ALGORITHM);
        envelope.put("iterations", iterations);
        envelope.put("salt", Base64.getEncoder().encodeToString(salt));
        envelope.put("iv", Base64.getEncoder().encodeToString(iv));
        envelope.put("ciphertext", Base64.getEncoder().encodeToString(ciphertext));
        envelope.put("createdAt", System.currentTimeMillis());
        return envelope.toString(2);
    }

    /**
     * Decrypts an Authnix encrypted JSON backup created by {@link #exportEncrypted(VaultData, char[])}.
     */
    public static VaultData importEncrypted(String backupJson, char[] password) throws GeneralSecurityException, JSONException {
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Backup password must not be empty");
        }
        JSONObject envelope = new JSONObject(backupJson);
        String format = envelope.optString("format", "");
        if (!FORMAT_ID.equals(format)) {
            throw new IllegalArgumentException("Unsupported backup format: " + format);
        }
        int iterations = envelope.getInt("iterations");
        if (iterations < 10_000 || iterations > 2_000_000) {
            throw new IllegalArgumentException("Invalid PBKDF2 iteration count");
        }
        byte[] salt = Base64.getDecoder().decode(envelope.getString("salt"));
        byte[] iv = Base64.getDecoder().decode(envelope.getString("iv"));
        byte[] ciphertext = Base64.getDecoder().decode(envelope.getString("ciphertext"));

        byte[] keyBytes = deriveKey(password, salt, iterations);
        Cipher cipher = Cipher.getInstance(CIPHER_ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyBytes, "AES"), new GCMParameterSpec(TAG_BITS, iv));
        byte[] plainBytes = cipher.doFinal(ciphertext);

        String plainJson = new String(plainBytes, StandardCharsets.UTF_8);
        return deserializeVault(new JSONObject(plainJson));
    }

    /**
     * Checks whether a JSON string looks like an encrypted Authnix backup.
     */
    public static boolean isAuthnixEncryptedBackup(String json) {
        try {
            JSONObject obj = new JSONObject(json);
            return FORMAT_ID.equals(obj.optString("format", ""));
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Imports accounts from an unencrypted Aegis JSON export ({@code db.entries}).
     */
    public static List<OtpAccount> importAegisJson(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONObject db = root.optJSONObject("db");
        if (db == null) {
            throw new IllegalArgumentException("Not a valid unencrypted Aegis JSON export");
        }
        JSONArray entries = db.optJSONArray("entries");
        if (entries == null) {
            throw new IllegalArgumentException("Aegis export contains no entries array");
        }

        List<OtpAccount> result = new ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) continue;
            String type = entry.optString("type", "").toLowerCase(java.util.Locale.ROOT);
            if (!"totp".equals(type) && !"hotp".equals(type)) {
                continue;
            }
            JSONObject info = entry.optJSONObject("info");
            if (info == null) continue;
            String secret = info.optString("secret", "");
            if (!Base32Codec.isValid(secret)) {
                continue;
            }

            OtpAccount account = new OtpAccount();
            account.setType("hotp".equals(type) ? OtpType.HOTP : OtpType.TOTP);
            account.setIssuer(entry.optString("issuer", ""));
            account.setAccountName(entry.optString("name", ""));
            account.setSecretBase32(Base32Codec.normalize(secret));
            account.setAlgorithm(OtpAlgorithm.fromString(info.optString("algo", "SHA1")));
            account.setDigits(info.optInt("digits", 6));
            account.setPeriodSeconds(info.optInt("period", 30));
            account.setCounter(info.optLong("counter", 0L));
            account.setIconKey(account.getIssuer());

            JSONArray groups = entry.optJSONArray("groups");
            if (groups != null && groups.length() > 0) {
                account.setGroup(groups.optString(0, ""));
            }
            result.add(account);
        }
        return result;
    }

    public static JSONObject serializeVault(VaultData vault) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", 1);

        JSONArray accountsArr = new JSONArray();
        for (OtpAccount a : vault.getAccounts()) {
            accountsArr.put(accountToJson(a));
        }
        root.put("accounts", accountsArr);

        JSONArray binArr = new JSONArray();
        for (OtpAccount a : vault.getRecycleBin()) {
            binArr.put(accountToJson(a));
        }
        root.put("recycleBin", binArr);

        JSONArray groupsArr = new JSONArray();
        for (AccountGroup g : vault.getGroups()) {
            JSONObject go = new JSONObject();
            go.put("id", g.getId());
            go.put("name", g.getName());
            go.put("sortOrder", g.getSortOrder());
            groupsArr.put(go);
        }
        root.put("groups", groupsArr);
        root.put("exportedAt", System.currentTimeMillis());
        return root;
    }

    public static VaultData deserializeVault(JSONObject root) throws JSONException {
        VaultData vault = new VaultData();

        JSONArray accountsArr = root.optJSONArray("accounts");
        if (accountsArr != null) {
            for (int i = 0; i < accountsArr.length(); i++) {
                JSONObject ao = accountsArr.optJSONObject(i);
                if (ao != null) {
                    vault.getAccounts().add(accountFromJson(ao));
                }
            }
        }

        JSONArray binArr = root.optJSONArray("recycleBin");
        if (binArr != null) {
            for (int i = 0; i < binArr.length(); i++) {
                JSONObject ao = binArr.optJSONObject(i);
                if (ao != null) {
                    vault.getRecycleBin().add(accountFromJson(ao));
                }
            }
        }

        JSONArray groupsArr = root.optJSONArray("groups");
        if (groupsArr != null) {
            for (int i = 0; i < groupsArr.length(); i++) {
                JSONObject go = groupsArr.optJSONObject(i);
                if (go != null) {
                    vault.getGroups().add(new AccountGroup(
                            go.optString("id", ""),
                            go.optString("name", ""),
                            go.optInt("sortOrder", i)
                    ));
                }
            }
        }
        return vault;
    }

    private static JSONObject accountToJson(OtpAccount a) throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", a.getId());
        o.put("issuer", a.getIssuer());
        o.put("accountName", a.getAccountName());
        o.put("secretBase32", a.getSecretBase32());
        o.put("type", a.getType().name());
        o.put("algorithm", a.getAlgorithm().name());
        o.put("digits", a.getDigits());
        o.put("periodSeconds", a.getPeriodSeconds());
        o.put("counter", a.getCounter());
        o.put("group", a.getGroup());
        o.put("iconKey", a.getIconKey());
        o.put("pinned", a.isPinned());
        o.put("sortOrder", a.getSortOrder());
        o.put("createdAt", a.getCreatedAt());
        o.put("updatedAt", a.getUpdatedAt());
        if (a.getDeletedAt() != null) {
            o.put("deletedAt", a.getDeletedAt());
        } else {
            o.put("deletedAt", JSONObject.NULL);
        }
        return o;
    }

    private static OtpAccount accountFromJson(JSONObject o) {
        OtpAccount a = new OtpAccount();
        a.setId(o.optString("id", ""));
        a.setIssuer(o.optString("issuer", ""));
        a.setAccountName(o.optString("accountName", ""));
        a.setSecretBase32(o.optString("secretBase32", ""));
        a.setType(OtpType.fromString(o.optString("type", "TOTP")));
        a.setAlgorithm(OtpAlgorithm.fromString(o.optString("algorithm", "SHA1")));
        a.setDigits(o.optInt("digits", 6));
        a.setPeriodSeconds(o.optInt("periodSeconds", 30));
        a.setCounter(o.optLong("counter", 0L));
        a.setGroup(o.optString("group", ""));
        a.setIconKey(o.optString("iconKey", ""));
        a.setPinned(o.optBoolean("pinned", false));
        a.setSortOrder(o.optInt("sortOrder", 0));
        a.setCreatedAt(o.optLong("createdAt", System.currentTimeMillis()));
        a.setUpdatedAt(o.optLong("updatedAt", System.currentTimeMillis()));
        if (!o.isNull("deletedAt")) {
            a.setDeletedAt(o.optLong("deletedAt", 0L));
        } else {
            a.setDeletedAt(null);
        }
        return a;
    }

    private static byte[] deriveKey(char[] password, byte[] salt, int iterations) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(KDF_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
