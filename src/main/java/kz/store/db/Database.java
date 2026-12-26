package kz.store.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** PATTERN: Singleton — единственная точка доступа к БД и её конфигурации. */
public final class Database {
    private static volatile Database instance;
    private final String url;

    private Database(String url) { this.url = url; }

    public static Database getInstance() {
        Database local = instance;
        if (local == null) {
            synchronized (Database.class) {
                local = instance;
                if (local == null) {
                    String url = System.getenv().getOrDefault("DB_URL", "jdbc:sqlite:nurstore.db");
                    instance = local = new Database(url);
                }
            }
        }
        return local;
    }

    /** Для тестов: подмена БД на временный файл или in-memory. */
    public static synchronized void configure(String url) { instance = new Database(url); }

    public static Database forUrl(String url) { return new Database(url); }

    public Connection getConnection() throws SQLException {
        Connection c = DriverManager.getConnection(url);
        try (Statement st = c.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = 5000");
        }
        return c;
    }

    /** Создаёт таблицы (schema.sql), применяет миграции и заполняет каталог (seed.sql), если он пуст. */
    public void init() throws SQLException {
        try (Connection c = getConnection()) {
            runScript(c, "/db/schema.sql");
            migrate(c);
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM products")) {
                if (rs.next() && rs.getInt(1) == 0) runScript(c, "/db/seed.sql");
            }
        }
    }

    private void migrate(Connection c) {
        String[] ddl = {
                "ALTER TABLE users ADD COLUMN role TEXT NOT NULL DEFAULT 'USER'",
                "ALTER TABLE users ADD COLUMN banned INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE products ADD COLUMN exe_path TEXT NOT NULL DEFAULT ''",
                "ALTER TABLE library ADD COLUMN local_exe_path TEXT NOT NULL DEFAULT ''",
                """
                CREATE TABLE IF NOT EXISTS messages (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    sender_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    receiver_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    content TEXT NOT NULL,
                    is_read INTEGER NOT NULL DEFAULT 0,
                    created_at TEXT NOT NULL DEFAULT (datetime('now'))
                )
                """,
                "CREATE INDEX IF NOT EXISTS idx_messages_pair ON messages(sender_id, receiver_id, id)"
        };
        for (String sql : ddl) {
            try (Statement st = c.createStatement()) {
                st.execute(sql);
            } catch (SQLException ignored) {
                // Колонка или таблица уже существует
            }
        }
    }

    private void runScript(Connection c, String resource) throws SQLException {
        try (InputStream in = Database.class.getResourceAsStream(resource)) {
            if (in == null) throw new SQLException("Не найден ресурс " + resource);
            StringBuilder sb = new StringBuilder();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (!line.trim().startsWith("--")) sb.append(line).append('\n');
            }
            String script = sb.toString();
            StringBuilder stmt = new StringBuilder();
            boolean inQuote = false;
            for (int i = 0; i < script.length(); i++) {
                char ch = script.charAt(i);
                if (ch == '\'') {
                    inQuote = !inQuote;
                }
                if (ch == ';' && !inQuote) {
                    String sql = stmt.toString().trim();
                    if (!sql.isEmpty()) {
                        try (Statement st = c.createStatement()) { st.execute(sql); }
                    }
                    stmt.setLength(0);
                } else {
                    stmt.append(ch);
                }
            }
            String tail = stmt.toString().trim();
            if (!tail.isEmpty()) {
                try (Statement st = c.createStatement()) { st.execute(tail); }
            }
        } catch (IOException e) {
            throw new SQLException(e);
        }
    }
}