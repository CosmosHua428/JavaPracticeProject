package common;

/** 撤回已超时或消息不属于当前账户。 */
public class RecallDeniedException extends Exception {
    private static final long serialVersionUID = 1L;

    public RecallDeniedException() {
    }

    public RecallDeniedException(String message) {
        super(message);
    }
}
