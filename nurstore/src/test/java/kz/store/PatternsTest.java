package kz.store;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import kz.store.db.Database;
import kz.store.model.Game;
import kz.store.model.Order;
import kz.store.model.Product;
import kz.store.observer.*;
import kz.store.payment.*;
import kz.store.pricing.*;
import kz.store.service.*;
import org.junit.jupiter.api.*;

class PatternsTest {
    private static Product game(long price, int disc) {
        Game g = new Game(); g.price = price; g.discountPercent = disc; return g;
    }

    // TC-01 Strategy
    @Test void strategyPricing() {
        Product p = game(10000, 40);
        assertEquals(10000, new RegularPricing().finalPrice(p));
        assertEquals(6000, new SalePricing().finalPrice(p));
        assertEquals(5000, new BlackFridayPricing().finalPrice(p));
        assertEquals(0, new BlackFridayPricing().finalPrice(game(0, 0)));
    }

    // TC-02 Singleton
    @Test void singletonSameInstance() { assertSame(Database.getInstance(), Database.getInstance()); }

    // TC-03 Adapter
    @Test void cardAdapter() {
        PaymentGateway gw = new CardPaymentAdapter(new LegacyCardApi());
        assertTrue(gw.pay(new PaymentRequest(null, 1, 100, "4111 1111 1111 1111")).success());
        assertFalse(gw.pay(new PaymentRequest(null, 1, 100, "123")).success());
        assertFalse(gw.pay(new PaymentRequest(null, 1, 100, "4111111111110000")).success());
    }

    // TC-04 Observer
    @Test void observerNotifiesAll() throws Exception {
        OrderEventBus bus = new OrderEventBus();
        List<String> log = new ArrayList<>();
        bus.subscribe(e -> log.add("A")); bus.subscribe(e -> log.add("B"));
        bus.publish(new OrderEvent(OrderEventType.PURCHASED, null, null, null));
        assertEquals(List.of("A", "B"), log);
    }

    // TC-05 Factory Method
    @Test void factoryRejectsUnknownType() {
        assertThrows(IllegalArgumentException.class, () -> kz.store.factory.ProductFactory.forType("X"));
    }

    // TC-06..08 Integration: repository + service + транзакции
    @Nested class Integration {
        StoreService store; long uid;

        @BeforeEach void setUp() throws Exception {
            Path f = Files.createTempFile("nurstore", ".db");
            f.toFile().deleteOnExit();
            Database.configure("jdbc:sqlite:" + f);
            Database.getInstance().init();
            store = App.buildService(Database.getInstance());
            uid = store.register("tester", "secret123");
        }

        @Test void buyWithWalletAddsToLibrary() {
            store.topUp(uid, 20000);
            Order o = store.buy(uid, 2, "wallet", null);          // Cyber Night 2077: 60%+10% => 70%
            assertEquals(5997, o.amount());
            assertEquals(20000 - 5997, store.getUser(uid).balance());
            assertEquals(1, store.library(uid).size());
            assertEquals(1, store.notifications(uid, false).size());
        }

        @Test void insufficientFundsRollsBack() {
            assertThrows(StoreException.class, () -> store.buy(uid, 2, "wallet", null));
            assertTrue(store.library(uid).isEmpty());
            assertTrue(store.orderHistory(uid).isEmpty());
        }

        @Test void refundReturnsMoneyAndRemovesGame() {
            store.topUp(uid, 20000);
            Order o = store.buy(uid, 2, "wallet", null);
            store.refund(uid, o.id());
            assertEquals(20000, store.getUser(uid).balance());
            assertTrue(store.library(uid).isEmpty());
            assertThrows(StoreException.class, () -> store.refund(uid, o.id()));
        }

        @Test void cannotBuyTwice() {
            store.buy(uid, 1, "wallet", null);                    // бесплатная игра
            assertThrows(StoreException.class, () -> store.buy(uid, 1, "wallet", null));
        }

        @Test void searchFilters() {
            assertEquals(1, store.search("farm", null, null, null).size());
            assertTrue(store.search(null, "Инди", null, null).size() >= 2);
        }
    }

    @Test void ageRestrictionAndSocialFlow() throws Exception {
        Database db = Database.forUrl("jdbc:sqlite:file:test_v2?mode=memory&cache=shared");
        try (var keepOpen = db.getConnection()) {
            db.init();
            StoreService store = App.buildService(db);
            // Несовершеннолетний пользователь (2012 год рождения)
            long minorId = store.register("kid_player", "Али", "Нурланов", "kid@test.kz", 10, 5, 2012, "pass1234", "pass1234");
            store.topUp(minorId, 50_000);
            assertFalse(store.getUser(minorId).isAdult());
            // Игры 18+ не возвращаются в поиске и недоступны к покупке
            assertTrue(store.search("", "", null, "", false).stream().noneMatch(p -> p.ageRating >= 18));
            assertThrows(StoreException.class, () -> store.buy(minorId, 2, "wallet", null));

            // Взрослый пользователь
            long adultId = store.register("adult_player", "Данияр", "Омаров", "adult@test.kz", 10, 5, 1998, "pass1234", "pass1234");
            assertTrue(store.getUser(adultId).isAdult());
            store.sendFriendRequest(adultId, minorId);
            store.acceptFriendRequest(minorId, adultId);
            assertEquals(1, store.friends(adultId).size());
        }
    }
}
