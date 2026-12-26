package kz.store.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings({"rawtypes", "unchecked"})
public class SocialRepository {

    public String friendshipStatus(Connection c, long meId, long otherId) throws SQLException {
        if (meId == otherId) {
            return "SELF";
        }
        String sql = "SELECT requester_id, addressee_id, status FROM friendships "
                + "WHERE (requester_id = ? AND addressee_id = ?) OR (requester_id = ? AND addressee_id = ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, meId);
            ps.setLong(2, otherId);
            ps.setLong(3, otherId);
            ps.setLong(4, meId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return "NONE";
                }
                String status = rs.getString("status");
                if ("ACCEPTED".equals(status)) {
                    return "FRIEND";
                }
                return rs.getLong("requester_id") == meId ? "OUTGOING" : "INCOMING";
            }
        }
    }

    public void sendRequest(Connection c, long requesterId, long addresseeId) throws SQLException {
        String sql = "INSERT INTO friendships(requester_id, addressee_id, status) VALUES(?, ?, 'PENDING')";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, requesterId);
            ps.setLong(2, addresseeId);
            ps.executeUpdate();
        }
    }

    public boolean acceptRequest(Connection c, long addresseeId, long requesterId) throws SQLException {
        String sql = "UPDATE friendships SET status = 'ACCEPTED' "
                + "WHERE requester_id = ? AND addressee_id = ? AND status = 'PENDING'";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, requesterId);
            ps.setLong(2, addresseeId);
            return ps.executeUpdate() == 1;
        }
    }

    public void removeFriendship(Connection c, long u1, long u2) throws SQLException {
        String sql = "DELETE FROM friendships "
                + "WHERE (requester_id = ? AND addressee_id = ?) OR (requester_id = ? AND addressee_id = ?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, u1);
            ps.setLong(2, u2);
            ps.setLong(3, u2);
            ps.setLong(4, u1);
            ps.executeUpdate();
        }
    }

    public List friendsList(Connection c, long userId) throws SQLException {
        List out = new ArrayList();
        String sql = "SELECT u.id, u.username, u.first_name, u.last_name, u.avatar, f.status, f.requester_id "
                + "FROM friendships f "
                + "JOIN users u ON u.id = CASE WHEN f.requester_id = ? THEN f.addressee_id ELSE f.requester_id END "
                + "WHERE f.requester_id = ? OR f.addressee_id = ? "
                + "ORDER BY f.id DESC";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, userId);
            ps.setLong(3, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map m = new LinkedHashMap();
                    long friendId = rs.getLong("id");
                    m.put("id", friendId);
                    m.put("username", rs.getString("username"));
                    m.put("firstName", rs.getString("first_name"));
                    m.put("lastName", rs.getString("last_name"));
                    m.put("avatar", rs.getString("avatar"));
                    String st = rs.getString("status");
                    if ("ACCEPTED".equals(st)) {
                        m.put("relation", "FRIEND");
                    } else {
                        m.put("relation", rs.getLong("requester_id") == userId ? "OUTGOING" : "INCOMING");
                    }
                    m.put("unreadMessages", unreadMessagesFrom(c, userId, friendId));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public long sendMessage(Connection c, long senderId, long receiverId, String content) throws SQLException {
        String sql = "INSERT INTO messages(sender_id, receiver_id, content, is_read, created_at) "
                + "VALUES(?, ?, ?, 0, datetime('now', '+5 hours'))";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, senderId);
            ps.setLong(2, receiverId);
            ps.setString(3, content);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    public List conversation(Connection c, long meId, long friendId, long afterId) throws SQLException {
        List out = new ArrayList();
        String sql = "SELECT m.id, m.sender_id, m.receiver_id, m.content, m.is_read, m.created_at, u.username "
                + "FROM messages m JOIN users u ON u.id = m.sender_id "
                + "WHERE ((m.sender_id = ? AND m.receiver_id = ?) OR (m.sender_id = ? AND m.receiver_id = ?)) "
                + "AND m.id > ? ORDER BY m.id ASC LIMIT 150";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, meId);
            ps.setLong(2, friendId);
            ps.setLong(3, friendId);
            ps.setLong(4, meId);
            ps.setLong(5, afterId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map m = new LinkedHashMap();
                    long sender = rs.getLong("sender_id");
                    m.put("id", rs.getLong("id"));
                    m.put("senderId", sender);
                    m.put("receiverId", rs.getLong("receiver_id"));
                    m.put("senderName", rs.getString("username"));
                    m.put("mine", sender == meId);
                    m.put("content", rs.getString("content"));
                    m.put("isRead", rs.getInt("is_read") == 1);
                    m.put("createdAt", rs.getString("created_at"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public void markConversationRead(Connection c, long meId, long friendId) throws SQLException {
        String sql = "UPDATE messages SET is_read = 1 WHERE receiver_id = ? AND sender_id = ? AND is_read = 0";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, meId);
            ps.setLong(2, friendId);
            ps.executeUpdate();
        }
    }

    public int unreadMessagesFrom(Connection c, long meId, long senderId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM messages WHERE receiver_id = ? AND sender_id = ? AND is_read = 0";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, meId);
            ps.setLong(2, senderId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int totalUnreadMessages(Connection c, long meId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM messages WHERE receiver_id = ? AND is_read = 0";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, meId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public void saveReview(Connection c, long userId, long productId, boolean recommended, String content) throws SQLException {
        String sql = "INSERT INTO reviews(user_id, product_id, recommended, content) VALUES(?, ?, ?, ?) "
                + "ON CONFLICT(user_id, product_id) DO UPDATE SET recommended = excluded.recommended, "
                + "content = excluded.content, created_at = CURRENT_TIMESTAMP";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setLong(2, productId);
            ps.setInt(3, recommended ? 1 : 0);
            ps.setString(4, content);
            ps.executeUpdate();
        }
    }

    public List reviewsByUser(Connection c, long userId) throws SQLException {
        List out = new ArrayList();
        String sql = "SELECT r.id, r.product_id, p.title, p.image_url, r.recommended, r.content, r.created_at "
                + "FROM reviews r JOIN products p ON p.id = r.product_id "
                + "WHERE r.user_id = ? ORDER BY r.id DESC";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map m = new LinkedHashMap();
                    m.put("id", rs.getLong("id"));
                    m.put("productId", rs.getLong("product_id"));
                    m.put("productTitle", rs.getString("title"));
                    m.put("productImage", rs.getString("image_url"));
                    m.put("recommended", rs.getInt("recommended") == 1);
                    m.put("content", rs.getString("content"));
                    m.put("createdAt", rs.getString("created_at"));
                    out.add(m);
                }
            }
        }
        return out;
    }

    public List recentReviews(Connection c) throws SQLException {
        List out = new ArrayList();
        String sql = "SELECT r.id, r.user_id, u.username, u.avatar, r.product_id, p.title, r.recommended, r.content, r.created_at "
                + "FROM reviews r "
                + "JOIN users u ON u.id = r.user_id "
                + "JOIN products p ON p.id = r.product_id "
                + "ORDER BY r.id DESC LIMIT 30";
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Map m = new LinkedHashMap();
                m.put("id", rs.getLong("id"));
                m.put("userId", rs.getLong("user_id"));
                m.put("username", rs.getString("username"));
                m.put("avatar", rs.getString("avatar"));
                m.put("productId", rs.getLong("product_id"));
                m.put("productTitle", rs.getString("title"));
                m.put("recommended", rs.getInt("recommended") == 1);
                m.put("content", rs.getString("content"));
                m.put("createdAt", rs.getString("created_at"));
                out.add(m);
            }
        }
        return out;
    }
}