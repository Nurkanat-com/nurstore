package kz.store.service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TelegramBotService {

    @FunctionalInterface
    public interface ConnectionProvider {
        Connection get() throws SQLException;
    }

    public static final String BOT_TOKEN = System.getenv()
            .getOrDefault("NURSTORE_BOT_TOKEN", "9270028606:AAF-V9qSoI-Ajfrlj18Nen_hsXi3fu5xnKc");
    public static final String BOT_USERNAME = System.getenv()
            .getOrDefault("NURSTORE_BOT_USERNAME", "nurstore_auth_bot");

    private final ConnectionProvider db;
    private final HttpClient http;
    private volatile boolean running = false;
    private long lastUpdateId = 0;

    public TelegramBotService(ConnectionProvider db) {
        this.db = db;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        initSchema();
    }

    public boolean isConfigured() {
        return BOT_TOKEN != null && !BOT_TOKEN.isBlank() && BOT_TOKEN.contains(":");
    }

    public String getBotUsername() {
        return BOT_USERNAME.startsWith("@") ? BOT_USERNAME.substring(1) : BOT_USERNAME;
    }

    private void initSchema() {
        try (Connection c = db.get(); Statement st = c.createStatement()) {
            try {
                st.execute("ALTER TABLE users ADD COLUMN telegram_chat_id TEXT");
            } catch (SQLException ignored) {
                // Колонка уже существует
            }
            st.execute("CREATE TABLE IF NOT EXISTS qr_sessions (" +
                    "token TEXT PRIMARY KEY, " +
                    "mode TEXT NOT NULL, " +
                    "user_id INTEGER, " +
                    "status TEXT NOT NULL, " +
                    "expires_at INTEGER NOT NULL)");
        } catch (SQLException e) {
            throw new IllegalStateException("Ошибка инициализации таблиц Telegram/QR", e);
        }
    }

    public void startPolling() {
        if (!isConfigured()) {
            System.out.println("[Telegram] BOT_TOKEN не задан.");
            return;
        }
        if (running) return;
        running = true;
        Thread t = new Thread(this::pollLoop, "nurstore-tg-poller");
        t.setDaemon(true);
        t.start();
        System.out.println("[Telegram] Бот @" + getBotUsername() + " запущен и ждёт QR-авторизаций.");
    }

    private void pollLoop() {
        while (running) {
            try {
                String url = "https://api.telegram.org/bot" + BOT_TOKEN +
                        "/getUpdates?timeout=20&offset=" + (lastUpdateId + 1);
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(25))
                        .GET()
                        .build();
                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    processUpdatesJson(resp.body());
                } else {
                    Thread.sleep(3000);
                }
            } catch (Exception e) {
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    private void processUpdatesJson(String json) {
        String[] chunks = json.split("\"update_id\"\\s*:\\s*");
        Pattern idPat = Pattern.compile("^(\\d+)");
        Pattern chatPat = Pattern.compile("\"chat\"\\s*:\\s*\\{[^}]*?\"id\"\\s*:\\s*(-?\\d+)");
        Pattern textPat = Pattern.compile("\"text\"\\s*:\\s*\"([^\"]*)\"");

        for (int i = 1; i < chunks.length; i++) {
            String chunk = chunks[i];
            Matcher mId = idPat.matcher(chunk);
            if (!mId.find()) continue;
            long updateId = Long.parseLong(mId.group(1));
            if (updateId > lastUpdateId) {
                lastUpdateId = updateId;
            }
            Matcher mChat = chatPat.matcher(chunk);
            Matcher mText = textPat.matcher(chunk);
            if (mChat.find() && mText.find()) {
                handleIncomingText(mChat.group(1), mText.group(1).trim());
            }
        }
    }

    private void handleIncomingText(String chatId, String text) {
        if (text.startsWith("/start link_")) {
            handleLinkCommand(chatId, text.substring("/start link_".length()).trim());
        } else if (text.startsWith("/start login_")) {
            handleLoginCommand(chatId, text.substring("/start login_".length()).trim());
        } else if (text.startsWith("/start")) {
            sendMessage(chatId, "Привет! Это официальный бот NurStore.\n" +
                    "Отсканируйте QR-код на сайте NurStore, чтобы привязать аккаунт или войти без пароля.");
        }
    }

    private void handleLinkCommand(String chatId, String token) {
        long now = System.currentTimeMillis();
        try (Connection c = db.get()) {
            Long userId = null;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT user_id FROM qr_sessions WHERE token = ? AND mode = 'LINK' AND status = 'PENDING' AND expires_at > ?")) {
                ps.setString(1, token);
                ps.setLong(2, now);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) userId = rs.getLong("user_id");
                }
            }
            if (userId == null) {
                sendMessage(chatId, "Ссылка привязки устарела или уже использована. Создайте новый QR-код в профиле NurStore.");
                return;
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE users SET telegram_chat_id = ? WHERE id = ?")) {
                ps.setString(1, chatId);
                ps.setLong(2, userId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement("UPDATE qr_sessions SET status = 'CONFIRMED' WHERE token = ?")) {
                ps.setString(1, token);
                ps.executeUpdate();
            }
            sendMessage(chatId, "✅ Аккаунт NurStore (" + getUsernameById(userId) + ") успешно привязан!\nТеперь вы можете входить на сайт по QR-коду.");
        } catch (SQLException e) {
            sendMessage(chatId, "Ошибка сервера при привязке аккаунта.");
        }
    }

    private void handleLoginCommand(String chatId, String token) {
        long now = System.currentTimeMillis();
        try (Connection c = db.get()) {
            Long userId = null;
            String username = null;
            boolean banned = false;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, username, banned FROM users WHERE telegram_chat_id = ? LIMIT 1")) {
                ps.setString(1, chatId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        userId = rs.getLong("id");
                        username = rs.getString("username");
                        banned = rs.getInt("banned") == 1;
                    }
                }
            }
            if (userId == null) {
                sendMessage(chatId, "⚠️ Этот Telegram ещё не привязан к аккаунту NurStore.\n" +
                        "Войдите на сайт по логину и паролю, откройте «Мой профиль» и нажмите «Привязать Telegram».");
                return;
            }
            if (banned) {
                sendMessage(chatId, "⛔ Ваш аккаунт NurStore заблокирован администратором.");
                return;
            }
            int updated;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE qr_sessions SET status = 'CONFIRMED', user_id = ? " +
                    "WHERE token = ? AND mode = 'LOGIN' AND status = 'PENDING' AND expires_at > ?")) {
                ps.setLong(1, userId);
                ps.setString(2, token);
                ps.setLong(3, now);
                updated = ps.executeUpdate();
            }
            if (updated == 1) {
                sendMessage(chatId, "🔐 Вход в NurStore подтверждён для игрока " + username + "!");
            } else {
                sendMessage(chatId, "QR-код входа истёк. Нажмите «Обновить QR» на сайте.");
            }
        } catch (SQLException e) {
            sendMessage(chatId, "Ошибка сервера при подтверждении входа.");
        }
    }

    public String createLoginSession() {
        return createSession("LOGIN", null, 180_000L);
    }

    public String createLinkSession(long userId) {
        return createSession("LINK", userId, 300_000L);
    }

    private String createSession(String mode, Long userId, long ttlMs) {
        String token = UUID.randomUUID().toString().replace("-", "");
        long expiresAt = System.currentTimeMillis() + ttlMs;
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO qr_sessions(token, mode, user_id, status, expires_at) VALUES(?, ?, ?, 'PENDING', ?)")) {
            ps.setString(1, token);
            ps.setString(2, mode);
            if (userId == null) ps.setNull(3, Types.INTEGER);
            else ps.setLong(3, userId);
            ps.setLong(4, expiresAt);
            ps.executeUpdate();
            return token;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public String checkSessionStatus(String token) {
        long now = System.currentTimeMillis();
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT status, expires_at FROM qr_sessions WHERE token = ?")) {
            ps.setString(1, token);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return "EXPIRED";
                String status = rs.getString("status");
                long exp = rs.getLong("expires_at");
                if ("CONFIRMED".equals(status)) return "CONFIRMED";
                return exp > now ? "PENDING" : "EXPIRED";
            }
        } catch (SQLException e) {
            return "EXPIRED";
        }
    }

    public Long consumeConfirmedLogin(String token) {
        long now = System.currentTimeMillis();
        try (Connection c = db.get()) {
            Long userId = null;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT user_id FROM qr_sessions WHERE token = ? AND mode = 'LOGIN' AND status = 'CONFIRMED' AND expires_at > ?")) {
                ps.setString(1, token);
                ps.setLong(2, now);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) userId = rs.getLong("user_id");
                }
            }
            if (userId != null) {
                try (PreparedStatement ps = c.prepareStatement("UPDATE qr_sessions SET status = 'USED' WHERE token = ?")) {
                    ps.setString(1, token);
                    ps.executeUpdate();
                }
            }
            return userId;
        } catch (SQLException e) {
            return null;
        }
    }

    public boolean isLinked(long userId) {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT telegram_chat_id FROM users WHERE id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return false;
                String chatId = rs.getString(1);
                return chatId != null && !chatId.isBlank();
            }
        } catch (SQLException e) {
            return false;
        }
    }

    public void unlink(long userId) {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("UPDATE users SET telegram_chat_id = NULL WHERE id = ?")) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public String getUsernameById(long userId) {
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT username FROM users WHERE id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "Игрок";
            }
        } catch (SQLException e) {
            return "Игрок";
        }
    }

    public void notifyUser(long userId, String text) {
        if (!isConfigured()) return;
        try (Connection c = db.get();
             PreparedStatement ps = c.prepareStatement("SELECT telegram_chat_id FROM users WHERE id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String chatId = rs.getString(1);
                    if (chatId != null && !chatId.isBlank()) {
                        sendMessage(chatId, text);
                    }
                }
            }
        } catch (SQLException ignored) {
        }
    }

    public void sendMessage(String chatId, String text) {
        if (!isConfigured()) return;
        try {
            String url = "https://api.telegram.org/bot" + BOT_TOKEN + "/sendMessage";
            String body = "chat_id=" + URLEncoder.encode(chatId, StandardCharsets.UTF_8) +
                    "&text=" + URLEncoder.encode(text, StandardCharsets.UTF_8);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            http.sendAsync(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
        }
    }
}