package io;

import common.DataFormatException;
import common.SameFileException;
import model.FishRecord;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** 文件仓库的阶段 0 空实现。 */
public class FishFileRepository implements FishRepository {
    @Override
    public List<FishRecord> load(File file) throws DataFormatException, IOException {
        throw new UnsupportedOperationException("文件仓库尚未实现");
    }

    @Override
    public void save(File file, List<FishRecord> records) throws IOException {
        throw new UnsupportedOperationException("文件仓库尚未实现");
    }

    @Override
    public void export(File target, List<FishRecord> displayed, File currentFile)
            throws IOException, SameFileException {
        throw new UnsupportedOperationException("文件仓库尚未实现");
    }

    @Override
    public FishRecord parseLine(String line, int lineNo) throws DataFormatException {
        throw new UnsupportedOperationException("文件仓库尚未实现");
    }

    @Override
    public String formatRecord(FishRecord record) {
        throw new UnsupportedOperationException("文件仓库尚未实现");
    }
}
