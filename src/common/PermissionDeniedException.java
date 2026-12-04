package common;

/** 服务端拒绝当前角色执行该操作。 */
public class PermissionDeniedException extends Exception {
    private static final long serialVersionUID = 1L;

    public PermissionDeniedException() {
    }

    public PermissionDeniedException(String message) {
        super(message);
    }
}
