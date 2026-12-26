package kz.store;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import kz.store.db.Database;
import kz.store.observer.*;
import kz.store.payment.*;
import kz.store.pricing.PricingStrategies;
import kz.store.repository.*;
import kz.store.service.StoreService;
import kz.store.web.WebServer;
import kz.store.service.TelegramBotService;
import kz.store.service.AiAssistantService;


public class App {
    public static StoreService buildService(Database db) {
        UserRepository users = new UserRepository();
        LibraryRepository library = new LibraryRepository();
        NotificationRepository notifications = new NotificationRepository();
        SocialRepository social = new SocialRepository();

        OrderEventBus bus = new OrderEventBus();                 // Observer
        bus.subscribe(new LibraryListener(library));
        bus.subscribe(new NotificationListener(notifications));

        Map<String, PaymentGateway> gateways = Map.of(           // Adapter
                "wallet", new WalletPaymentGateway(users),
                "card", new CardPaymentAdapter(new LegacyCardApi()));

        return new StoreService(db,
                PricingStrategies.byName(System.getenv("PRICING_MODE")),  // Strategy
                gateways, bus, users, new ProductRepository(), new OrderRepository(), library, notifications, social);
    }

    public static void main(String[] args) throws Exception {
        Database db = Database.getInstance();                    // Singleton
        db.init();
        StoreService store = buildService(db);


        // Аккаунт администратора (admin / admin123)
        try {
            long adminId = store.register("admin", "Администратор", "NurStore", "admin@nurstore.kz", 1, 1, 1995, "admin123", "admin123");
            store.promoteToAdmin(adminId);
            store.topUp(adminId, 500_000, "4111111111119999", "12/29", "999");
        } catch (kz.store.service.StoreException ignored) { /* уже существует */ }

        // Демо-аккаунты
        try {
            long id1 = store.register("nurdeus", "Нурлан", "Ахметов", "nurdeus@nurstore.kz", 15, 5, 2001, "nurdeus123", "nurdeus123");
            store.topUp(id1, 50_000, "4111111111111111", "12/28", "123");
            store.updateProfile(id1, "Нурлан", "Ахметов", "Люблю тактические шутеры, RPG и инди-проекты. Всегда рад кооперативу!", "");
            store.buy(id1, 1, "wallet", null);
            store.buy(id1, 4, "wallet", null);
            store.writeReview(id1, 1, true, "Отличная динамика и честный баланс! Играем каждый вечер с друзьями.");
        } catch (kz.store.service.StoreException ignored) {}

        try {
            long id2 = store.register("ayla_kz", "Айла", "Серикова", "ayla@nurstore.kz", 22, 8, 2002, "ayla1234", "ayla1234");
            store.topUp(id2, 35_000, "4111111111112222", "10/28", "456");
            store.updateProfile(id2, "Айла", "Серикова", "Прохожу сюжетные RPG и собираю достижения в NurStore.", "");
            store.buy(id2, 2, "wallet", null);
            store.buy(id2, 5, "wallet", null);
            store.writeReview(id2, 2, true, "Невероятная атмосфера киберпанка, саундтрек и постановка квестов на высоте!");
        } catch (kz.store.service.StoreException ignored) {}

        try {
            long id3 = store.register("arman_pro", "Арман", "Калиев", "arman@nurstore.kz", 10, 3, 2000, "arman123", "arman123");
            store.topUp(id3, 25_000, "4111111111113333", "09/29", "789");
            store.updateProfile(id3, "Арман", "Калиев", "Фанат автосимуляторов и футбольных менеджеров.", "");
            store.buy(id3, 10, "wallet", null);
            store.writeReview(id3, 10, true, "Лучший футбольный менеджер сезона, очень глубокая система трансферов.");
        } catch (kz.store.service.StoreException ignored) {}

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8081"));

        TelegramBotService tg = new TelegramBotService(db::getConnection);
        tg.startPolling();

        WebServer server = new WebServer(store, port);
        server.setTelegramBot(tg);
        AiAssistantService ai = new AiAssistantService(store);
        server.setAiAssistant(ai);
        server.start();

        System.out.println("======================================================");
        System.out.println("NurStore v2.0 успешно запущен!");
        System.out.println("На этом ПК:          http://localhost:" + port);
        for (String ip : getLanIps()) {
            System.out.println("Телефон / 2-й ноут:  http://" + ip + ":" + port);
        }
        System.out.println("Игрок:               nurdeus / nurdeus123");
        System.out.println("Администратор:       admin / admin123");
        System.out.println("======================================================");
    }

    private static List<String> getLanIps() {
        List<String> ips = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> nets = NetworkInterface.getNetworkInterfaces();
            while (nets.hasMoreElements()) {
                NetworkInterface ni = nets.nextElement();
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) continue;
                String name = ni.getDisplayName().toLowerCase();
                if (name.contains("vmware") || name.contains("virtualbox") || name.contains("hyper-v") || name.contains("wsl")) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        ips.add(addr.getHostAddress());
                    }
                }
            }
        } catch (Exception ignored) {}
        return ips;
    }


}