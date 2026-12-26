package kz.store.pricing;

import kz.store.model.Product;

/** Обычная скидка, заданная в карточке товара. */
public class SalePricing implements PricingStrategy {
    public int effectiveDiscount(Product p) { return p.discountPercent; }
    public long finalPrice(Product p) { return p.price * (100 - effectiveDiscount(p)) / 100; }
    public String name() { return "SALE"; }
}
