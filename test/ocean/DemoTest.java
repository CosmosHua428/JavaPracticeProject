package ocean;

import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

public final class DemoTest {
    public static void main(String[] args) throws Exception {
        Path work = Files.createTempDirectory(Path.of("build"), "验收-");
        local(work);
        network(work, Path.of(args[0]), Path.of(args[1]));
        swing(work);
        System.out.println("通过：本地资料与文件、双客户端 TLS 协作、冲突、批注、聊天、权限及重启持久化");
    }

    private static void local(Path work) throws Exception {
        List<Fish> seed = FishFiles.read(Path.of("fish_real.txt"));
        check(seed.size() == 10 && seed.stream().filter(f -> f.length() == null).count() == 2,
                "初始数据与未知体长");
        Catalog catalog = new Catalog(seed);
        check(catalog.query("Pagrus", "鲷科", "礁区", false, false).size() == 1, "组合查询");
        for (boolean descending : List.of(true, false)) {
            var ordered = catalog.query("", "", "", true, descending);
            check(ordered.getLast().length() == null && ordered.get(8).length() == null, "未知体长置后");
            check(ordered.getFirst().length() == (descending ? 333.0 : 11.0), "数值排序");
        }
        check(Catalog.count(seed, Fish::habitat).get("礁区") == 4, "全量统计");
        Path saved = work.resolve("保存.txt");
        FishFiles.write(saved, seed);
        check(FishFiles.read(saved).equals(seed), "八列往返");
        Workspace workspace = new Workspace(saved, seed);
        workspace.change("DELETE", seed.getFirst().id(), null);
        Path backup = FishFiles.backup(work, workspace.fish());
        check(workspace.dirty() && FishFiles.read(backup).size() == 9, "备份包含未保存变更");
        Path broken = work.resolve("损坏.txt");
        Files.writeString(broken, FishFiles.HEADER + "\n损坏");
        rejects(() -> workspace.restore(FishFiles.read(broken)), "损坏");
        check(workspace.fish().size() == 9 && workspace.dirty(), "坏备份无法替换工作数据");
        workspace.restore(FishFiles.read(saved));
        check(workspace.dirty() && workspace.fish().size() == 10, "恢复数据并标记未保存");
        rejects(() -> workspace.export(saved, seed), "工作文件");
        Path exported = work.resolve("导出.txt");
        workspace.export(exported, catalog.query("Pagrus", "鲷科", "礁区", true, false));
        check(FishFiles.read(exported).size() == 1 && workspace.dirty(), "筛选导出不清除修改标记");
        workspace.discard();
        check(!workspace.dirty() && workspace.fish().equals(seed), "取消保留本地修改时恢复上次保存状态");
        rejects(() -> catalog.add(seed.getFirst()), "已存在");
        rejects(() -> Fish.parse("F99|测试|Test|||NaN||"), "体长");
    }

    private static void network(Path work, Path store, Path trust) throws Exception {
        var events = new LinkedBlockingQueue<Wire.Message>();
        Path data = work.resolve("服务器");
        Fish fish = Fish.parse("DEMO|验收鱼|Demo fish|验收科|近岸|42||演示");
        try (var server = server(data, store);
             var a = connect(server, trust, "甲", message -> {});
             var b = connect(server, trust, "乙", events::add);
             var viewer = connect(server, trust, "旁听", message -> {})) {
            rejects(() -> {
                try (var duplicate = server(data, store)) {
                    throw new AssertionError("同一资料目录不应同时启动两台服务器");
                }
            }, "正在使用");
            rejects(() -> a.call("LIST"), "登录");
            rejects(() -> a.call("LOGIN", "admin", "错误口令"), "错误");
            a.call("LOGIN", "admin", "admin-demo");
            b.call("LOGIN", "editor", "editor-demo");
            viewer.call("LOGIN", "viewer", "viewer-demo");
            Fish transientFish = Fish.parse("TEMP|临时鱼|Temporary fish|||||");
            a.call("ADD", transientFish.line());
            String firstVersion = version(a.call("LIST"), "TEMP");
            a.call("DELETE", "TEMP", firstVersion);
            a.call("ADD", transientFish.line());
            rejects(() -> b.call("UPDATE", firstVersion, transientFish.line()), "冲突");
            a.call("DELETE", "TEMP", version(a.call("LIST"), "TEMP"));
            a.call("ADD", fish.line());
            await(events, "CHANGED");
            String oldVersion = version(b.call("LIST"), "DEMO");
            Fish changed = Fish.parse("DEMO|验收鱼|Demo fish|验收科|大洋|52||乙已编辑");
            b.call("UPDATE", oldVersion, changed.line());
            check(a.call("LIST").stream().anyMatch(value -> value.contains("乙已编辑")), "双向共享");
            rejects(() -> a.call("DELETE", "DEMO", oldVersion), "冲突");
            a.call("COMMENT", "DEMO", "请核对测量口径");
            await(events, "COMMENTED");
            check(b.call("LIST_COMMENTS", "DEMO").toString().contains("请核对测量口径"), "共享批注");
            a.call("CHAT", "甲的消息");
            check(await(events, "CHAT").fields().contains("甲的消息"), "即时聊天");
            rejects(() -> viewer.call("DELETE", "DEMO", version(a.call("LIST"), "DEMO")), "权限");
            rejects(() -> b.call("GET_LOGS"), "权限");
            a.call("SET_ROLE", "editor", "VIEWER");
            rejects(() -> b.call("COMMENT", "DEMO", "没有写入权限"), "权限");
            a.call("SET_ROLE", "editor", "EDITOR");
            String logs = a.call("GET_LOGS").toString();
            check(logs.contains("权限") && !logs.contains("admin-demo") && !logs.contains("甲的消息"),
                    "管理员读取脱敏日志");
            a.call("LOGOUT");
            rejects(() -> a.call("LIST"), "登录");
        }
        try (var server = server(data, store);
             var a = connect(server, trust, "甲", message -> {})) {
            a.call("LOGIN", "admin", "admin-demo");
            check(a.call("LIST").stream().anyMatch(value -> value.contains("乙已编辑")), "共享文件持久化");
            check(a.call("LIST_COMMENTS", "DEMO").toString().contains("请核对测量口径"), "批注持久化");
            check(a.call("CHAT_HISTORY").toString().contains("甲的消息"), "聊天持久化");
            check(a.call("GET_LOGS").toString().contains("权限"), "日志持久化");
            server.close();
            rejects(() -> a.call("LIST"), "连接");
        }
    }

    private static void swing(Path work) throws Exception {
        var workspace = new Workspace(null, FishFiles.read(Path.of("fish_real.txt")));
        var accounts = new Accounts(work.resolve("界面账户.tsv"));
        SwingUtilities.invokeAndWait(() -> {
            var frame = new MainFrame("验收", "0.1.0", workspace, accounts, "viewer",
                    Accounts.Role.VIEWER, work, "8844");
            try {
                JTable table = find(frame.getContentPane(), JTable.class, value -> true);
                JButton compare = find(frame.getContentPane(), JButton.class, value -> value.getText().equals("对比所选"));
                JButton add = find(frame.getContentPane(), JButton.class, value -> value.getText().equals("新增"));
                check(table.getRowCount() == 10 && !add.isEnabled() && !compare.isEnabled(), "浏览者界面和初始资料");
                table.setRowSelectionInterval(0, 1);
                check(compare.isEnabled(), "选择两行时启用对比");
                table.addRowSelectionInterval(3, 3);
                check(!compare.isEnabled(), "超过两行时禁用对比");
            } finally {
                frame.dispose();
            }
        });
        System.out.println("通过：Swing 界面初始化、浏览者维护限制和对比入口");
    }

    private static <T extends Component> T find(Container parent, Class<T> type, java.util.function.Predicate<T> match) {
        for (Component component : parent.getComponents()) {
            if (type.isInstance(component) && match.test(type.cast(component))) return type.cast(component);
            if (component instanceof Container child) {
                T result = find(child, type, match);
                if (result != null) return result;
            }
        }
        return null;
    }

    private static CollaborationServer server(Path data, Path store) throws Exception {
        var server = new CollaborationServer("127.0.0.1", 0, data, Path.of("fish_real.txt"), store);
        server.start();
        return server;
    }

    private static CollaborationClient connect(CollaborationServer server, Path trust, String nickname,
                                                java.util.function.Consumer<Wire.Message> events) throws Exception {
        var client = new CollaborationClient("localhost", server.port(), trust, events);
        client.call("CONNECT", nickname);
        return client;
    }

    private static Wire.Message await(LinkedBlockingQueue<Wire.Message> events, String type) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            var event = events.poll(200, TimeUnit.MILLISECONDS);
            if (event != null && event.type().equals(type)) return event;
        }
        throw new AssertionError("未收到事件 " + type);
    }

    private static String version(List<String> rows, String id) {
        for (int i = 0; i < rows.size(); i += 2) {
            if (rows.get(i + 1).startsWith(id + "|")) return rows.get(i);
        }
        throw new AssertionError("资料不存在 " + id);
    }

    private static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    private static void rejects(Checked action, String expected) throws Exception {
        try {
            action.run();
        } catch (Exception error) {
            if (error.getMessage() != null && error.getMessage().contains(expected)) return;
            throw error;
        }
        throw new AssertionError("预期操作失败 " + expected);
    }

    @FunctionalInterface
    private interface Checked {
        void run() throws Exception;
    }
}
