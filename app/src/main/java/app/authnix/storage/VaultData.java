package app.authnix.storage;

import java.util.ArrayList;
import java.util.List;

import app.authnix.model.AccountGroup;
import app.authnix.model.OtpAccount;

/**
 * In-memory container representing the decrypted Authnix vault contents.
 */
public class VaultData {
    private final List<OtpAccount> accounts;
    private final List<OtpAccount> recycleBin;
    private final List<AccountGroup> groups;

    public VaultData() {
        this.accounts = new ArrayList<>();
        this.recycleBin = new ArrayList<>();
        this.groups = new ArrayList<>();
    }

    public List<OtpAccount> getAccounts() {
        return accounts;
    }

    public List<OtpAccount> getRecycleBin() {
        return recycleBin;
    }

    public List<AccountGroup> getGroups() {
        return groups;
    }
}
