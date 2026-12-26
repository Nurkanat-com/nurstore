package kz.store.pricing;

import kz.store.model.Product;

/** PATTERN: Strategy — семейство алгоритмов расчёта итоговой цены. */
public interface PricingStrategy {
    long finalPrice(Product p);
    int effectiveDiscount(Product p);
    String name();
}
