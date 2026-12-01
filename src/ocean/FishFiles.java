package ocean;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

final class FishFiles {
    static final String HEADER = "id|nameCn|scientificName|family|habitat|maxLengthCm|sourceRef|description";

    private FishFiles() {}

    static List<Fish> read(Path path) throws IOException {
        try (var reader = Files.newBufferedReader(path)) {
            String header = reader.readLine();
            if (header != null && header.startsWith("\uFEFF")) header = header.substring(1);
            if (!HEADER.equals(header)) throw new IOException("文件损坏或缺少标准八列表头");
            Catalog result = new Catalog(List.of());
            int number = 1;
            for (String line; (line = reader.readLine()) != null;) {
                number++;
                try {
                    result.add(Fish.parse(line));
                } catch (IllegalArgumentException error) {
                    throw new IOException("文件损坏，第 " + number + " 行：" + error.getMessage(), error);
                }
            }
            return result.all();
        }
    }

    static void write(Path path, List<Fish> fish) throws IOException {
        var lines = new ArrayList<String>();
        lines.add(HEADER);
        fish.forEach(row -> lines.add(row.line()));
        replace(path, lines);
    }

    static Path backup(Path folder, List<Fish> fish) throws IOException {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        Path file = Files.createTempFile(folder, "鱼类备份-" + stamp + "-", ".txt");
        try {
            write(file, fish);
            return file;
        } catch (IOException error) {
            Files.deleteIfExists(file);
            throw error;
        }
    }

    static void replace(Path path, List<String> lines) throws IOException {
        Path target = path.toAbsolutePath().normalize();
        Path temp = Files.createTempFile(target.getParent(), ".ocean-", ".tmp");
        try {
            Files.write(temp, lines);
            // 同目录临时文件写完后再替换目标，避免先截断已有资料。
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
