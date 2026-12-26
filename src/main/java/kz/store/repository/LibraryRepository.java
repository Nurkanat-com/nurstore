package kz.store.repository;

import java.sql.*;
import java.util.*;

public class LibraryRepository {
    public boolean owns(Connection c, long userId, long productId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM library WHERE user_id = ? AND product_id = ?")) {
            ps.setLong(1, userId); ps.setLong(2, productId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public void add(Connection c, long userId, long productId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("INSERT OR IGNORE INTO library(user_id,product_id,installed) VALUES(?,?,0)")) {
            ps.setLong(1, userId); ps.setLong(2, productId);
            ps.executeUpdate();
        }
    }

    public void remove(Connection c, long userId, long productId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM library WHERE user_id = ? AND product_id = ?")) {
            ps.setLong(1, userId); ps.setLong(2, productId);
            ps.executeUpdate();
        }
    }

    public Set<Long> installedIds(Connection c, long userId) throws SQLException {
        Set<Long> ids = new HashSet<>();
        try (PreparedStatement ps = c.prepareStatement("SELECT product_id FROM library WHERE user_id = ? AND installed = 1")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) ids.add(rs.getLong(1));
            }
        }
        return ids;
    }

    public void setInstalled(Connection c, long userId, long productId, boolean installed) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE library SET installed = ? WHERE user_id = ? AND product_id = ?")) {
            ps.setInt(1, installed ? 1 : 0);
            ps.setLong(2, userId);
            ps.setLong(3, productId);
            ps.executeUpdate();
        }
    }
}
