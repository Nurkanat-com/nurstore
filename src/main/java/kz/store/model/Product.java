package kz.store.model;

import java.sql.ResultSet;
import java.sql.SQLException;

/** Абстрактный продукт магазина (Product в паттерне Factory Method). */
public abstract class Product {
    public long id;
    public String title, genre, developer, description, imageUrl, color1, color2;
    public String exePath = "";
    public long price;
    public int discountPercent, releaseYear, ageRating;
    public boolean featured;

    public abstract String type();
    public abstract String typeLabel();

    public void fill(ResultSet rs) throws SQLException {
        id = rs.getLong("id");
        title = rs.getString("title");
        genre = rs.getString("genre");
        developer = rs.getString("developer");
        description = rs.getString("description");
        price = rs.getLong("price");
        discountPercent = rs.getInt("discount_percent");
        releaseYear = rs.getInt("release_year");
        ageRating = rs.getInt("age_rating");
        imageUrl = rs.getString("image_url");
        color1 = rs.getString("color1");
        color2 = rs.getString("color2");
        featured = rs.getInt("featured") == 1;
        try {
            String ep = rs.getString("exe_path");
            exePath = ep == null ? "" : ep;
        } catch (SQLException ignored) {
            exePath = "";
        }
    }
}