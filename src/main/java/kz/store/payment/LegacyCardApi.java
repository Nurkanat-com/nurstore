package kz.store.payment;

/** Adaptee: «внешний» банковский API с несовместимым интерфейсом (код ответа, сумма в тиынах). */
public class LegacyCardApi {
    /** @return 0 — успех, 1 — неверный номер карты, 2 — отказ банка */
    public int makeCharge(String cardNo, long amountTiyn) {
        String digits = cardNo == null ? "" : cardNo.replaceAll("\\s", "");
        if (!digits.matches("\\d{16}")) return 1;
        if (digits.endsWith("0000")) return 2;   // тестовая карта, которую банк всегда отклоняет
        return 0;
    }
}
