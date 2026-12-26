package kz.store.observer;

import java.sql.SQLException;

/** PATTERN: Observer — интерфейс наблюдателя. */
public interface OrderListener {
    void onEvent(OrderEvent event) throws SQLException;
}
