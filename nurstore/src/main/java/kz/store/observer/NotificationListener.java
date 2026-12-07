package kz.store.observer;

import java.sql.SQLException;
import kz.store.repository.NotificationRepository;

/** Observer: создаёт уведомление (значок колокольчика в шапке). */
public class NotificationListener implements OrderListener {
    private final NotificationRepository notifications;

    public NotificationListener(NotificationRepository n) { this.notifications = n; }

    @Override
    public void onEvent(OrderEvent e) throws SQLException {
        String msg = e.type() == OrderEventType.PURCHASED
            ? "Покупка «" + e.product().title + "» завершена. Игра добавлена в библиотеку."
            : "Возврат «" + e.product().title + "» выполнен: " + e.order().amount() + " ₸ зачислено на кошелёк.";
        notifications.add(e.conn(), e.order().userId(), msg);
    }
}
