package net;

import model.ChatMessage;
import model.Comment;

/**
 * 客户端事件回调在后台线程触发。
 * Swing 组件应通过 SwingUtilities.invokeLater 在事件派发线程更新。
 */
public interface ClientListener {
    void onChat(ChatMessage msg);

    void onChatRecalled(long msgId, String byUsername);

    void onChatRemoved(long msgId, String byAdmin);

    /** pendingCount 用于显示尚未拉取的变动数。 */
    void onDataChanged(String byUsername, String summary, int pendingCount);

    void onComment(Comment c);

    void onPresence(String username, String group, boolean online);

    /** 通知账户已变更，客户端据此处理权限失效或下线。 */
    void onAccountChanged(String username);

    void onDisconnected(String reason);
}
