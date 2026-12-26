package kz.store.payment;

import java.sql.Connection;

public record PaymentRequest(Connection conn, long userId, long amount, String cardNumber) {}
