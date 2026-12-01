package ocean;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Accounts {
    enum Role {
        ADMIN("管理员"), EDITOR("编辑者"), VIEWER("浏览者");

        final String label;
        Role(String label) { this.label = label; }
        boolean canEdit() { return this != VIEWER; }
    }

    private record Account(Role role, byte[] salt, byte[] hash) {}

    private final Path path;
    private final Map<String, Account> data = new LinkedHashMap<>();

    Accounts(Path path) throws IOException {
        this.path = path;
        if (Files.exists(path)) {
            for (String line : Files.readAllLines(path)) {
                String[] fields = line.split("\t", -1);
                if (fields.length != 4) throw new IOException("账户文件格式错误");
                data.put(fields[0], new Account(Role.valueOf(fields[1]),
                        Base64.getDecoder().decode(fields[2]), Base64.getDecoder().decode(fields[3])));
            }
        } else {
            create("admin", Role.ADMIN, "admin-demo");
            create("editor", Role.EDITOR, "editor-demo");
            create("viewer", Role.VIEWER, "viewer-demo");
            save(data);
        }
    }

    private void create(String name, Role role, String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        data.put(name, new Account(role, salt, hash(password, salt)));
    }

    synchronized Role authenticate(String name, String password) {
        Account account = data.get(name);
        // 未知账户也执行同样的密钥派生，减少账号是否存在造成的时序差异。
        byte[] computed = hash(password, account == null ? new byte[16] : account.salt());
        if (account == null || !MessageDigest.isEqual(account.hash(), computed)) {
            throw new IllegalArgumentException("用户名或密码错误");
        }
        return account.role();
    }

    synchronized Role role(String name) {
        Account account = data.get(name);
        if (account == null) throw new IllegalArgumentException("账户不存在");
        return account.role();
    }

    synchronized List<String> list() {
        return data.entrySet().stream().map(entry -> entry.getKey() + " · " + entry.getValue().role().name()).toList();
    }

    synchronized void setRole(String target, Role role) throws IOException {
        role(target);
        Account previous = data.get(target);
        var next = new LinkedHashMap<>(data);
        next.put(target, new Account(role, previous.salt(), previous.hash()));
        save(next);
        data.putAll(next);
    }

    private void save(Map<String, Account> accounts) throws IOException {
        var encoder = Base64.getEncoder();
        var rows = accounts.entrySet().stream().map(entry -> {
            Account account = entry.getValue();
            return String.join("\t", entry.getKey(), account.role().name(), encoder.encodeToString(account.salt()),
                    encoder.encodeToString(account.hash()));
        }).toList();
        FishFiles.replace(path, rows);
    }

    private static byte[] hash(String password, byte[] salt) {
        char[] characters = password.toCharArray();
        var spec = new PBEKeySpec(characters, salt, 210_000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("无法初始化账户校验", error);
        } finally {
            spec.clearPassword();
            Arrays.fill(characters, '\0');
        }
    }
}
