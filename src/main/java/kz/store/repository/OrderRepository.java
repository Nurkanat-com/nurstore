package kz.store.repository;

import java.sql.*;
import java.util.*;
import kz.store.model.Order;

@SuppressWarnings({"rawtypes", "unchecked"})
public class OrderRepository {
    private Order map(ResultSet rs) throws SQLException {
        return new Order(rs.getLong("id"), rs.getLong("user_id"), rs.getLong("product_id"), rs.getLong("amount"),
                rs.getString("payment_method"), rs.getString("status"), rs.getString("created_at"));
    }

    public Order create(Connection c, long userId, long productId, long amount, String method) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO orders(user_id,product_id,amount,payment_method,status) VALUES(?,?,?,?,'PAID')")) {
            ps.setLong(1, userId); ps.setLong(2, productId); ps.setLong(3, amount); ps.setString(4, method);
            ps.executeUpdate();
        }
        return findById(c, lastId(c)).orElseThrow();
    }

    static long lastId(Connection c) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
            rs.next();
            return rs.getLong(1);
        }
    }

    public Optional<Order> findById(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM orders WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    public Optional findReceiptData(Connection c, long orderId) throws SQLException {
        String sql = "SELECT o.id, o.user_id, o.amount, o.payment_method, o.status, o.created_at, " +
                "p.title AS product_title, u.username, u.email " +
                "FROM orders o JOIN products p ON p.id = o.product_id JOIN users u ON u.id = o.user_id WHERE o.id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, orderId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", rs.getLong("id"));
                m.put("userId", rs.getLong("user_id"));
                m.put("amount", rs.getLong("amount"));
                m.put("method", rs.getString("payment_method"));
                m.put("status", rs.getString("status"));
                m.put("createdAt", rs.getString("created_at"));
                m.put("title", rs.getString("product_title"));
                m.put("username", rs.getString("username"));
                m.put("email", rs.getString("email"));
                return Optional.of(m);
            }
        }
    }

    public void markRefunded(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE orders SET status = 'REFUNDED' WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    /** История покупок с названиями товаров. */
    public List history(Connection c, long userId) throws SQLException {
        List out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT o.*, p.title FROM orders o JOIN products p ON p.id = o.product_id WHERE o.user_id = ? ORDER BY o.id DESC")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("amount", rs.getLong("amount"));
                    m.put("method", rs.getString("payment_method"));
                    m.put("status", rs.getString("status"));
                    m.put("createdAt", rs.getString("created_at"));
                    out.add(m);
                }
            }
        }
        return out;
    }
}