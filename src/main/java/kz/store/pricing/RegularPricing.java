package kz.store.pricing;

import kz.store.model.Product;

public class RegularPricing implements PricingStrategy {
    public long finalPrice(Product p) { return p.price; }
    public int effectiveDiscount(Product p) { return 0; }
    public String name() { return "REGULAR"; }
}
