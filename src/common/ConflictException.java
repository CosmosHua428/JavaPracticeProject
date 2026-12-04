package common;

import model.FishRecord;

/** 共享资料提交与服务端当前状态存在冲突。 */
public class ConflictException extends Exception {
    private static final long serialVersionUID = 1L;

    private final transient FishRecord serverVersion;

    /** 记录已删除、服务端没有可供对照的活动记录时，传入 null。 */
    public ConflictException(FishRecord serverVersion) {
        super(serverVersion == null ? "服务器上的记录已删除" : "记录与服务器当前版本冲突");
        this.serverVersion = serverVersion == null ? null : serverVersion.copy();
    }

    /** 返回供界面对照的快照，记录已删除时返回 null。 */
    public FishRecord getServerVersion() {
        return serverVersion == null ? null : serverVersion.copy();
    }
}
