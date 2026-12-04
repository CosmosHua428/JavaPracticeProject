package model;

/** 一条可追溯的操作记录。 */
public final class OperationLog {
    private final String time;
    private final String author;
    private final String action;
    private final String targetId;
    private final String detail;

    public OperationLog(String time, String author, String action, String targetId, String detail) {
        this.time = time;
        this.author = author;
        this.action = action;
        this.targetId = targetId;
        this.detail = detail;
    }

    public String getTime() {
        return time;
    }

    public String getAuthor() {
        return author;
    }

    public String getAction() {
        return action;
    }

    public String getTargetId() {
        return targetId;
    }

    public String getDetail() {
        return detail;
    }
}
