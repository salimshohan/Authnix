package app.authnix.security;

import org.junit.Test;

import java.security.GeneralSecurityException;
import java.util.List;

import app.authnix.model.AccountGroup;
import app.authnix.model.OtpAccount;
import app.authnix.model.OtpAlgorithm;
import app.authnix.storage.VaultData;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class BackupManagerTest {

    @Test
    public void testEncryptedBackupRoundTrip() throws Exception {
        VaultData vault = new VaultData();
        OtpAccount a = new OtpAccount();
        a.setIssuer("Example");
        a.setAccountName("bob@example.com");
        a.setSecretBase32("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        a.setAlgorithm(OtpAlgorithm.SHA256);
        a.setDigits(6);
        a.setGroup("Work");
        vault.getAccounts().add(a);
        vault.getGroups().add(new AccountGroup("Work", 0));

        // Use smaller iteration count in unit test for speed while testing exact crypto path
        String exported = BackupManager.exportEncrypted(vault, "test-pass-123".toCharArray(), 10_000);
        assertTrue(BackupManager.isAuthnixEncryptedBackup(exported));

        VaultData restored = BackupManager.importEncrypted(exported, "test-pass-123".toCharArray());
        assertEquals(1, restored.getAccounts().size());
        assertEquals("Example", restored.getAccounts().get(0).getIssuer());
        assertEquals("bob@example.com", restored.getAccounts().get(0).getAccountName());
        assertEquals(OtpAlgorithm.SHA256, restored.getAccounts().get(0).getAlgorithm());
        assertEquals(1, restored.getGroups().size());

        try {
            BackupManager.importEncrypted(exported, "wrong-password".toCharArray());
            fail("Expected decryption failure for wrong password");
        } catch (GeneralSecurityException expected) {
            // Expected GCM auth tag failure
        }
    }

    @Test
    public void testImportAegisJson() throws Exception {
        String aegisJson = "{\n"
                + "  \"db\": {\n"
                + "    \"entries\": [\n"
                + "      {\n"
                + "        \"type\": \"totp\",\n"
                + "        \"name\": \"alice@example.com\",\n"
                + "        \"issuer\": \"AegisDemo\",\n"
                + "        \"groups\": [\"Personal\"],\n"
                + "        \"info\": {\n"
                + "          \"secret\": \"JBSWY3DPEHPK3PXP\",\n"
                + "          \"algo\": \"SHA1\",\n"
                + "          \"digits\": 6,\n"
                + "          \"period\": 30\n"
                + "        }\n"
                + "      }\n"
                + "    ]\n"
                + "  }\n"
                + "}";

        List<OtpAccount> list = BackupManager.importAegisJson(aegisJson);
        assertEquals(1, list.size());
        assertEquals("AegisDemo", list.get(0).getIssuer());
        assertEquals("Personal", list.get(0).getGroup());
    }
}
