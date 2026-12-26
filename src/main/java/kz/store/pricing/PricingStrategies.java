package kz.store.pricing;

public final class PricingStrategies {
    private PricingStrategies() {}
    public static PricingStrategy byName(String name) {
        return switch (name == null ? "" : name.toUpperCase()) {
            case "REGULAR" -> new RegularPricing();
            case "SALE" -> new SalePricing();
            default -> new BlackFridayPricing();
        };
    }
}
