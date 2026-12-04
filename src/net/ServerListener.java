package net;

/** 服务端在线客户端数发生变化时的回调。 */
@FunctionalInterface
public interface ServerListener {
    void onClientCountChanged(int count);
}
