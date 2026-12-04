package model;

/** 按鱼类编号关联的批注。 */
public final class Comment {
    private final String fishId;
    private final String author;
    private final String time;
    private final String content;

    public Comment(String fishId, String author, String time, String content) {
        this.fishId = fishId;
        this.author = author;
        this.time = time;
        this.content = content;
    }

    public String getFishId() {
        return fishId;
    }

    public String getAuthor() {
        return author;
    }

    public String getTime() {
        return time;
    }

    public String getContent() {
        return content;
    }
}
