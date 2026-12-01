package ocean;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;

final class MainFrame extends JFrame {
    private final String instance;
    private final Workspace local;
    private final Accounts localAccounts;
    private final Path trust;
    private final String port;
    private String localUser;
    private Accounts.Role localRole;
    private String remoteUser;
    private Accounts.Role remoteRole;
    private CollaborationClient client;
    private Catalog shared = new Catalog(List.of());
    private Map<String, String> versions = Map.of();
    private int generation;
    private final List<Wire.Message> earlyEvents = new ArrayList<>();
    private boolean busy;
    private boolean rendering;
    private boolean reloadFish;
    private boolean reloadNotes;

    private final JTextField search = new JTextField(15);
    private final JComboBox<String> families = filter();
    private final JComboBox<String> habitats = filter();
    private final JComboBox<String> sort = new JComboBox<>(new String[]{"资料顺序", "体长升序", "体长降序"});
    private final Rows rows = new Rows();
    private final JTable table = new JTable(rows);
    private final JTextArea detail = Dialogs.detail(null);
    private final JTextArea familyStats = Dialogs.readOnlyArea(12, 24);
    private final JTextArea habitatStats = Dialogs.readOnlyArea(12, 24);
    private final JLabel identity = new JLabel();
    private final JLabel state = new JLabel();
    private final JLabel notice = new JLabel("就绪");
    private final JLabel notesTitle = new JLabel("请在资料管理页选择鱼类");
    private final JTextArea chat = Dialogs.readOnlyArea(10, 24);
    private final JTextArea notes = Dialogs.readOnlyArea(10, 24);
    private final JTextField chatInput = new JTextField(20);
    private final JTextField noteInput = new JTextField(20);
    private final LinkedHashSet<List<String>> chatEntries = new LinkedHashSet<>();
    private String noteId;

    private final JButton add = button("新增", () -> edit("ADD"));
    private final JButton update = button("修改", () -> edit("UPDATE"));
    private final JButton delete = button("删除", () -> edit("DELETE"));
    private final JButton compare = button("对比所选", this::compare);
    private final JButton connect = button("连接并登录", this::connect);
    private final JButton disconnect = button("注销并返回本地", this::disconnect);
    private final JButton refresh = button("刷新共享资料", this::refresh);
    private final JButton sendChat = button("发送", this::sendChat);
    private final JButton sendNote = button("添加批注", this::sendNote);
    private final JButton logs = button("服务器日志", this::logs);
    private final JButton roles = button("管理角色", this::roles);
    private final JMenuItem open = item("打开资料…", () -> open(false));
    private final JMenuItem save = item("保存", () -> save(false, () -> {}));
    private final JMenuItem saveAs = item("另存为…", () -> save(true, () -> {}));
    private final JMenuItem restore = item("恢复备份…", () -> open(true));
    private final JMenuItem backup = item("备份完整资料…", this::backup);
    private final JMenuItem export = item("导出当前结果…", () -> export(false));
    private final JMenuItem download = item("下载完整共享资料…", () -> export(true));
    private final JMenuItem switchLocal = item("切换本地账户…", this::switchLocal);

    MainFrame(String instance, String version, Workspace local, Accounts accounts, String user,
              Accounts.Role role, Path trust, String port) {
        super("海洋鱼类资料库 · 客户端 " + instance + " · " + version);
        this.instance = instance;
        this.local = local;
        this.localAccounts = accounts;
        this.localUser = user;
        this.localRole = role;
        this.trust = trust;
        this.port = port;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent event) { exit(); }
        });
        setMinimumSize(new Dimension(890, 600));
        setSize(1120, 730);
        setLocationByPlatform(true);
        setJMenuBar(menu());
        var body = new JPanel(new BorderLayout(0, 12));
        body.setBorder(BorderFactory.createEmptyBorder(12, 16, 9, 16));
        setContentPane(body);
        var header = new JPanel(new BorderLayout());
        var title = new JLabel("海洋鱼类资料库");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 25f));
        title.setForeground(new Color(19, 69, 85));
        header.add(title, BorderLayout.WEST);
        header.add(identity, BorderLayout.EAST);
        body.add(header, BorderLayout.NORTH);
        var tabs = new JTabbedPane();
        tabs.addTab("资料管理", dataPanel());
        tabs.addTab("分类统计", statsPanel());
        tabs.addTab("协作工作台", collaborationPanel());
        body.add(tabs, BorderLayout.CENTER);
        var footer = new JPanel(new BorderLayout(10, 0));
        footer.add(state, BorderLayout.WEST);
        footer.add(notice, BorderLayout.EAST);
        body.add(footer, BorderLayout.SOUTH);
        render();
    }

    private JMenuBar menu() {
        var bar = new JMenuBar();
        var files = new JMenu("文件");
        for (JMenuItem action : List.of(open, save, saveAs, backup, restore, export, download)) files.add(action);
        files.addSeparator();
        files.add(item("退出", this::exit));
        bar.add(files);
        var session = new JMenu("账户");
        session.add(switchLocal);
        bar.add(session);
        return bar;
    }

    private JPanel dataPanel() {
        var panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setRowHeight(27);
        table.setFillsViewportHeight(true);
        table.getColumnModel().getColumn(2).setPreferredWidth(155);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting() && !rendering) selection();
        });
        var split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(table), pane("资料详情", detail));
        split.setResizeWeight(0.67);
        var filters = flow(new JLabel("关键词"), search, new JLabel("所属科"), families,
                new JLabel("生境"), habitats, new JLabel("排序"), sort, button("重置", this::reset));
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent event) { filterRows(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent event) { filterRows(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent event) { filterRows(); }
        });
        families.addActionListener(event -> filterRows());
        habitats.addActionListener(event -> filterRows());
        sort.addActionListener(event -> filterRows());
        panel.add(filters, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        panel.add(flow(add, update, delete, compare, new JLabel("按住 Ctrl 选择两行即可对比")), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel statsPanel() {
        var panel = new JPanel(new GridLayout(1, 2, 8, 0));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(pane("按所属科统计", familyStats));
        panel.add(pane("按生境统计", habitatStats));
        return panel;
    }

    private JPanel collaborationPanel() {
        var panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(flow(connect, disconnect, refresh, roles, logs), BorderLayout.NORTH);
        var chatPanel = pane("即时聊天", chat);
        var notesPanel = pane("鱼类批注", notes);
        chatInput.addActionListener(event -> sendChat());
        noteInput.addActionListener(event -> sendNote());
        chatPanel.add(flow(chatInput, sendChat), BorderLayout.SOUTH);
        notesPanel.add(notesTitle, BorderLayout.NORTH);
        notesPanel.add(flow(noteInput, sendNote), BorderLayout.SOUTH);
        var split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, chatPanel, notesPanel);
        split.setResizeWeight(0.50);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private Catalog catalog() { return client == null ? local.catalog() : shared; }
    private Accounts.Role role() { return client == null ? localRole : remoteRole; }

    private void render() {
        rendering = true;
        var all = catalog().all();
        choices(families, all.stream().map(Fish::family).filter(value -> !value.isEmpty()).distinct().sorted().toList());
        choices(habitats, all.stream().map(Fish::habitat).filter(value -> !value.isEmpty()).distinct().sorted().toList());
        familyStats.setText(stats(Catalog.count(all, Fish::family), all.size()));
        habitatStats.setText(stats(Catalog.count(all, Fish::habitat), all.size()));
        familyStats.setCaretPosition(0);
        habitatStats.setCaretPosition(0);
        rendering = false;
        filterRows();
    }

    private void filterRows() {
        if (rendering) return;
        rendering = true;
        List<String> previous = selected().stream().map(Fish::id).toList();
        rows.fish = catalog().query(search.getText(), (String) families.getSelectedItem(),
                (String) habitats.getSelectedItem(), sort.getSelectedIndex() > 0, sort.getSelectedIndex() == 2);
        rows.fireTableDataChanged();
        table.clearSelection();
        for (int i = 0; i < rows.fish.size(); i++) {
            if (previous.contains(rows.fish.get(i).id())) table.addRowSelectionInterval(i, i);
        }
        rendering = false;
        selection();
    }

    private void reset() {
        rendering = true;
        search.setText("");
        families.setSelectedIndex(0);
        habitats.setSelectedIndex(0);
        sort.setSelectedIndex(0);
        rendering = false;
        filterRows();
    }

    private List<Fish> selected() {
        var fish = new ArrayList<Fish>();
        for (int row : table.getSelectedRows()) {
            if (row < rows.fish.size()) fish.add(rows.fish.get(row));
        }
        return fish;
    }

    private void selection() {
        var fish = selected();
        Dialogs.showDetail(detail, fish.isEmpty() ? null : fish.getLast());
        String nextId = client != null && fish.size() == 1 ? fish.getFirst().id() : null;
        if (!java.util.Objects.equals(nextId, noteId)) {
            noteId = nextId;
            notes.setText("");
            noteInput.setText("");
            reloadNotes = noteId != null;
        }
        notesTitle.setText(noteId == null ? "请在资料管理页选择一条鱼类" : noteId + " · " + fish.getFirst().name());
        controls();
        drain();
    }

    private void controls() {
        boolean online = client != null;
        boolean ready = !busy;
        boolean editable = ready && role().canEdit();
        int count = table.getSelectedRowCount();
        identity.setText((online ? "协作模式" : "本地模式") + "   ·   "
                + (online ? remoteUser : localUser) + " / " + role().label + "   ·   客户端 " + instance);
        state.setText("显示 " + rows.fish.size() + " / " + catalog().all().size() + " 条"
                + (online ? "   ·   共享资料" : local.dirty() ? "   ·   有未保存修改" : "   ·   本地资料")
                + (!online && local.path() != null ? "   ·   " + local.path().getFileName() : ""));
        add.setEnabled(editable);
        update.setEnabled(editable && count == 1);
        delete.setEnabled(editable && count == 1);
        compare.setEnabled(count == 2);
        open.setEnabled(ready && !online);
        save.setEnabled(editable && !online);
        saveAs.setEnabled(editable && !online);
        restore.setEnabled(editable && !online);
        backup.setEnabled(editable);
        export.setEnabled(ready);
        download.setEnabled(ready && online);
        switchLocal.setEnabled(ready && !online);
        connect.setEnabled(ready && !online);
        disconnect.setEnabled(ready && online);
        refresh.setEnabled(ready && online);
        boolean admin = online && remoteRole == Accounts.Role.ADMIN;
        logs.setVisible(admin);
        logs.setEnabled(ready && admin);
        roles.setVisible(admin);
        roles.setEnabled(ready && admin);
        chatInput.setEnabled(ready && online);
        sendChat.setEnabled(ready && online);
        noteInput.setEnabled(editable && online && noteId != null);
        sendNote.setEnabled(editable && online && noteId != null);
    }

    private void edit(String operation) {
        Fish current = operation.equals("ADD") ? null : selected().getFirst();
        String version = current == null ? null : versions.get(current.id());
        CollaborationClient connection = client;
        Fish next;
        if (operation.equals("DELETE")) {
            if (!Dialogs.confirm(this, "确定删除「" + current.name() + "」？", "删除鱼类")) return;
            next = null;
        } else {
            next = Dialogs.fish(this, current);
            if (next == null) return;
        }
        if (connection != client) {
            Dialogs.error(this, "连接已断开，修改未提交");
            return;
        }
        if (busy) {
            Dialogs.error(this, "正在刷新资料，请重试此项操作");
            return;
        }
        if (connection == null) {
            try {
                local.change(operation, current == null ? next.id() : current.id(), next);
                notice.setText("本地资料已更新");
                render();
            } catch (IllegalArgumentException error) {
                Dialogs.error(this, error.getMessage());
            }
        } else {
            task("正在提交共享资料", () -> switch (operation) {
                case "ADD" -> connection.call(operation, next.line());
                case "UPDATE" -> connection.call(operation, version, next.line());
                default -> connection.call(operation, current.id(), version);
            }, ignored -> {
                notice.setText("服务器已确认修改");
                reloadFish = true;
            });
        }
    }

    private void compare() {
        var fish = selected();
        Dialogs.compare(this, fish.get(0), fish.get(1));
    }

    private void open(boolean fromBackup) {
        Path path = choose(false, false, "", fromBackup ? "选择备份" : "打开鱼类资料");
        if (path == null) return;
        task("正在校验文件", () -> FishFiles.read(path), fish -> guardDirty(discard -> {
            if (fromBackup) local.restore(fish);
            else local.open(path, fish);
            render();
            notice.setText(fromBackup ? "已恢复到本地，保存后写入工作文件" : "已打开 " + path.getFileName());
        }));
    }

    private void save(boolean as, Runnable afterward) {
        Path path = as || local.path() == null ? choose(true, false, "我的鱼类.txt", "保存鱼类资料") : local.path();
        if (path == null) return;
        var snapshot = local.fish();
        task("正在保存文件", () -> {
            FishFiles.write(path, snapshot);
            return path;
        }, file -> {
            local.saved(file);
            notice.setText("已保存 " + file.getFileName());
            afterward.run();
        });
    }

    private void backup() {
        CollaborationClient connection = client;
        Path folder = choose(false, true, "", "选择备份目录");
        if (folder == null) return;
        if (connection != client) {
            Dialogs.error(this, "连接已断开，无法备份共享资料");
            return;
        }
        List<Fish> snapshot = catalog().all();
        task("正在备份完整资料", () -> {
            var fish = connection == null ? snapshot : snapshot(connection.call("LIST")).catalog().all();
            return FishFiles.backup(folder, fish);
        }, file -> notice.setText("已生成 " + file.getFileName()));
    }

    private void export(boolean full) {
        CollaborationClient connection = client;
        var visible = rows.fish;
        Path file = choose(true, false, full ? "完整共享资料.txt" : "查询结果.txt", "导出鱼类资料");
        if (file == null) return;
        if (full && connection != client) {
            Dialogs.error(this, "连接已断开，无法下载共享资料");
            return;
        }
        task("正在导出资料", () -> {
            var fish = full ? snapshot(connection.call("LIST")).catalog().all() : visible;
            local.export(file, fish);
            return file;
        }, path -> notice.setText("已导出 " + path.getFileName()));
    }

    private void switchLocal() {
        var credentials = Dialogs.login(this, "切换本地账户");
        if (credentials == null) return;
        task("正在验证本地账户", () -> localAccounts.authenticate(credentials.user(), credentials.password()),
                nextRole -> guardDirty(discard -> {
                    if (discard) local.discard();
                    localUser = credentials.user();
                    localRole = nextRole;
                    render();
                    notice.setText("已切换本地账户");
                }));
    }

    private void guardDirty(Consumer<Boolean> next) {
        if (!local.dirty()) {
            next.accept(false);
            return;
        }
        Object[] options = {"保存", "放弃修改", "取消"};
        int answer = JOptionPane.showOptionDialog(this, "本地资料有未保存的修改。", "处理本地修改",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
        if (answer == 0) save(false, () -> next.accept(false));
        if (answer == 1) next.accept(true);
    }

    private void connect() {
        var config = Dialogs.connect(this, instance, port, localUser);
        if (config == null) return;
        guardDirty(discard -> {
            int attempt = ++generation;
            earlyEvents.clear();
            task("正在连接协作服务器", () -> openSession(config, attempt), session -> {
                if (discard) local.discard();
                client = session.client();
                remoteUser = config.credentials().user();
                remoteRole = session.role();
                chatEntries.clear();
                addChat(session.history());
                apply(session.snapshot());
                notice.setText("已登录协作服务器");
                var waiting = List.copyOf(earlyEvents);
                earlyEvents.clear();
                waiting.forEach(this::event);
            });
        });
    }

    private Session openSession(Dialogs.Connection config, int attempt) throws Exception {
        if (!java.nio.file.Files.isRegularFile(trust)) {
            throw new java.io.IOException("找不到 TLS 信任库，请先启动演示服务器或指定信任库文件");
        }
        var connection = new CollaborationClient(config.host(), config.port(), trust,
                message -> SwingUtilities.invokeLater(() -> {
                    if (attempt != generation) return;
                    if (client == null) earlyEvents.add(message);
                    else event(message);
                }));
        try {
            connection.call("CONNECT", config.nickname());
            String roleName = connection.call("LOGIN", config.credentials().user(), config.credentials().password()).getFirst();
            return new Session(connection, Accounts.Role.valueOf(roleName), snapshot(connection.call("LIST")),
                    connection.call("CHAT_HISTORY"));
        } catch (Exception error) {
            connection.close();
            throw error;
        }
    }

    private void disconnect() {
        var connection = client;
        task("正在注销协作会话", () -> {
            try (connection) { return connection.call("LOGOUT"); }
        }, ignored -> leave("已注销并返回本地资料"));
    }

    private void leave(String message) {
        ++generation;
        if (client != null) client.close();
        client = null;
        reloadFish = false;
        reloadNotes = false;
        chatEntries.clear();
        chat.setText("");
        chatInput.setText("");
        render();
        notice.setText(message);
    }

    private void refresh() {
        reloadFish = true;
        reloadNotes = noteId != null;
        drain();
    }

    private void drain() {
        if (busy || client == null) return;
        CollaborationClient connection = client;
        if (reloadFish) {
            reloadFish = false;
            task("正在同步共享资料", () -> snapshot(connection.call("LIST")), result -> {
                if (connection == client) {
                    apply(result);
                    notice.setText("共享资料已同步");
                }
            });
        } else if (reloadNotes && noteId != null) {
            reloadNotes = false;
            String id = noteId;
            task("正在读取共享批注", () -> connection.call("LIST_COMMENTS", id), result -> {
                if (connection == client && id.equals(noteId)) notes.setText(transcript(result));
            });
        }
    }

    private void event(Wire.Message message) {
        switch (message.type()) {
            case "CHANGED" -> reloadFish = true;
            case "COMMENTED" -> {
                if (message.fields().getFirst().equals(noteId)) reloadNotes = true;
            }
            case "CHAT" -> addChat(message.fields());
            case "ROLE" -> {
                remoteRole = Accounts.Role.valueOf(message.fields().getFirst());
                controls();
                notice.setText("协作角色已更新");
            }
            case "DISCONNECTED" -> leave("连接已断开，已返回本地资料");
            default -> { }
        }
        drain();
    }

    private void sendChat() {
        if (!sendChat.isEnabled() || chatInput.getText().isBlank()) return;
        var connection = client;
        String text = chatInput.getText();
        task("正在发送聊天", () -> connection.call("CHAT", text), ignored -> chatInput.setText(""));
    }

    private void sendNote() {
        if (!sendNote.isEnabled() || noteInput.getText().isBlank()) return;
        var connection = client;
        String id = noteId;
        String text = noteInput.getText();
        task("正在提交批注", () -> connection.call("COMMENT", id, text), ignored -> {
            if (id.equals(noteId)) noteInput.setText("");
        });
    }

    private void addChat(List<String> fields) {
        for (int i = 0; i + 2 < fields.size(); i += 3) {
            chatEntries.add(List.copyOf(fields.subList(i, i + 3)));
            if (chatEntries.size() > 200) chatEntries.removeFirst();
        }
        chat.setText(transcript(chatEntries.stream().flatMap(List::stream).toList()));
        chat.setCaretPosition(chat.getDocument().getLength());
    }

    private void logs() {
        var connection = client;
        task("正在读取服务器日志", () -> connection.call("GET_LOGS"), lines -> {
            var area = Dialogs.readOnlyArea(19, 65);
            area.setText(String.join("\n", lines).replace("\t", "    "));
            area.setCaretPosition(area.getDocument().getLength());
            JOptionPane.showMessageDialog(this, new JScrollPane(area), "服务器日志 · 最近 500 条",
                    JOptionPane.PLAIN_MESSAGE);
        });
    }

    private void roles() {
        var connection = client;
        task("正在读取服务器账户", () -> connection.call("LIST_USERS"), accounts -> {
            var targets = accounts.stream().filter(value -> !value.startsWith(remoteUser + " · ")).toArray(String[]::new);
            var users = new JComboBox<>(targets);
            String[] names = java.util.Arrays.stream(Accounts.Role.values()).map(role -> role.label).toArray(String[]::new);
            var rolesList = new JComboBox<>(names);
            Runnable selectCurrent = () -> {
                String entry = (String) users.getSelectedItem();
                if (entry != null) rolesList.setSelectedIndex(Accounts.Role.valueOf(entry.split(" · ")[1]).ordinal());
            };
            users.addActionListener(event -> selectCurrent.run());
            selectCurrent.run();
            if (targets.length == 0 || !Dialogs.confirm(this, Dialogs.form("账户", users, "新角色", rolesList), "管理角色")) {
                return;
            }
            String name = ((String) users.getSelectedItem()).split(" · ")[0];
            String roleName = Accounts.Role.values()[rolesList.getSelectedIndex()].name();
            if (connection == client && !busy) {
                task("正在更新角色", () -> connection.call("SET_ROLE", name, roleName),
                        ignored -> notice.setText("已更新 " + name + " 的协作角色"));
            }
        });
    }

    private <T> void task(String label, Callable<T> operation, Consumer<T> success) {
        if (busy) {
            Dialogs.error(this, "正在处理上一项操作，请稍后重试");
            return;
        }
        busy = true;
        notice.setText(label + "…");
        controls();
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return operation.call(); }

            @Override protected void done() {
                busy = false;
                controls();
                try {
                    T value = get();
                    notice.setText("就绪");
                    success.accept(value);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException error) {
                    String message = error.getCause().getMessage();
                    notice.setText("操作失败");
                    Dialogs.error(MainFrame.this, message == null ? "无法完成当前操作" : message);
                    if (message != null && message.contains("版本冲突")) reloadFish = true;
                } finally {
                    controls();
                    drain();
                }
            }
        }.execute();
    }

    private void apply(Snapshot snapshot) {
        shared = snapshot.catalog();
        versions = snapshot.versions();
        render();
    }

    private void exit() {
        if (busy) {
            notice.setText("请等待当前操作结束");
            return;
        }
        guardDirty(discard -> {
            ++generation;
            if (client != null) client.close();
            dispose();
        });
    }

    private Path choose(boolean writing, boolean directory, String filename, String title) {
        var chooser = new JFileChooser(Path.of(".").toFile());
        chooser.setDialogTitle(title);
        if (directory) chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (writing) chooser.setSelectedFile(new java.io.File(filename));
        int result = writing ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) return null;
        var file = chooser.getSelectedFile();
        if (writing && file.exists() && !Dialogs.confirm(this, "覆盖 " + file.getName() + "？", "确认覆盖")) return null;
        return file.toPath();
    }

    private static Snapshot snapshot(List<String> fields) {
        var versions = new HashMap<String, String>();
        var fish = new ArrayList<Fish>();
        for (int i = 0; i < fields.size(); i += 2) {
            Fish row = Fish.parse(fields.get(i + 1));
            fish.add(row);
            versions.put(row.id(), fields.get(i));
        }
        return new Snapshot(new Catalog(fish), Map.copyOf(versions));
    }

    private static String transcript(List<String> fields) {
        var output = new StringBuilder();
        for (int i = 0; i + 2 < fields.size(); i += 3) {
            output.append(fields.get(i).replace('T', ' ')).append("   ").append(fields.get(i + 1))
                    .append('\n').append(fields.get(i + 2)).append("\n\n");
        }
        return output.toString();
    }

    private static String stats(Map<String, Integer> totals, int size) {
        var text = new StringBuilder("全部工作资料 · " + size + " 条\n\n");
        totals.forEach((label, count) -> text.append(label).append("   ").append(count).append(" 条\n"));
        return text.toString();
    }

    private static JComboBox<String> filter() {
        var combo = new JComboBox<>(new String[]{""});
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                           boolean selected, boolean focused) {
                return super.getListCellRendererComponent(list, "".equals(value) ? "全部" : value,
                        index, selected, focused);
            }
        });
        return combo;
    }

    private static void choices(JComboBox<String> combo, List<String> available) {
        Object previous = combo.getSelectedItem();
        var model = new DefaultComboBoxModel<String>();
        model.addElement("");
        available.forEach(model::addElement);
        if (available.contains(previous)) model.setSelectedItem(previous);
        combo.setModel(model);
    }

    private static JPanel pane(String title, JTextArea text) {
        var panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createTitledBorder(title));
        panel.add(new JScrollPane(text), BorderLayout.CENTER);
        return panel;
    }

    private static JPanel flow(Component... components) {
        var panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 7, 4));
        for (Component component : components) panel.add(component);
        return panel;
    }

    private static JButton button(String label, Runnable operation) {
        var button = new JButton(label);
        button.addActionListener(event -> operation.run());
        return button;
    }

    private static JMenuItem item(String label, Runnable operation) {
        var item = new JMenuItem(label);
        item.addActionListener(event -> operation.run());
        return item;
    }

    private record Snapshot(Catalog catalog, Map<String, String> versions) {}
    private record Session(CollaborationClient client, Accounts.Role role, Snapshot snapshot, List<String> history) {}

    private static final class Rows extends AbstractTableModel {
        private List<Fish> fish = List.of();

        @Override public int getRowCount() { return fish.size(); }
        @Override public int getColumnCount() { return 6; }
        @Override public String getColumnName(int column) { return Fish.LABELS.get(column); }
        @Override public Object getValueAt(int row, int column) { return fish.get(row).fields("未知").get(column); }
    }
}
