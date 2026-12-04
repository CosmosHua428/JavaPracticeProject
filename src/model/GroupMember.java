package model;

/** 分组成员及其在线状态。 */
public final class GroupMember {
    private final String username;
    private final String group;
    private final String role;
    private final boolean online;

    public GroupMember(String username, String group, String role, boolean online) {
        this.username = username;
        this.group = group;
        this.role = role;
        this.online = online;
    }

    public String getUsername() {
        return username;
    }

    public String getGroup() {
        return group;
    }

    public String getRole() {
        return role;
    }

    public boolean isOnline() {
        return online;
    }
}
