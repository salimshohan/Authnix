package app.authnix.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Category / group used to organize OTP accounts.
 */
public class AccountGroup {
    private String id;
    private String name;
    private int sortOrder;

    public AccountGroup() {
        this.id = UUID.randomUUID().toString();
        this.name = "";
        this.sortOrder = 0;
    }

    public AccountGroup(String name, int sortOrder) {
        this.id = UUID.randomUUID().toString();
        this.name = name == null ? "" : name.trim();
        this.sortOrder = sortOrder;
    }

    public AccountGroup(String id, String name, int sortOrder) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
        this.name = name == null ? "" : name.trim();
        this.sortOrder = sortOrder;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name == null ? "" : name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name.trim();
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AccountGroup)) return false;
        AccountGroup that = (AccountGroup) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
