package ocean;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

final class Wire {
    private static final int MAX_LINE = 8 * 1024 * 1024;

    record Message(long id, String type, List<String> fields) {
        Message(long id, String type, String... fields) {
            this(id, type, List.of(fields));
        }

        String line() {
            StringBuilder line = new StringBuilder().append(id).append('\t').append(type);
            for (String field : fields) {
                line.append('\t').append(Base64.getEncoder().encodeToString(field.getBytes(StandardCharsets.UTF_8)));
            }
            return line.toString();
        }
    }

    private Wire() {}

    static Message parse(String line) {
        String[] parts = line.split("\t", -1);
        if (parts.length < 2 || !parts[1].matches("[A-Z_]{1,24}")) {
            throw new IllegalArgumentException("消息格式错误");
        }
        long id = Long.parseLong(parts[0]);
        List<String> fields = new ArrayList<>();
        for (int i = 2; i < parts.length; i++) {
            fields.add(new String(Base64.getDecoder().decode(parts[i]), StandardCharsets.UTF_8));
        }
        return new Message(id, parts[1], List.copyOf(fields));
    }

    static Message read(BufferedReader reader) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int value; (value = reader.read()) != -1;) {
            if (value == '\n') return parse(line.toString());
            if (line.length() == MAX_LINE) throw new IOException("消息超出长度限制");
            line.append((char) value);
        }
        if (!line.isEmpty()) throw new IOException("连接在消息传输途中断开");
        return null;
    }
}
