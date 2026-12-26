package kz.store.repository;

import java.sql.*;
import java.util.*;

public class NotificationRepository {
    public void add(Connection c, long userId, String message) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) {
            ps.setLong(1, userId); ps.setString(2, message);
            ps.executeUpdate();
        }
    }

    public List<Map<String, Object>> list(Connection c, long userId) throws SQLException {
        List<Map<String, Object>> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id,message,is_read,created_at FROM notifications WHERE user_id = ? ORDER BY id DESC LIMIT 20")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("message", rs.getString("message"));
                    m.put("read", rs.getInt("is_read") == 1);
                    m.put("createdAt", rs.getString("created_at"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public void markAllRead(Connection c, long userId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE notifications SET is_read = 1 WHERE user_id = ?")) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        }
    }
}
