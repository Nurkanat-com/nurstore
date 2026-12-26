package kz.store.repository;

import java.sql.*;
import java.util.*;
import kz.store.factory.ProductFactory;
import kz.store.model.Product;

public class ProductRepository {
    private Product map(ResultSet rs) throws SQLException {
        return ProductFactory.forType(rs.getString("type")).build(rs);
    }

    public List<Product> findAll(Connection c, String genre, Long maxPrice) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM products WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (genre != null && !genre.isBlank()) { sql.append(" AND genre = ?"); params.add(genre); }
        if (maxPrice != null) { sql.append(" AND price <= ?"); params.add(maxPrice); }
        sql.append(" ORDER BY featured DESC, id");
        List<Product> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        }
        return out;
    }

    public Optional<Product> findById(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(map(rs)) : Optional.empty(); }
        }
    }

    public List<String> genres(Connection c) throws SQLException {
        List<String> out = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT DISTINCT genre FROM products ORDER BY genre")) {
            while (rs.next()) out.add(rs.getString(1));
        }
        return out;
    }

    public List<Product> library(Connection c, long userId) throws SQLException {
        List<Product> out = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT p.* FROM products p JOIN library l ON l.product_id = p.id WHERE l.user_id = ? ORDER BY l.added_at DESC, p.id")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) out.add(map(rs)); }
        }
        return out;
    }

    public void updateAdminFields(Connection c, long id, long price, int discountPercent, String exePath, boolean featured) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE products SET price = ?, discount_percent = ?, exe_path = ?, featured = ? WHERE id = ?")) {
            ps.setLong(1, price);
            ps.setInt(2, discountPercent);
            ps.setString(3, exePath == null ? "" : exePath.trim());
            ps.setInt(4, featured ? 1 : 0);
            ps.setLong(5, id);
            ps.executeUpdate();
        }
    }

    public long create(Connection c, String title, String type, String genre, String developer,
                       String description, long price, int discountPercent, int releaseYear,
                       int ageRating, String imageUrl, String exePath, boolean featured) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO products(title,type,genre,developer,description,price,discount_percent,release_year,age_rating,image_url,color1,color2,featured,exe_path) " +
                        "VALUES(?,?,?,?,?,?,?,?,?,?,'#1b2838','#2a475e',?,?)")) {
            ps.setString(1, title);
            ps.setString(2, type);
            ps.setString(3, genre);
            ps.setString(4, developer);
            ps.setString(5, description);
            ps.setLong(6, price);
            ps.setInt(7, discountPercent);
            ps.setInt(8, releaseYear);
            ps.setInt(9, ageRating);
            ps.setString(10, imageUrl);
            ps.setInt(11, featured ? 1 : 0);
            ps.setString(12, exePath == null ? "" : exePath.trim());
            ps.executeUpdate();
        }
        return OrderRepository.lastId(c);
    }

    public void delete(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }
}