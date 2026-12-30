package app.authnix.storage;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

import app.authnix.model.AccountGroup;
import app.authnix.model.OtpAccount;
import app.authnix.security.BackupManager;
import app.authnix.security.KeystoreCrypto;

/**
 * Atomic, AndroidKeyStore AES-256-GCM encrypted repository stored inside internal {@code filesDir}.
 * Includes 30-day automatic purge for Recycle Bin entries.
 */
public final class AccountRepository {
    private static final String VAULT_FILE = "authnix_vault.enc";
    private static final String VAULT_TMP_FILE = "authnix_vault.enc.tmp";
    public static final long RECYCLE_BIN_RETENTION_MS = 30L * 24L * 60L * 60L * 1000L;

    private static AccountRepository instance;
    private final Context appContext;
    private final SettingsStore settingsStore;
    private VaultData cache;

    private AccountRepository(Context context) {
        this.appContext = context.getApplicationContext();
        this.settingsStore = SettingsStore.getInstance(this.appContext);
    }

    public static synchronized AccountRepository getInstance(Context context) {
        if (instance == null) {
            instance = new AccountRepository(context);
        }
        return instance;
    }

    public synchronized VaultData loadVault() {
        if (cache != null) {
            purgeExpiredRecycleBinInternal(false);
            return cache;
        }
        File file = new File(appContext.getFilesDir(), VAULT_FILE);
        if (!file.exists()) {
            cache = new VaultData();
            seedDefaultGroupsIfEmpty(cache);
            return cache;
        }

        try {
            byte[] encrypted = readAllBytes(file);
            byte[] plainBytes = KeystoreCrypto.decrypt(encrypted);
            String json = new String(plainBytes, StandardCharsets.UTF_8);
            cache = BackupManager.deserializeVault(new JSONObject(json));
            seedDefaultGroupsIfEmpty(cache);
            purgeExpiredRecycleBinInternal(true);
            return cache;
        } catch (Exception e) {
            cache = new VaultData();
            seedDefaultGroupsIfEmpty(cache);
            return cache;
        }
    }

    private void seedDefaultGroupsIfEmpty(VaultData data) {
        if (data.getGroups().isEmpty()) {
            data.getGroups().add(new AccountGroup("Personal", 0));
            data.getGroups().add(new AccountGroup("Work", 1));
            data.getGroups().add(new AccountGroup("Finance", 2));
            data.getGroups().add(new AccountGroup("Social", 3));
        }
    }

    public synchronized void saveVault(boolean markModifiedSinceBackup) {
        if (cache == null) {
            cache = new VaultData();
        }
        File tmpFile = new File(appContext.getFilesDir(), VAULT_TMP_FILE);
        File targetFile = new File(appContext.getFilesDir(), VAULT_FILE);
        try {
            String json = BackupManager.serializeVault(cache).toString();
            byte[] encrypted = KeystoreCrypto.encrypt(json.getBytes(StandardCharsets.UTF_8));
            try (FileOutputStream fos = new FileOutputStream(tmpFile, false)) {
                fos.write(encrypted);
                fos.flush();
                fos.getFD().sync();
            }
            if (targetFile.exists() && !targetFile.delete()) {
                // Continue with rename attempt on platforms supporting atomic overwrite
            }
            if (!tmpFile.renameTo(targetFile)) {
                try (FileOutputStream fos = new FileOutputStream(targetFile, false)) {
                    fos.write(encrypted);
                    fos.flush();
                    fos.getFD().sync();
                }
                //noinspection ResultOfMethodCallIgnored
                tmpFile.delete();
            }
            if (markModifiedSinceBackup) {
                settingsStore.setModifiedSinceBackup(true);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to save encrypted vault", e);
        }
    }

    public synchronized List<OtpAccount> getActiveAccounts() {
        VaultData data = loadVault();
        List<OtpAccount> list = new ArrayList<>(data.getAccounts());
        list.sort(Comparator.comparing((OtpAccount a) -> !a.isPinned())
                .thenComparingInt(OtpAccount::getSortOrder)
                .thenComparing(a -> a.getDisplayIssuer().toLowerCase(Locale.ROOT)));
        return list;
    }

    public synchronized OtpAccount findById(String id) {
        if (id == null) return null;
        for (OtpAccount a : loadVault().getAccounts()) {
            if (id.equals(a.getId())) return a;
        }
        return null;
    }

    public synchronized void upsertAccount(OtpAccount account) {
        VaultData data = loadVault();
        long now = System.currentTimeMillis();
        account.setUpdatedAt(now);
        boolean found = false;
        for (int i = 0; i < data.getAccounts().size(); i++) {
            if (data.getAccounts().get(i).getId().equals(account.getId())) {
                data.getAccounts().set(i, account);
                found = true;
                break;
            }
        }
        if (!found) {
            account.setCreatedAt(now);
            account.setSortOrder(data.getAccounts().size());
            data.getAccounts().add(account);
        }
        ensureGroupExists(data, account.getGroup());
        saveVault(true);
    }

    public synchronized void addImportedAccounts(List<OtpAccount> accounts, boolean skipDuplicates) {
        VaultData data = loadVault();
        long now = System.currentTimeMillis();
        for (OtpAccount incoming : accounts) {
            if (skipDuplicates && hasDuplicate(data.getAccounts(), incoming)) {
                continue;
            }
            OtpAccount copy = incoming.copy();
            copy.setCreatedAt(now);
            copy.setUpdatedAt(now);
            copy.setDeletedAt(null);
            copy.setSortOrder(data.getAccounts().size());
            data.getAccounts().add(copy);
            ensureGroupExists(data, copy.getGroup());
        }
        saveVault(true);
    }

    public synchronized boolean hasDuplicate(OtpAccount candidate) {
        return hasDuplicate(loadVault().getAccounts(), candidate);
    }

    private boolean hasDuplicate(List<OtpAccount> existing, OtpAccount candidate) {
        String key = candidate.getDuplicateKey();
        for (OtpAccount a : existing) {
            if (a.getDuplicateKey().equals(key)) {
                return true;
            }
        }
        return false;
    }

    public synchronized void saveOrder(List<OtpAccount> ordered) {
        VaultData data = loadVault();
        for (int i = 0; i < ordered.size(); i++) {
            OtpAccount item = ordered.get(i);
            for (OtpAccount target : data.getAccounts()) {
                if (target.getId().equals(item.getId())) {
                    target.setSortOrder(i);
                    break;
                }
            }
        }
        saveVault(false);
    }

    public synchronized void togglePin(String id) {
        OtpAccount a = findById(id);
        if (a != null) {
            a.setPinned(!a.isPinned());
            a.setUpdatedAt(System.currentTimeMillis());
            saveVault(false);
        }
    }

    public synchronized void incrementHotpCounter(String id) {
        OtpAccount a = findById(id);
        if (a != null) {
            a.setCounter(a.getCounter() + 1L);
            a.setUpdatedAt(System.currentTimeMillis());
            saveVault(true);
        }
    }

    /**
     * Soft-deletes an account into the 30-day Recycle Bin.
     */
    public synchronized void moveToRecycleBin(String id) {
        VaultData data = loadVault();
        Iterator<OtpAccount> it = data.getAccounts().iterator();
        while (it.hasNext()) {
            OtpAccount a = it.next();
            if (a.getId().equals(id)) {
                it.remove();
                a.setDeletedAt(System.currentTimeMillis());
                a.setPinned(false);
                data.getRecycleBin().add(0, a);
                saveVault(true);
                return;
            }
        }
    }

    public synchronized List<OtpAccount> getRecycleBinAccounts() {
        purgeExpiredRecycleBinInternal(true);
        return new ArrayList<>(loadVault().getRecycleBin());
    }

    public synchronized void restoreFromRecycleBin(String id) {
        VaultData data = loadVault();
        Iterator<OtpAccount> it = data.getRecycleBin().iterator();
        while (it.hasNext()) {
            OtpAccount a = it.next();
            if (a.getId().equals(id)) {
                it.remove();
                a.setDeletedAt(null);
                a.setUpdatedAt(System.currentTimeMillis());
                a.setSortOrder(data.getAccounts().size());
                data.getAccounts().add(a);
                saveVault(true);
                return;
            }
        }
    }

    public synchronized void deletePermanently(String id) {
        VaultData data = loadVault();
        boolean removed = data.getRecycleBin().removeIf(a -> a.getId().equals(id));
        if (removed) {
            saveVault(true);
        }
    }

    public synchronized void emptyRecycleBin() {
        VaultData data = loadVault();
        if (!data.getRecycleBin().isEmpty()) {
            data.getRecycleBin().clear();
            saveVault(true);
        }
    }

    private void purgeExpiredRecycleBinInternal(boolean persist) {
        if (cache == null) return;
        long cutoff = System.currentTimeMillis() - RECYCLE_BIN_RETENTION_MS;
        boolean changed = cache.getRecycleBin().removeIf(a -> a.getDeletedAt() != null && a.getDeletedAt() < cutoff);
        if (changed && persist) {
            saveVault(false);
        }
    }

    public synchronized List<AccountGroup> getGroups() {
        List<AccountGroup> list = new ArrayList<>(loadVault().getGroups());
        list.sort(Comparator.comparingInt(AccountGroup::getSortOrder)
                .thenComparing(g -> g.getName().toLowerCase(Locale.ROOT)));
        return list;
    }

    public synchronized void addGroup(String name) {
        if (name == null || name.trim().isEmpty()) return;
        VaultData data = loadVault();
        ensureGroupExists(data, name.trim());
        saveVault(true);
    }

    public synchronized void renameGroup(String groupId, String newName) {
        if (newName == null || newName.trim().isEmpty()) return;
        VaultData data = loadVault();
        String trimmed = newName.trim();
        String oldName = null;
        for (AccountGroup g : data.getGroups()) {
            if (g.getId().equals(groupId)) {
                oldName = g.getName();
                g.setName(trimmed);
                break;
            }
        }
        if (oldName != null) {
            for (OtpAccount a : data.getAccounts()) {
                if (oldName.equalsIgnoreCase(a.getGroup())) {
                    a.setGroup(trimmed);
                }
            }
            saveVault(true);
        }
    }

    public synchronized void deleteGroup(String groupId) {
        VaultData data = loadVault();
        String removedName = null;
        Iterator<AccountGroup> it = data.getGroups().iterator();
        while (it.hasNext()) {
            AccountGroup g = it.next();
            if (g.getId().equals(groupId)) {
                removedName = g.getName();
                it.remove();
                break;
            }
        }
        if (removedName != null) {
            for (OtpAccount a : data.getAccounts()) {
                if (removedName.equalsIgnoreCase(a.getGroup())) {
                    a.setGroup("");
                }
            }
            saveVault(true);
        }
    }

    private void ensureGroupExists(VaultData data, String groupName) {
        if (groupName == null || groupName.trim().isEmpty()) return;
        String trimmed = groupName.trim();
        for (AccountGroup g : data.getGroups()) {
            if (g.getName().equalsIgnoreCase(trimmed)) {
                return;
            }
        }
        data.getGroups().add(new AccountGroup(trimmed, data.getGroups().size()));
    }

    public synchronized VaultData createBackupSnapshot() {
        VaultData source = loadVault();
        VaultData snap = new VaultData();
        for (OtpAccount a : source.getAccounts()) {
            snap.getAccounts().add(a.copy());
        }
        for (OtpAccount a : source.getRecycleBin()) {
            snap.getRecycleBin().add(a.copy());
        }
        for (AccountGroup g : source.getGroups()) {
            snap.getGroups().add(new AccountGroup(g.getId(), g.getName(), g.getSortOrder()));
        }
        return snap;
    }

    private static byte[] readAllBytes(File file) throws IOException {
        byte[] data = new byte[(int) file.length()];
        try (FileInputStream fis = new FileInputStream(file)) {
            int offset = 0;
            while (offset < data.length) {
                int read = fis.read(data, offset, data.length - offset);
                if (read < 0) break;
                offset += read;
            }
        }
        return data;
    }
}
