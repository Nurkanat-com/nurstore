package kz.store.pricing;

import kz.store.model.Product;

/** «Чёрная пятница»: к скидке добавляется ещё 10 п.п. (максимум 90%). Бесплатное остаётся бесплатным. */
public class BlackFridayPricing implements PricingStrategy {
    public int effectiveDiscount(Product p) {
        if (p.price == 0) return 0;
        return Math.min(90, p.discountPercent + 10);
    }
    public long finalPrice(Product p) { return p.price * (100 - effectiveDiscount(p)) / 100; }
    public String name() { return "BLACK_FRIDAY"; }
}
