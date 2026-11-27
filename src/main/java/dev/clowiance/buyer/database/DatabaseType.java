package dev.clowiance.buyer.database;

import java.util.ArrayList;
import java.util.List;

// отличия диалектов sql сведены сюда, остальной код от типа базы не зависит
public enum DatabaseType {
    POSTGRESQL,
    H2;

    // вставка или обновление по ключу, параметры идут в порядке columns
    public String upsert(String table, List<String> keys, List<String> columns) {
        String marks = String.join(",", columns.stream().map(c -> "?").toList());
        String names = String.join(", ", columns);
        if (this == H2) {
            return "MERGE INTO " + table + " (" + names + ") KEY (" + String.join(", ", keys) + ") VALUES (" + marks + ")";
        }
        List<String> updates = new ArrayList<>();
        for (String column : columns) {
            if (!keys.contains(column)) {
                updates.add(column + " = EXCLUDED." + column);
            }
        }
        return "INSERT INTO " + table + " (" + names + ") VALUES (" + marks + ") ON CONFLICT ("
                + String.join(", ", keys) + ") DO UPDATE SET " + String.join(", ", updates);
    }

    public static DatabaseType parse(String raw) {
        if (raw != null && raw.equalsIgnoreCase("h2")) {
            return H2;
        }
        return POSTGRESQL;
    }
}
