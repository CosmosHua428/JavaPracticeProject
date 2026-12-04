package io;

import common.DataFormatException;
import common.SameFileException;
import model.FishRecord;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** 鱼类资料的文件读写与八列文本格式契约。 */
public interface FishRepository {
    /** 按 UTF-8 读取标准八列。只有全部解析成功才返回。 */
    List<FishRecord> load(File file) throws DataFormatException, IOException;

    /** 将完整资料先写入临时文件，再原子替换目标文件。 */
    void save(File file, List<FishRecord> records) throws IOException;

    /** 按给定顺序导出当前显示结果。目标等于当前工作文件时拒绝导出。 */
    void export(File target, List<FishRecord> displayed, File currentFile)
            throws IOException, SameFileException;

    /** 解析一条标准八列记录。描述可包含竖线，空体长解析为 null。 */
    FishRecord parseLine(String line, int lineNo) throws DataFormatException;

    /** 输出一条标准八列记录。未知体长留空，协作版本不写入文件。 */
    String formatRecord(FishRecord record);
}
