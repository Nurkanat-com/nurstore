package kz.store.repository;

import java.sql.*;
import java.util.*;
import kz.store.model.User;

public class UserRepository {
    private User map(ResultSet rs) throws SQLException {
        String role = "USER";
        boolean banned = false;
        try {
            String r = rs.getString("role");
            if (r != null && !r.isBlank()) role = r;
            banned = rs.getInt("banned") == 1;
        } catch (SQLException ignored) {}

        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("birth_date"),
                rs.getString("bio"),
                rs.getString("avatar"),
                rs.getString("password_hash"),
                rs.getLong("balance"),
                role,
                banned
        );
    }

    public long create(Connection c, String username, String firstName, String lastName, String email, String birthDate, String hash) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO users(username,first_name,last_name,email,birth_date,password_hash,balance,role,banned) VALUES(?,?,?,?,?,?,0,'USER',0)")) {
            ps.setString(1, username);
            ps.setString(2, firstName);
            ps.setString(3, lastName);
            ps.setString(4, email);
            ps.setString(5, birthDate);
            ps.setString(6, hash);
            ps.executeUpdate();
        }
        return OrderRepository.lastId(c);
    }

    public Optional<User> findByName(Connection c, String username) throws SQLException {
        return one(c, "SELECT * FROM users WHERE username = ?", username);
    }

    public Optional<User> findByEmail(Connection c, String email) throws SQLException {
        return one(c, "SELECT * FROM users WHERE email = ?", email);
    }

    public Optional<User> findById(Connection c, long id) throws SQLException {
        return one(c, "SELECT * FROM users WHERE id = ?", id);
    }

    private Optional<User> one(Connection c, String sql, Object param) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setObject(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    public List<User> search(Connection c, String q) throws SQLException {
        String sql = "SELECT * FROM users WHERE LOWER(username) LIKE ? OR LOWER(first_name) LIKE ? OR LOWER(last_name) LIKE ? ORDER BY id LIMIT 100";
        String pat = "%" + (q == null ? "" : q.trim().toLowerCase(Locale.ROOT)) + "%";
        List<User> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, pat);
            ps.setString(2, pat);
            ps.setString(3, pat);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        }
        return out;
    }

    public void setRole(Connection c, long id, String role) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET role = ? WHERE id = ?")) {
            ps.setString(1, role);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public void setBanned(Connection c, long id, boolean banned) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET banned = ? WHERE id = ?")) {
            ps.setInt(1, banned ? 1 : 0);
            ps.setLong(2, id);
            ps.executeUpdate();
        }
    }

    public void updateProfile(Connection c, long id, String firstName, String lastName, String bio, String avatar) throws SQLException {
        if (avatar != null && !avatar.isBlank()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE users SET first_name = ?, last_name = ?, bio = ?, avatar = ? WHERE id = ?")) {
                ps.setString(1, firstName);
                ps.setString(2, lastName);
                ps.setString(3, bio);
                ps.setString(4, avatar);
                ps.setLong(5, id);
                ps.executeUpdate();
            }
        } else {
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE users SET first_name = ?, last_name = ?, bio = ? WHERE id = ?")) {
                ps.setString(1, firstName);
                ps.setString(2, lastName);
                ps.setString(3, bio);
                ps.setLong(4, id);
                ps.executeUpdate();
            }
        }
    }

    /** Атомарное списание: false, если денег не хватает. */
    public boolean debit(Connection c, long id, long amount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE users SET balance = balance - ? WHERE id = ? AND balance >= ?")) {
            ps.setLong(1, amount); ps.setLong(2, id); ps.setLong(3, amount);
            return ps.executeUpdate() == 1;
        }
    }

    public void credit(Connection c, long id, long amount) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE users SET balance = balance + ? WHERE id = ?")) {
            ps.setLong(1, amount); ps.setLong(2, id);
            ps.executeUpdate();
        }
    }
}