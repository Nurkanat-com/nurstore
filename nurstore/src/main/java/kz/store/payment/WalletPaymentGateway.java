package kz.store.payment;

import java.sql.SQLException;
import kz.store.repository.UserRepository;

/** Оплата с внутреннего кошелька. Работает в транзакции вызывающего кода. */
public class WalletPaymentGateway implements PaymentGateway {
    private final UserRepository users;

    public WalletPaymentGateway(UserRepository users) { this.users = users; }

    @Override
    public PaymentResult pay(PaymentRequest r) {
        try {
            return users.debit(r.conn(), r.userId(), r.amount())
                ? PaymentResult.ok() : PaymentResult.fail("Недостаточно средств на кошельке");
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void refund(PaymentRequest r) {
        try { users.credit(r.conn(), r.userId(), r.amount()); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }
}
