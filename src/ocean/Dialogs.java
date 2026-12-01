package ocean;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

final class Dialogs {
    record Credentials(String user, String password) {}
    record Connection(String host, int port, String nickname, Credentials credentials) {}

    private Dialogs() {}

    static Credentials login(Component parent, String title) {
        var user = new JTextField(18);
        var password = new JPasswordField(18);
        JPanel form = form("账户", user, "密码", password);
        if (!confirm(parent, form, title)) return null;
        return new Credentials(user.getText().strip(), new String(password.getPassword()));
    }

    static Connection connect(Component parent, String instance, String defaultPort, String defaultUser) {
        var host = new JTextField("localhost", 18);
        var port = new JTextField(defaultPort, 18);
        var nickname = new JTextField(instance, 18);
        var user = new JTextField(defaultUser, 18);
        var password = new JPasswordField(18);
        var form = form("服务器地址", host, "端口", port, "课堂昵称", nickname,
                "协作账户", user, "密码", password);
        while (confirm(parent, form, "连接协作服务器")) {
            try {
                int value = Integer.parseInt(port.getText().strip());
                if (value < 1 || value > 65535) throw new NumberFormatException();
                if (host.getText().isBlank() || nickname.getText().isBlank() || user.getText().isBlank()) {
                    error(parent, "地址、昵称和账户必填");
                    continue;
                }
                return new Connection(host.getText().strip(), value, nickname.getText().strip(),
                        new Credentials(user.getText().strip(), new String(password.getPassword())));
            } catch (NumberFormatException error) {
                error(parent, "端口应为 1 到 65535 的整数");
            }
        }
        return null;
    }

    static Fish fish(Component parent, Fish existing) {
        var fields = new JTextField[8];
        var form = new JPanel(new GridLayout(0, 2, 8, 6));
        List<String> values = existing == null ? java.util.Collections.nCopies(8, "") : existing.fields("");
        for (int i = 0; i < fields.length; i++) {
            fields[i] = new JTextField(values.get(i), 34);
            JLabel label = new JLabel(Fish.LABELS.get(i));
            label.setLabelFor(fields[i]);
            form.add(label);
            form.add(fields[i]);
        }
        fields[0].setEditable(existing == null);
        while (confirm(parent, form, existing == null ? "新增鱼类" : "修改鱼类 · " + existing.id())) {
            try {
                var raw = java.util.Arrays.stream(fields).map(JTextField::getText).toArray(String[]::new);
                if (existing == null) raw[0] = raw[0].strip();
                return Fish.fromFields(raw);
            } catch (IllegalArgumentException error) {
                error(parent, error.getMessage());
            }
        }
        return null;
    }

    static void compare(Component parent, Fish left, Fish right) {
        var first = left.fields("未知");
        var second = right.fields("未知");
        var tableData = new Object[8][4];
        for (int i = 0; i < tableData.length; i++) {
            String difference = first.get(i).equals(second.get(i)) ? "相同" : "不同";
            if (i == 5) {
                difference = left.length() == null || right.length() == null ? "无法计算差值"
                        : Double.compare(left.length(), right.length()) == 0 ? "相同"
                        : "相差 " + java.math.BigDecimal.valueOf(left.length())
                                .subtract(java.math.BigDecimal.valueOf(right.length())).abs()
                                .stripTrailingZeros().toPlainString() + " 厘米";
            }
            tableData[i] = new Object[]{Fish.LABELS.get(i), first.get(i), second.get(i), difference};
        }
        var model = new DefaultTableModel(tableData, new Object[]{"字段", left.name(), right.name(), "差异"});
        var table = new JTable(model) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        table.setRowHeight(32);
        table.setRowHeight(6, 72);
        table.setRowHeight(7, 110);
        table.getColumnModel().getColumn(0).setPreferredWidth(120);
        table.getColumnModel().getColumn(1).setPreferredWidth(270);
        table.getColumnModel().getColumn(2).setPreferredWidth(270);
        table.getColumnModel().getColumn(3).setPreferredWidth(112);
        var renderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                String text = value.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
                setText("<html><div style='width:185px'>" + text + "</div></html>");
                setToolTipText("<html><div style='width:360px'>" + text + "</div></html>");
            }
        };
        table.getColumnModel().getColumn(1).setCellRenderer(renderer);
        table.getColumnModel().getColumn(2).setCellRenderer(renderer);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(830, 416));
        var details = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(detail(left)), new JScrollPane(detail(right)));
        details.setResizeWeight(0.5);
        details.setPreferredSize(new Dimension(830, 416));
        var tabs = new JTabbedPane();
        tabs.addTab("八项字段与差异", scroll);
        tabs.addTab("完整文本", details);
        JOptionPane.showMessageDialog(parent, tabs, "鱼类对比", JOptionPane.PLAIN_MESSAGE);
    }

    static JTextArea detail(Fish fish) {
        var area = readOnlyArea(12, 26);
        if (fish != null) showDetail(area, fish);
        return area;
    }

    static void showDetail(JTextArea area, Fish fish) {
        if (fish == null) {
            area.setText("选择一条鱼类资料查看详情。");
        } else {
            var text = new StringBuilder();
            var values = fish.fields("未知");
            for (int i = 0; i < values.size(); i++) {
                if (i > 0) text.append("\n\n");
                text.append(Fish.LABELS.get(i)).append("　").append(values.get(i));
            }
            area.setText(text.toString());
        }
        area.setCaretPosition(0);
    }

    static JTextArea readOnlyArea(int rows, int columns) {
        var area = new JTextArea(rows, columns);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setMargin(new java.awt.Insets(10, 12, 10, 12));
        return area;
    }

    static JPanel form(Object... pairs) {
        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 6));
        for (int i = 0; i < pairs.length; i += 2) {
            var field = (Component) pairs[i + 1];
            var label = new JLabel((String) pairs[i]);
            label.setLabelFor(field);
            panel.add(label);
            panel.add(field);
        }
        return panel;
    }

    static boolean confirm(Component parent, Object form, String title) {
        return JOptionPane.showConfirmDialog(parent, form, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "操作失败", JOptionPane.ERROR_MESSAGE);
    }
}
