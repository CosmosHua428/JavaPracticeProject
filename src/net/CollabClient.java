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

/** 协作客户端的阶段 0 空实现。 */
public class CollabClient implements CollaborationClient {
    // 连接与认证
    @Override
    public boolean ping(String host, int port, int timeoutMs) {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public Session login(String host, int port, String username, String password)
            throws AuthException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void logout() {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public boolean isConnected() {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public Session getSession() {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    // 共享资料
    @Override
    public List<FishRecord> refresh() throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public FishRecord create(FishRecord draft)
            throws ConflictException, PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public FishRecord update(FishRecord edited)
            throws ConflictException, PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void delete(String id, int version)
            throws ConflictException, PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void downloadAll(File target) throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    // 聊天
    @Override
    public void sendChat(String text) throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public List<ChatMessage> chatHistory(long sinceMsgId) throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void recallMessage(long msgId) throws RecallDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void removeMessage(long msgId) throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    // 批注与日志
    @Override
    public void addComment(String fishId, String content) throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public List<Comment> listComments(String fishId) throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public List<OperationLog> listLogs() throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public List<OperationLog> listMyLogs() throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    // 分组与在线状态
    @Override
    public List<GroupMember> listGroupMembers() throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public List<String> listGroups() throws IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    // 管理员账户管理
    @Override
    public List<Account> listAccounts() throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void addAccount(String username, String password, Role role, String group)
            throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void disableAccount(String username) throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void setRole(String username, Role role) throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void setGroup(String username, String group) throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void resetPassword(String username, String newPassword)
            throws PermissionDeniedException, IOException {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    // 事件监听
    @Override
    public void addListener(ClientListener listener) {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }

    @Override
    public void removeListener(ClientListener listener) {
        throw new UnsupportedOperationException("协作客户端尚未实现");
    }
}
