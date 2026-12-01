package ocean;

import java.util.List;

record Fish(String id, String name, String scientific, String family, String habitat,
            Double length, String source, String description) {
    static final List<String> LABELS = List.of("编号", "中文名", "学名", "所属科", "生境",
            "最大体长（厘米）", "来源", "描述");

    Fish {
        for (String field : List.of(id, name, scientific, family, habitat, source, description)) {
            if (field.indexOf('|') >= 0 || field.indexOf('\n') >= 0 || field.indexOf('\r') >= 0) {
                throw new IllegalArgumentException("字段不能包含竖线或换行");
            }
        }
        if (id.isBlank() || name.isBlank() || scientific.isBlank()) {
            throw new IllegalArgumentException("编号、中文名和学名必填");
        }
        if (length != null && (!Double.isFinite(length) || length <= 0)) {
            throw new IllegalArgumentException("最大体长必须是有限正数，也可以留空");
        }
    }

    static Fish parse(String line) {
        return fromFields(line.split("\\|", -1));
    }

    static Fish fromFields(String[] fields) {
        if (fields.length != 8) throw new IllegalArgumentException("每条资料应包含八列");
        Double length;
        try {
            length = fields[5].isBlank() ? null : Double.valueOf(fields[5].strip());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("最大体长必须为数字", error);
        }
        return new Fish(fields[0], fields[1], fields[2], fields[3], fields[4], length, fields[6], fields[7]);
    }

    List<String> fields(String unknownLength) {
        return List.of(id, name, scientific, family, habitat,
                length == null ? unknownLength : length.toString(), source, description);
    }

    String line() {
        return String.join("|", fields(""));
    }
}
