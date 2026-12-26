package kz.store.payment;

public record PaymentResult(boolean success, String message) {
    public static PaymentResult ok() { return new PaymentResult(true, "OK"); }
    public static PaymentResult fail(String m) { return new PaymentResult(false, m); }
}
