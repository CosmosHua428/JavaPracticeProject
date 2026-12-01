package ocean;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetSocketAddress;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;

final class CollaborationServer implements AutoCloseable {
    private final SSLServerSocket listener;
    private final FileChannel directoryLock;
    private final Path directory;
    private final Path sharedFile;
    private final Accounts accounts;
    private final ServerLog log;
    private final Set<Peer> peers = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> versions = new HashMap<>();
    private Catalog catalog;
    private long revision;

    CollaborationServer(String host, int port, Path directory, Path seed, Path store) throws Exception {
        this.directory = Files.createDirectories(directory);
        directoryLock = claim(directory);
        try {
            sharedFile = directory.resolve("共享鱼类.txt");
            if (!Files.exists(sharedFile)) FishFiles.write(sharedFile, FishFiles.read(seed));
            catalog = new Catalog(FishFiles.read(sharedFile));
            for (Fish fish : catalog.all()) versions.put(fish.id(), ++revision);
            accounts = new Accounts(directory.resolve("账户.tsv"));
            log = new ServerLog(Files.createDirectories(directory.resolve("日志")));
            listener = (SSLServerSocket) Tls.context(store, true).getServerSocketFactory().createServerSocket();
            try {
                listener.bind(new InetSocketAddress(host, port));
            } catch (IOException error) {
                listener.close();
                throw error;
            }
        } catch (Exception error) {
            directoryLock.close();
            throw error;
        }
    }

    private static FileChannel claim(Path directory) throws IOException {
        var channel = FileChannel.open(directory.resolve(".server.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE);
        try {
            if (channel.tryLock() != null) return channel;
        } catch (OverlappingFileLockException ignored) {
            // 同一进程与跨进程争用使用相同的错误提示。
        } catch (IOException error) {
            channel.close();
            throw error;
        }
        channel.close();
        throw new IOException("服务器资料目录正在使用：" + directory);
    }

    int port() { return listener.getLocalPort(); }

    Thread start() {
        return Thread.startVirtualThread(() -> {
            while (!listener.isClosed()) {
                try {
                    Peer peer = new Peer((SSLSocket) listener.accept());
                    peers.add(peer);
                    if (listener.isClosed()) peer.close();
                    else Thread.startVirtualThread(peer::receive);
                } catch (IOException error) {
                    if (!listener.isClosed()) log.write("系统", "监听", "", "异常 " + error.getClass().getSimpleName());
                }
            }
        });
    }

    @Override
    public synchronized void close() throws IOException {
        try {
            listener.close();
            peers.forEach(Peer::close);
        } finally {
            directoryLock.close();
        }
    }

    // 请求检查、文件落盘和版本推进在同一把锁中，广播只向发送队列写入。
    private synchronized void process(Peer peer, Wire.Message request) {
        if (listener.isClosed()) return;
        var fields = request.fields();
        String type = request.type();
        String target = "";
        boolean audit = Set.of("CONNECT", "LOGIN", "LOGOUT", "ADD", "UPDATE", "DELETE",
                "SET_ROLE", "GET_LOGS", "COMMENT").contains(type);
        try {
            int expected = switch (type) {
                case "CONNECT", "ADD", "CHAT", "LIST_COMMENTS" -> 1;
                case "LOGIN", "UPDATE", "DELETE", "COMMENT", "SET_ROLE" -> 2;
                case "LOGOUT", "LIST", "CHAT_HISTORY", "GET_LOGS", "LIST_USERS" -> 0;
                default -> throw new IllegalArgumentException("未知操作");
            };
            if (request.id() <= 0 || fields.size() != expected) throw new IllegalArgumentException("请求字段数量错误");
            target = switch (type) {
                case "LOGIN", "DELETE", "COMMENT", "LIST_COMMENTS", "SET_ROLE" -> limited(fields.getFirst(), 256);
                case "ADD" -> limited(fields.getFirst().split("\\|", 2)[0], 256);
                case "UPDATE" -> limited(fields.get(1).split("\\|", 2)[0], 256);
                case "CONNECT" -> peer.remote();
                default -> "";
            };
            List<String> result = dispatch(peer, type, fields);
            if (audit) log.write(peer.actor(), type, target, "成功");
            peer.send(new Wire.Message(request.id(), "OK", result));
        } catch (IllegalArgumentException | IOException error) {
            String message = error instanceof IOException ? "服务器读写失败，请查看服务器日志" : error.getMessage();
            String result = error instanceof IOException ? "异常 " + error.getClass().getSimpleName() : message;
            log.write(peer.actor(), type, target, result);
            peer.send(new Wire.Message(request.id(), "ERROR", message));
        }
    }

    private List<String> dispatch(Peer peer, String type, List<String> fields) throws IOException {
        if (type.equals("CONNECT")) {
            if (peer.nickname != null) throw new IllegalArgumentException("已经提交昵称");
            peer.nickname = required(fields.getFirst(), 40);
            return List.of();
        }
        if (peer.nickname == null) throw new IllegalArgumentException("请先提交昵称");
        if (type.equals("LOGIN")) {
            if (peer.user != null) throw new IllegalArgumentException("请先注销");
            String user = required(fields.getFirst(), 64);
            var role = accounts.authenticate(user, required(fields.get(1), 128));
            peer.user = user;
            return List.of(role.name());
        }
        if (peer.user == null) throw new IllegalArgumentException("请先登录");
        var role = accounts.role(peer.user);
        switch (type) {
            case "LOGOUT" -> {
                log.write(peer.actor(), "注销会话", peer.user, "成功");
                peer.user = null;
            }
            case "LIST" -> {
                var result = new ArrayList<String>();
                for (Fish fish : catalog.all()) {
                    result.add(Long.toString(versions.get(fish.id())));
                    result.add(fish.line());
                }
                return result;
            }
            case "ADD", "UPDATE", "DELETE" -> {
                requireEdit(role);
                change(type, fields);
                broadcast(new Wire.Message(0, "CHANGED"));
            }
            case "COMMENT" -> {
                requireEdit(role);
                String id = catalog.require(fields.getFirst()).id();
                var comment = new Wire.Message(0, "COMMENT", id, now(), peer.actor(), required(fields.get(1), 2_000));
                append("批注.tsv", comment);
                broadcast(new Wire.Message(0, "COMMENTED", id));
            }
            case "LIST_COMMENTS" -> {
                String id = catalog.require(fields.getFirst()).id();
                return history("批注.tsv", id);
            }
            case "CHAT" -> {
                var message = new Wire.Message(0, "CHAT", now(), peer.actor(), required(fields.getFirst(), 2_000));
                append("聊天.tsv", message);
                broadcast(message);
            }
            case "CHAT_HISTORY" -> { return history("聊天.tsv", null); }
            case "GET_LOGS" -> {
                requireAdmin(role);
                return log.recent();
            }
            case "LIST_USERS" -> {
                requireAdmin(role);
                return accounts.list();
            }
            case "SET_ROLE" -> {
                requireAdmin(role);
                String target = fields.getFirst();
                if (target.equals(peer.user)) throw new IllegalArgumentException("当前管理员不能修改自己的角色");
                var updated = Accounts.Role.valueOf(fields.get(1));
                accounts.setRole(target, updated);
                for (Peer other : peers) {
                    if (target.equals(other.user)) other.send(new Wire.Message(0, "ROLE", updated.name()));
                }
            }
            default -> throw new IllegalArgumentException("未知操作");
        }
        return List.of();
    }

    private void change(String type, List<String> fields) throws IOException {
        Fish fish = switch (type) {
            case "ADD" -> Fish.parse(fields.getFirst());
            case "UPDATE" -> Fish.parse(fields.get(1));
            default -> null;
        };
        String id = fish == null ? fields.getFirst() : fish.id();
        if (!type.equals("ADD")) {
            String version = type.equals("UPDATE") ? fields.getFirst() : fields.get(1);
            Long current = versions.get(id);
            if (current == null || !current.toString().equals(version)) {
                throw new IllegalArgumentException("版本冲突：资料已变更或删除，请刷新后重新操作");
            }
        }
        Catalog next = new Catalog(catalog.all());
        next.change(type, id, fish);
        FishFiles.write(sharedFile, next.all());
        catalog = next;
        if (type.equals("DELETE")) versions.remove(id);
        else versions.put(id, ++revision);
    }

    private void append(String filename, Wire.Message message) throws IOException {
        Files.writeString(directory.resolve(filename), message.line() + "\n", StandardOpenOption.CREATE,
                StandardOpenOption.APPEND);
    }

    private List<String> history(String filename, String id) throws IOException {
        Path file = directory.resolve(filename);
        if (!Files.exists(file)) return List.of();
        var recent = new java.util.ArrayDeque<List<String>>();
        try (var reader = Files.newBufferedReader(file)) {
            for (Wire.Message message; (message = Wire.read(reader)) != null;) {
                var fields = message.fields();
                if (id != null && !id.equals(fields.getFirst())) continue;
                recent.addLast(id == null ? fields : fields.subList(1, fields.size()));
                if (recent.size() > 200) recent.removeFirst();
            }
        }
        return recent.stream().flatMap(List::stream).toList();
    }

    private void broadcast(Wire.Message message) {
        for (Peer peer : peers) {
            if (peer.user != null) peer.send(message);
        }
    }

    private static void requireEdit(Accounts.Role role) {
        if (!role.canEdit()) throw new IllegalArgumentException("权限不足：当前账户只能浏览资料");
    }

    private static void requireAdmin(Accounts.Role role) {
        if (role != Accounts.Role.ADMIN) throw new IllegalArgumentException("权限不足：仅管理员可操作");
    }

    private static String limited(String value, int length) {
        if (value.length() > length) throw new IllegalArgumentException("输入超出长度限制");
        return value;
    }

    private static String required(String value, int length) {
        if (value.isBlank()) throw new IllegalArgumentException("必填项不能为空");
        return limited(value, length);
    }

    private static String now() { return OffsetDateTime.now().toString(); }

    private final class Peer {
        private final SSLSocket socket;
        private final ArrayBlockingQueue<Wire.Message> outgoing = new ArrayBlockingQueue<>(256);
        private volatile Thread sender;
        private String nickname;
        private volatile String user;

        Peer(SSLSocket socket) { this.socket = socket; }
        String remote() { return String.valueOf(socket.getRemoteSocketAddress()); }
        String actor() { return user == null ? remote() : user + "（" + nickname + "）"; }

        void send(Wire.Message message) {
            if (!outgoing.offer(message)) close();
        }

        void receive() {
            log.write(remote(), "连接", remote(), "开始");
            try {
                socket.setSoTimeout(8_000);
                socket.startHandshake();
                socket.setSoTimeout(0);
                sender = Thread.startVirtualThread(this::write);
                try (var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                    for (Wire.Message request; (request = Wire.read(reader)) != null;) process(this, request);
                }
            } catch (IOException | RuntimeException error) {
                if (!socket.isClosed()) log.write(actor(), "连接", remote(), "异常 " + error.getClass().getSimpleName());
            } finally {
                log.write(actor(), "连接", remote(), "断开");
                close();
                peers.remove(this);
            }
        }

        void write() {
            try (var writer = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
                while (!socket.isClosed()) {
                    writer.write(outgoing.take().line());
                    writer.write('\n');
                    writer.flush();
                }
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            } catch (IOException error) {
                if (!socket.isClosed()) log.write(actor(), "发送", remote(), "异常 " + error.getClass().getSimpleName());
            } finally {
                close();
            }
        }

        void close() {
            Thread worker = sender;
            if (worker != null && worker != Thread.currentThread()) worker.interrupt();
            try {
                socket.close();
            } catch (IOException ignored) {
                // 并行关闭时连接可能已由另一线程处理。
            }
        }
    }

    private record ServerLog(Path directory) {
        synchronized void write(String user, String action, String target, String result) {
            String line = String.join("\t", now(), clean(user), clean(action), clean(target), clean(result));
            try {
                Files.writeString(directory.resolve(LocalDate.now() + ".log"), line + "\n",
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException error) {
                System.err.println("日志写入失败：" + line);
            }
        }

        synchronized List<String> recent() throws IOException {
            var recent = new java.util.ArrayDeque<String>();
            try (var files = Files.list(directory)) {
                for (Path file : files.filter(path -> path.toString().endsWith(".log")).sorted().toList()) {
                    try (var rows = Files.lines(file)) {
                        rows.forEach(line -> {
                            recent.addLast(line);
                            if (recent.size() > 500) recent.removeFirst();
                        });
                    }
                }
            }
            return List.copyOf(recent);
        }

        private static String clean(String value) {
            return value.replaceAll("\\p{Cntrl}", " ");
        }
    }
}
