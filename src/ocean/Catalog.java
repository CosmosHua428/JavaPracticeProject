package ocean;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

final class Catalog {
    private final Map<String, Fish> data = new LinkedHashMap<>();

    Catalog(Collection<Fish> fish) {
        fish.forEach(this::add);
    }

    List<Fish> all() {
        return List.copyOf(data.values());
    }

    Fish require(String id) {
        Fish fish = data.get(id);
        if (fish == null) throw new IllegalArgumentException("鱼类编号不存在：" + id);
        return fish;
    }

    void add(Fish fish) {
        if (data.putIfAbsent(fish.id(), fish) != null) {
            throw new IllegalArgumentException("鱼类编号已存在：" + fish.id());
        }
    }

    void change(String operation, String id, Fish fish) {
        switch (operation) {
            case "ADD" -> add(fish);
            case "UPDATE" -> {
                require(id);
                if (!id.equals(fish.id())) throw new IllegalArgumentException("修改时不能变更编号");
                data.put(id, fish);
            }
            case "DELETE" -> {
                require(id);
                data.remove(id);
            }
            default -> throw new IllegalArgumentException("未知的资料操作");
        }
    }

    List<Fish> query(String keyword, String family, String habitat, boolean sorted, boolean descending) {
        String search = keyword.strip().toLowerCase(Locale.ROOT);
        var matches = data.values().stream().filter(fish ->
                (family.isEmpty() || fish.family().equals(family))
                && (habitat.isEmpty() || fish.habitat().equals(habitat))
                && fish.fields("").stream().anyMatch(field -> field.toLowerCase(Locale.ROOT).contains(search)));
        if (sorted) {
            Comparator<Double> size = descending ? Comparator.reverseOrder() : Comparator.naturalOrder();
            // 先决定已知体长的排序方向，再把空值统一放到末尾。
            matches = matches.sorted(Comparator.comparing(Fish::length, Comparator.nullsLast(size)));
        }
        return matches.toList();
    }

    static Map<String, Integer> count(Collection<Fish> fish, Function<Fish, String> field) {
        Map<String, Integer> totals = new TreeMap<>();
        for (Fish row : fish) {
            String value = field.apply(row);
            totals.merge(value.isBlank() ? "未填写" : value, 1, Integer::sum);
        }
        return totals;
    }
}
