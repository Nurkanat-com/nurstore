package kz.store.payment;

/** Adapter: приводит LegacyCardApi к интерфейсу PaymentGateway. */
public class CardPaymentAdapter implements PaymentGateway {
    private final LegacyCardApi api;

    public CardPaymentAdapter(LegacyCardApi api) { this.api = api; }

    @Override
    public PaymentResult pay(PaymentRequest r) {
        int code = api.makeCharge(r.cardNumber(), r.amount() * 100);
        return switch (code) {
            case 0 -> PaymentResult.ok();
            case 1 -> PaymentResult.fail("Неверный номер карты (нужно 16 цифр)");
            default -> PaymentResult.fail("Банк отклонил платёж");
        };
    }

    @Override
    public void refund(PaymentRequest r) { /* возврат за карточный платёж идёт на кошелёк — см. StoreService */ }
}
