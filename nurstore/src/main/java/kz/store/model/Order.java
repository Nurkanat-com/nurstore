package kz.store.model;

public record Order(long id, long userId, long productId, long amount, String method, String status, String createdAt) {}
