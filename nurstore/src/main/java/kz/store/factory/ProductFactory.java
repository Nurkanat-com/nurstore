package kz.store.factory;

import java.util.Map;
import kz.store.model.*;

/** Выбор нужного Creator по типу товара из БД. */
public final class ProductFactory {
    private static final Map<String, ProductCreator> CREATORS = Map.of(
        "GAME", new ProductCreator() { protected Product create() { return new Game(); } },
        "DLC", new ProductCreator() { protected Product create() { return new Dlc(); } },
        "SOFTWARE", new ProductCreator() { protected Product create() { return new Software(); } });

    private ProductFactory() {}

    public static ProductCreator forType(String type) {
        ProductCreator c = CREATORS.get(type);
        if (c == null) throw new IllegalArgumentException("Неизвестный тип товара: " + type);
        return c;
    }
}
