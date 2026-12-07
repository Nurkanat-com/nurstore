package kz.store.payment;

/** PATTERN: Adapter — Target. Единый интерфейс оплаты для магазина. */
public interface PaymentGateway {
    PaymentResult pay(PaymentRequest request);
    /** Возврат денег (для кошелька — зачисление на баланс). */
    void refund(PaymentRequest request);
}
