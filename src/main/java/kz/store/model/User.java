package kz.store.model;

import java.time.LocalDate;
import java.time.Period;

public record User(
        long id,
        String username,
        String firstName,
        String lastName,
        String email,
        String birthDate,
        String bio,
        String avatar,
        String passwordHash,
        long balance,
        String role,
        boolean banned
) {
    public User(long id, String username, String firstName, String lastName, String email,
                String birthDate, String bio, String avatar, String passwordHash, long balance) {
        this(id, username, firstName, lastName, email, birthDate, bio, avatar, passwordHash, balance, "USER", false);
    }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }

    public boolean isAdult() {
        try {
            if (birthDate == null || birthDate.isBlank()) return true;
            return Period.between(LocalDate.parse(birthDate), LocalDate.now()).getYears() >= 18;
        } catch (Exception e) {
            return true;
        }
    }
}