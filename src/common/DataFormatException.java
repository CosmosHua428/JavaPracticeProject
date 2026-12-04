package common;

/** 数据文件中某一行的指定列无法解析。 */
public class DataFormatException extends Exception {
    private static final long serialVersionUID = 1L;

    private final int lineNo;
    private final String column;

    public DataFormatException(int lineNo, String column, String message) {
        super("第 " + lineNo + " 行，" + column + " 列：" + message);
        this.lineNo = lineNo;
        this.column = column;
    }

    public int getLineNo() {
        return lineNo;
    }

    public String getColumn() {
        return column;
    }
}
