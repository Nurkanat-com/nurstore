package kz.store.observer;

import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** PATTERN: Observer — Subject. Рассылает события заказов подписчикам. */
public class OrderEventBus {
    private final List<OrderListener> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(OrderListener l) { listeners.add(l); }
    public void unsubscribe(OrderListener l) { listeners.remove(l); }

    public void publish(OrderEvent e) throws SQLException {
        for (OrderListener l : listeners) l.onEvent(e);
    }
}
