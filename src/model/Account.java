package model;

/** 账户资料。密码哈希和盐仅用于服务端。 */
public final class Account {
    private final String username;
    private final String role;
    private final String group;
    private final String status;
    private final String createdAt;
    private final String passwordHash;
    private final String salt;

    /** 创建供账户管理界面显示的摘要。 */
    public Account(String username, String role, String group, String status, String createdAt) {
        this(username, role, group, status, createdAt, null, null);
    }

    /** 创建服务端存储的账户。 */
    public Account(String username, String role, String group, String status, String createdAt,
                   String passwordHash, String salt) {
        this.username = username;
        this.role = role;
        this.group = group;
        this.status = status;
        this.createdAt = createdAt;
        this.passwordHash = passwordHash;
        this.salt = salt;
    }

    public String getUsername() {
        return username;
    }

    public String getRole() {
        return role;
    }

    public String getGroup() {
        return group;
    }

    public String getStatus() {
        return status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getSalt() {
        return salt;
    }
}
