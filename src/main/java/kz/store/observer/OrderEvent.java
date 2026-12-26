package kz.store.observer;

import java.sql.Connection;
import kz.store.model.Order;
import kz.store.model.Product;

/** Событие заказа; несёт Connection, чтобы наблюдатели работали в той же транзакции. */
public record OrderEvent(OrderEventType type, Connection conn, Order order, Product product) {}
