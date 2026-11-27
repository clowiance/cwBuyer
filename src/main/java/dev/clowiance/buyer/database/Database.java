package dev.clowiance.buyer.database;

import dev.clowiance.buyer.configuration.data.DatabaseSettings;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import lombok.Getter;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Database implements AutoCloseable {

    private final Logger log;
    private final HikariDataSource dataSource;
    // одна очередь записи сохраняет порядок изменений
    private final ExecutorService writer;

    @Getter
    private final DatabaseType type;

    public Database(DatabaseSettings settings, File dataFolder, Logger log) {
        this.log = log;
        this.type = settings.type();
        HikariConfig config = new HikariConfig();
        if (type == DatabaseType.H2) {
            configureH2(config, settings, dataFolder);
        } else {
            configurePostgres(config, settings);
        }
        // встроенная база не нуждается в большом пуле
        int pool = type == DatabaseType.H2 ? Math.min(4, settings.poolSize()) : settings.poolSize();
        config.setMaximumPoolSize(pool);
        config.setMinimumIdle(Math.min(2, pool));
        config.setPoolName("cwBuyer-pool");
        config.setConnectionTimeout(8_000);
        this.dataSource = new HikariDataSource(config);
        this.writer = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "cwBuyer-db-writer");
            thread.setDaemon(true);
            return thread;
        });
    }

    private static void configurePostgres(HikariConfig config, DatabaseSettings settings) {
        config.setDriverClassName(org.postgresql.Driver.class.getName());
        config.setJdbcUrl("jdbc:postgresql://" + settings.host() + ':' + settings.port() + '/' + settings.name()
                + "?sslmode=" + (settings.ssl() ? "require" : "disable") + "&ApplicationName=cwBuyer");
        config.setUsername(settings.user());
        config.setPassword(settings.password());
    }

    // слова key, value и day в h2 зарезервированы, а в схеме они используются как имена колонок
    private static void configureH2(HikariConfig config, DatabaseSettings settings, File dataFolder) {
        File file = new File(dataFolder, settings.h2File());
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null) {
            parent.mkdirs();
        }
        config.setDriverClassName(org.h2.Driver.class.getName());
        config.setJdbcUrl("jdbc:h2:file:" + file.getAbsolutePath() + ";NON_KEYWORDS=KEY,VALUE,DAY;DB_CLOSE_ON_EXIT=FALSE");
        config.setUsername("sa");
        config.setPassword("");
    }

    public <T> T query(SqlQuery<T> query) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            return query.run(connection);
        }
    }

    public void execute(SqlTask task) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            task.run(connection);
        }
    }

    // запись в фоне, ошибка не должна ронять игровой поток
    public void submit(String label, SqlTask task) {
        writer.execute(() -> {
            try {
                execute(task);
            } catch (SQLException e) {
                log.log(Level.SEVERE, "Ошибка записи в бд: " + label, e);
            }
        });
    }

    // ждет, пока выполнятся все уже поставленные в очередь записи
    public void barrier() {
        try {
            writer.submit(() -> {
            }).get(15, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            log.log(Level.WARNING, "Очередь записи не ответила вовремя", e);
        }
    }

    @Override
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(15, TimeUnit.SECONDS)) {
                log.warning("Очередь записи не успела завершиться за 15 секунд");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        dataSource.close();
    }
}
