package dev.clowiance.buyer.configuration.data;

import dev.clowiance.buyer.database.DatabaseType;

public record DatabaseSettings(
    DatabaseType type,
    String h2File,
    String host,
    int port,
    String name,
    String user,
    String password,
    int poolSize,
    boolean ssl
) {
}
