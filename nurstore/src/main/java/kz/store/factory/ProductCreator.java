package kz.store.factory;

import java.sql.ResultSet;
import java.sql.SQLException;
import kz.store.model.Product;

/** PATTERN: Factory Method — Creator. Подклассы решают, какой Product создать. */
public abstract class ProductCreator {
    protected abstract Product create();           // фабричный метод

    public final Product build(ResultSet rs) throws SQLException {
        Product p = create();
        p.fill(rs);
        return p;
    }
}
