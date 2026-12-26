package kz.store.observer;

import java.sql.SQLException;
import kz.store.repository.LibraryRepository;

/** Observer: добавляет игру в библиотеку после покупки и убирает после возврата. */
public class LibraryListener implements OrderListener {
    private final LibraryRepository library;

    public LibraryListener(LibraryRepository library) { this.library = library; }

    @Override
    public void onEvent(OrderEvent e) throws SQLException {
        long uid = e.order().userId(), pid = e.order().productId();
        if (e.type() == OrderEventType.PURCHASED) library.add(e.conn(), uid, pid);
        else library.remove(e.conn(), uid, pid);
    }
}
