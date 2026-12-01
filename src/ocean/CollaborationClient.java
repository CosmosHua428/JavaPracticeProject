package ocean;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import javax.net.ssl.SSLSocket;

final class CollaborationClient implements AutoCloseable {
    private final SSLSocket socket;
    private final BufferedWriter writer;
    private final Consumer<Wire.Message> events;
    private final AtomicLong ids = new AtomicLong();
    private final ConcurrentHashMap<Long, CompletableFuture<Wire.Message>> pending = new ConcurrentHashMap<>();

    CollaborationClient(String host, int port, Path trust, Consumer<Wire.Message> events) throws Exception {
        this.events = events;
        socket = (SSLSocket) Tls.context(trust, false).getSocketFactory().createSocket();
        try {
            socket.connect(new InetSocketAddress(host, port), 5_000);
            socket.setSoTimeout(5_000);
            var parameters = socket.getSSLParameters();
            parameters.setEndpointIdentificationAlgorithm("HTTPS");
            socket.setSSLParameters(parameters);
            socket.startHandshake();
            socket.setSoTimeout(0);
            writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            Thread.startVirtualThread(this::receive);
        } catch (Exception error) {
            close();
            throw new IOException("连接失败：" + error.getMessage(), error);
        }
    }

    List<String> call(String type, String... fields) throws IOException {
        long id = ids.incrementAndGet();
        var future = new CompletableFuture<Wire.Message>();
        pending.put(id, future);
        Wire.Message response;
        try {
            synchronized (writer) {
                if (socket.isClosed()) throw new IOException("连接已断开");
                writer.write(new Wire.Message(id, type, fields).line());
                writer.write('\n');
                writer.flush();
            }
            response = future.get(6, TimeUnit.SECONDS);
        } catch (ExecutionException | TimeoutException error) {
            close();
            throw new IOException("连接断开或响应超时，服务器未确认结果。重新连接后请刷新核对。", error);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            close();
            throw new IOException("连接操作已取消", error);
        } catch (IOException error) {
            close();
            throw new IOException("连接已断开，服务器未确认结果。重新连接后请刷新核对。", error);
        } finally {
            pending.remove(id);
        }
        if (!response.type().equals("OK")) throw new IOException(response.fields().getFirst());
        return response.fields();
    }

    private void receive() {
        try (var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            for (Wire.Message message; (message = Wire.read(reader)) != null;) {
                if (message.id() == 0) {
                    events.accept(message);
                } else {
                    var future = pending.get(message.id());
                    if (future != null) future.complete(message);
                }
            }
        } catch (IOException | RuntimeException error) {
            // 统一在接收循环结束时通知界面和等待中的请求。
        } finally {
            close();
            pending.forEach((id, future) -> future.completeExceptionally(new IOException("连接已断开")));
            events.accept(new Wire.Message(0, "DISCONNECTED"));
        }
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // 连接已经关闭，无需再次通知。
        }
    }
}
