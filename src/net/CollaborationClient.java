package net;

import common.AuthException;
import common.ConflictException;
import common.PermissionDeniedException;
import common.RecallDeniedException;
import model.Account;
import model.ChatMessage;
import model.Comment;
import model.FishRecord;
import model.GroupMember;
import model.OperationLog;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** 协作客户端契约。界面应在后台调用可能阻塞的文件及网络操作。 */
public interface CollaborationClient {
    // 连接与认证
    /** 测试服务器是否可达，不建立登录会话。 */
    boolean ping(String host, int port, int timeoutMs);

    /** 登录成功后返回会话，凭据无效或账户禁用时抛出 AuthException。 */
    Session login(String host, int port, String username, String password)
            throws AuthException, IOException;

    /** 注销当前会话。 */
    void logout();

    boolean isConnected();

    /** 当前登录会话，未登录时返回 null。 */
    Session getSession();

    // 共享资料
    /** 拉取全部共享资料及其协作版本。 */
    List<FishRecord> refresh() throws IOException;

    FishRecord create(FishRecord draft) throws ConflictException, PermissionDeniedException, IOException;

    /** 提交修改，沿用原记录编号及读取到的版本。 */
    FishRecord update(FishRecord edited)
            throws ConflictException, PermissionDeniedException, IOException;

    void delete(String id, int version) throws ConflictException, PermissionDeniedException, IOException;

    /** 下载全部共享资料，输出标准八列文件。 */
    void downloadAll(File target) throws IOException;

    // 聊天
    void sendChat(String text) throws IOException;

    /** 读取指定消息编号之后的历史，包含撤回和移除状态。 */
    List<ChatMessage> chatHistory(long sinceMsgId) throws IOException;

    /** 撤回本人发送且仍在两分钟时限内的消息。 */
    void recallMessage(long msgId) throws RecallDeniedException, IOException;

    /** 管理员移除指定消息，历史中保留移除标记。 */
    void removeMessage(long msgId) throws PermissionDeniedException, IOException;

    // 批注与日志
    void addComment(String fishId, String content) throws IOException;

    List<Comment> listComments(String fishId) throws IOException;

    /** 管理员查询全部操作日志。 */
    List<OperationLog> listLogs() throws PermissionDeniedException, IOException;

    /** 查询当前账户自己的操作日志。 */
    List<OperationLog> listMyLogs() throws IOException;

    // 分组与在线状态
    /** 查询同组成员及其在线状态。 */
    List<GroupMember> listGroupMembers() throws IOException;

    List<String> listGroups() throws IOException;

    // 管理员账户管理
    /** 返回账户摘要，摘要不含密码哈希和盐。 */
    List<Account> listAccounts() throws PermissionDeniedException, IOException;

    void addAccount(String username, String password, Role role, String group)
            throws PermissionDeniedException, IOException;

    void disableAccount(String username) throws PermissionDeniedException, IOException;

    void setRole(String username, Role role) throws PermissionDeniedException, IOException;

    void setGroup(String username, String group) throws PermissionDeniedException, IOException;

    void resetPassword(String username, String newPassword)
            throws PermissionDeniedException, IOException;

    // 事件监听
    void addListener(ClientListener listener);

    void removeListener(ClientListener listener);
}
