package ocean;

import java.nio.file.Files;
import java.nio.file.Path;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

public final class App {
    private App() {}

    public static void main(String[] args) throws Exception {
        Path seed = Path.of("fish_real.txt");
        if (args[0].equals("server")) {
            try (var server = new CollaborationServer(args[1], Integer.parseInt(args[2]),
                    Path.of(args[3]), seed, Path.of(args[4]))) {
                System.out.printf("海洋鱼类资料库 %s · TLS 服务器已监听 %s:%d%n", args[5], args[1], server.port());
                server.start().join();
            }
            return;
        }
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        var data = new Workspace(null, FishFiles.read(seed));
        var accounts = new Accounts(Files.createDirectories(Path.of(args[2])).resolve("本地账户.tsv"));
        while (true) {
            Dialogs.Credentials[] result = new Dialogs.Credentials[1];
            SwingUtilities.invokeAndWait(() -> result[0] = Dialogs.login(null, "客户端 " + args[1] + " · 本地登录"));
            if (result[0] == null) return;
            var credentials = result[0];
            try {
                Accounts.Role role = accounts.authenticate(credentials.user(), credentials.password());
                SwingUtilities.invokeLater(() -> new MainFrame(args[1], args[5], data, accounts,
                        credentials.user(), role, Path.of(args[3]), args[4]).setVisible(true));
                return;
            } catch (IllegalArgumentException error) {
                SwingUtilities.invokeAndWait(() -> JOptionPane.showMessageDialog(null, error.getMessage(),
                        "登录失败", JOptionPane.ERROR_MESSAGE));
            }
        }
    }
}
