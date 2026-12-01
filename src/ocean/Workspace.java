package ocean;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class Workspace {
    private Path path;
    private Catalog catalog;
    private List<Fish> saved;
    private boolean dirty;

    Workspace(Path path, List<Fish> fish) {
        open(path, fish);
    }

    Path path() { return path; }
    boolean dirty() { return dirty; }
    Catalog catalog() { return catalog; }
    List<Fish> fish() { return catalog.all(); }

    void open(Path file, List<Fish> fish) {
        catalog = new Catalog(fish);
        saved = catalog.all();
        path = file;
        dirty = false;
    }

    void restore(List<Fish> fish) {
        catalog = new Catalog(fish);
        dirty = true;
    }

    void change(String operation, String id, Fish fish) {
        catalog.change(operation, id, fish);
        dirty = true;
    }

    void saved(Path file) {
        path = file;
        saved = catalog.all();
        dirty = false;
    }

    void discard() {
        open(path, saved);
    }

    void export(Path file, List<Fish> fish) throws IOException {
        if (path != null && (file.toAbsolutePath().normalize().equals(path.toAbsolutePath().normalize())
                || (Files.exists(file) && Files.exists(path) && Files.isSameFile(file, path)))) {
            throw new IOException("导出和下载不能覆盖当前工作文件");
        }
        FishFiles.write(file, fish);
    }
}
