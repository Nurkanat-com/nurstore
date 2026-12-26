package kz.store.service;

/** Ошибка бизнес-логики, сообщение показывается пользователю. */
public class StoreException extends RuntimeException {
    public StoreException(String message) { super(message); }
}
