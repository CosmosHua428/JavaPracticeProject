package net;

import java.util.Objects;

/** 登录成功后返回的会话信息。 */
public final class Session {
    private final String token;
    private final String username;
    private final Role role;
    private final String group;

    public Session(String token, String username, Role role, String group) {
        this.token = token;
        this.username = username;
        this.role = Objects.requireNonNull(role, "role");
        this.group = group;
    }

    public String getToken() {
        return token;
    }

    public String getUsername() {
        return username;
    }

    public Role getRole() {
        return role;
    }

    public String getGroup() {
        return group;
    }

    /** 判断角色权限。会话有效性、消息归属及撤回时限由服务端另行校验。 */
    public boolean can(Op op) {
        return switch (op) {
            case VIEW_RECORD, EXPORT, SEND_CHAT, ADD_COMMENT, RECALL_OWN -> true;
            case EDIT_RECORD, SAVE_FILE -> role == Role.ADMIN || role == Role.EDITOR;
            case REMOVE_ANY_CHAT, MANAGE_ACCOUNT, MANAGE_GROUP, VIEW_ALL_LOGS -> isAdmin();
        };
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }
}
