package model;

/** 聊天消息及其撤回、管理员移除状态。 */
public final class ChatMessage {
    private final long msgId;
    private final String author;
    private final String group;
    private final String time;
    private final String text;
    private final boolean recalled;
    private final boolean removed;

    public ChatMessage(long msgId, String author, String group, String time, String text, boolean recalled, boolean removed) {
        this.msgId = msgId;
        this.author = author;
        this.group = group;
        this.time = time;
        this.text = text;
        this.recalled = recalled;
        this.removed = removed;
    }

    public long getMsgId() {
        return msgId;
    }

    public String getAuthor() {
        return author;
    }

    public String getGroup() {
        return group;
    }

    public String getTime() {
        return time;
    }

    public String getText() {
        return text;
    }

    public boolean isRecalled() {
        return recalled;
    }

    public boolean isRemoved() {
        return removed;
    }
}
