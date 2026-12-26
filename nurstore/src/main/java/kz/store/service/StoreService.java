package kz.store.service;

import java.awt.Desktop;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.*;
import kz.store.db.Database;
import kz.store.model.*;
import kz.store.observer.*;
import kz.store.payment.*;
import kz.store.pricing.PricingStrategy;
import kz.store.repository.*;
import kz.store.util.PasswordHasher;
import kz.store.util.ReceiptPdfGenerator;

public class StoreService {
    public static final int REFUND_DAYS = 14;

    private final Database db;
    private PricingStrategy pricing;
    private final Map<String, PaymentGateway> gateways;
    private final OrderEventBus bus;
    private final UserRepository users;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final LibraryRepository library;
    private final NotificationRepository notifications;
    private final SocialRepository social;

    public StoreService(Database db, PricingStrategy pricing, Map<String, PaymentGateway> gateways, OrderEventBus bus,
                        UserRepository users, ProductRepository products, OrderRepository orders,
                        LibraryRepository library, NotificationRepository notifications, SocialRepository social) {
        this.db = db;
        this.pricing = pricing;
        this.gateways = gateways;
        this.bus = bus;
        this.users = users;
        this.products = products;
        this.orders = orders;
        this.library = library;
        this.notifications = notifications;
        this.social = social;
    }

    public PricingStrategy pricing() { return pricing; }
    public void setPricing(PricingStrategy p) { this.pricing = p; }

    public long register(String username, String firstName, String lastName, String email,
                         int day, int month, int year, String password, String confirmPassword) {
        if (username == null || !username.matches("[A-Za-z0-9_]{3,20}"))
            throw new StoreException("Логин: 3–20 символов (латиница, цифры, _)");
        if (firstName == null || firstName.trim().length() < 2)
            throw new StoreException("Укажите имя (минимум 2 символа)");
        if (lastName == null || lastName.trim().length() < 2)
            throw new StoreException("Укажите фамилию (минимум 2 символа)");
        if (email == null || !email.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            throw new StoreException("Введите корректный E-mail");
        LocalDate birth;
        try {
            birth = LocalDate.of(year, month, day);
        } catch (Exception e) {
            throw new StoreException("Указана некорректная дата рождения");
        }
        if (birth.isAfter(LocalDate.now()) || Period.between(birth, LocalDate.now()).getYears() > 120)
            throw new StoreException("Проверьте корректность года рождения");
        if (password == null || password.length() < 6)
            throw new StoreException("Пароль должен содержать не менее 6 символов");
        if (!password.equals(confirmPassword))
            throw new StoreException("Пароли не совпадают");

        try (Connection c = db.getConnection()) {
            if (users.findByName(c, username.trim()).isPresent())
                throw new StoreException("Этот логин уже занят");
            if (users.findByEmail(c, email.trim().toLowerCase(Locale.ROOT)).isPresent())
                throw new StoreException("Этот E-mail уже зарегистрирован");
            return users.create(c, username.trim(), firstName.trim(), lastName.trim(),
                    email.trim().toLowerCase(Locale.ROOT), birth.toString(), PasswordHasher.hash(password));
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public long register(String username, String password) {
        return register(username, username, "Player", username + "@nurstore.kz", 1, 1, 2000, password, password);
    }

    public long login(String username, String password) {
        try (Connection c = db.getConnection()) {
            Optional<User> u = users.findByName(c, username == null ? "" : username.trim());
            if (u.isEmpty() || !PasswordHasher.verify(password == null ? "" : password, u.get().passwordHash()))
                throw new StoreException("Неверный логин или пароль");
            if (u.get().banned())
                throw new StoreException("Ваш аккаунт заблокирован администратором");
            return u.get().id();
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public User getUser(long id) {
        try (Connection c = db.getConnection()) {
            User u = users.findById(c, id).orElseThrow(() -> new StoreException("Пользователь не найден"));
            if (u.banned()) throw new StoreException("Ваш аккаунт заблокирован администратором");
            return u;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void promoteToAdmin(long userId) {
        try (Connection c = db.getConnection()) {
            users.setRole(c, userId, "ADMIN");
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    private void requireAdmin(long userId) {
        User u = getUser(userId);
        if (!u.isAdmin()) throw new StoreException("Доступ разрешён только администратору");
    }

    public void updateProfile(long userId, String firstName, String lastName, String bio, String avatar) {
        if (firstName == null || firstName.trim().length() < 2)
            throw new StoreException("Имя должно содержать минимум 2 символа");
        if (lastName == null || lastName.trim().length() < 2)
            throw new StoreException("Фамилия должна содержать минимум 2 символа");
        if (avatar != null && avatar.length() > 2_500_000)
            throw new StoreException("Размер аватарки не должен превышать 1.5 МБ");
        try (Connection c = db.getConnection()) {
            users.updateProfile(c, userId, firstName.trim(), lastName.trim(), bio == null ? "" : bio.trim(), avatar);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void topUp(long userId, long amount, String card, String expiry, String cvv) {
        if (amount <= 0 || amount > 1_000_000)
            throw new StoreException("Сумма пополнения: от 1 до 1 000 000 ₸");
        if (card == null || card.isBlank())
            throw new StoreException("Для пополнения необходимо указать банковскую карту");
        if (expiry == null || !expiry.trim().matches("^(0[1-9]|1[0-2])/\\d{2}$"))
            throw new StoreException("Укажите корректный срок действия карты (ММ/ГГ)");
        if (cvv == null || !cvv.trim().matches("^\\d{3}$"))
            throw new StoreException("Введите 3 цифры CVV-кода");

        PaymentGateway cardGw = gateways.get("card");
        if (cardGw == null) throw new StoreException("Платёжный шлюз карт недоступен");

        try (Connection c = db.getConnection()) {
            PaymentResult res = cardGw.pay(new PaymentRequest(c, userId, amount, card));
            if (!res.success()) throw new StoreException(res.message());
            users.credit(c, userId, amount);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void topUp(long userId, long amount) {
        topUp(userId, amount, "4111111111111111", "12/28", "123");
    }

    public List<Product> search(String q, String genre, Long maxPrice, String sort, boolean allowAdult) {
        try (Connection c = db.getConnection()) {
            List<Product> list = new ArrayList<>(products.findAll(c, genre, maxPrice));
            if (!allowAdult) list.removeIf(p -> p.ageRating >= 18);
            if (q != null && !q.isBlank()) {
                String needle = q.toLowerCase(Locale.ROOT).trim();
                list.removeIf(p -> !p.title.toLowerCase(Locale.ROOT).contains(needle));
            }
            Comparator<Product> cmp = switch (sort == null ? "" : sort) {
                case "price_asc" -> Comparator.comparingLong(pricing::finalPrice);
                case "price_desc" -> Comparator.comparingLong(pricing::finalPrice).reversed();
                case "discount" -> Comparator.comparingInt(pricing::effectiveDiscount).reversed();
                default -> null;
            };
            if (cmp != null) list.sort(cmp);
            return list;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public List<Product> search(String q, String genre, Long maxPrice, String sort) {
        return search(q, genre, maxPrice, sort, true);
    }

    public Product getProduct(long id, boolean allowAdult) {
        try (Connection c = db.getConnection()) {
            Product p = products.findById(c, id).orElseThrow(() -> new StoreException("Товар не найден"));
            if (!allowAdult && p.ageRating >= 18)
                throw new StoreException("Контент с возрастным рейтингом 18+ недоступен для вашего аккаунта");
            return p;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public Product getProduct(long id) { return getProduct(id, true); }

    public List<String> genres() {
        try (Connection c = db.getConnection()) { return products.genres(c); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public Order buy(long userId, long productId, String method, String card) {
        PaymentGateway gw = gateways.get(method);
        if (gw == null) throw new StoreException("Неизвестный способ оплаты");
        try (Connection c = db.getConnection()) {
            c.setAutoCommit(false);
            try {
                User u = users.findById(c, userId).orElseThrow(() -> new StoreException("Пользователь не найден"));
                if (u.banned()) throw new StoreException("Ваш аккаунт заблокирован");
                Product p = products.findById(c, productId).orElseThrow(() -> new StoreException("Товар не найден"));
                if (p.ageRating >= 18 && !u.isAdult())
                    throw new StoreException("Покупка игр 18+ разрешена только пользователям старше 18 лет");
                if (library.owns(c, userId, productId)) throw new StoreException("Этот товар уже в вашей библиотеке");
                long price = pricing.finalPrice(p);
                PaymentResult r = gw.pay(new PaymentRequest(c, userId, price, card));
                if (!r.success()) throw new StoreException(r.message());
                Order o = orders.create(c, userId, productId, price, method);
                bus.publish(new OrderEvent(OrderEventType.PURCHASED, c, o, p));
                c.commit();
                return o;
            } catch (Exception e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void refund(long userId, long orderId) {
        try (Connection c = db.getConnection()) {
            c.setAutoCommit(false);
            try {
                Order o = orders.findById(c, orderId).filter(x -> x.userId() == userId)
                        .orElseThrow(() -> new StoreException("Заказ не найден"));
                if (!"PAID".equals(o.status())) throw new StoreException("Заказ уже возвращён");
                LocalDateTime created = LocalDateTime.parse(o.createdAt().replace(' ', 'T'));
                if (Duration.between(created, LocalDateTime.now(ZoneOffset.UTC)).toDays() >= REFUND_DAYS)
                    throw new StoreException("Возврат возможен в течение " + REFUND_DAYS + " дней после покупки");
                Product p = products.findById(c, o.productId()).orElseThrow();
                gateways.get("wallet").refund(new PaymentRequest(c, userId, o.amount(), null));
                orders.markRefunded(c, orderId);
                bus.publish(new OrderEvent(OrderEventType.REFUNDED, c, o, p));
                c.commit();
            } catch (Exception e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    // ---------- PDF-ЧЕК ----------
    @SuppressWarnings("rawtypes")
    public byte[] generateReceiptPdf(long userId, long orderId) {
        try (Connection c = db.getConnection()) {
            User requester = getUser(userId);
            Optional opt = orders.findReceiptData(c, orderId);
            if (opt.isEmpty()) throw new StoreException("Чек по заказу не найден");
            Map data = (Map) opt.get();
            long ownerId = ((Number) data.get("userId")).longValue();
            if (ownerId != userId && !requester.isAdmin())
                throw new StoreException("Нет доступа к этому чеку");
            return ReceiptPdfGenerator.generate(
                    orderId,
                    String.valueOf(data.get("username")),
                    String.valueOf(data.get("email")),
                    String.valueOf(data.get("title")),
                    ((Number) data.get("amount")).longValue(),
                    String.valueOf(data.get("method")),
                    String.valueOf(data.get("status")),
                    String.valueOf(data.get("createdAt"))
            );
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    // ---------- УСТАНОВКА И АВТОЗАПУСК ИГР В 1 КЛИК ----------
    public void toggleInstall(long userId, long productId, boolean installed) {
        try (Connection c = db.getConnection()) {
            if (!library.owns(c, userId, productId)) throw new StoreException("Игра не найдена в библиотеке");
            library.setInstalled(c, userId, productId, installed);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void setLocalExePath(long userId, long productId, String exePath) {
        try (Connection c = db.getConnection()) {
            if (!library.owns(c, userId, productId)) throw new StoreException("Игра не найдена в библиотеке");
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE library SET local_exe_path = ? WHERE user_id = ? AND product_id = ?")) {
                ps.setString(1, exePath == null ? "" : exePath.trim());
                ps.setLong(2, userId);
                ps.setLong(3, productId);
                ps.executeUpdate();
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public Map<Long, String> userExePaths(long userId) {
        Map<Long, String> map = new HashMap<>();
        try (Connection c = db.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT product_id, local_exe_path FROM library WHERE user_id = ?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String path = rs.getString("local_exe_path");
                    if (path != null && !path.isBlank()) map.put(rs.getLong("product_id"), path);
                }
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
        return map;
    }

    public String launchGame(long userId, long productId) {
        try (Connection c = db.getConnection()) {
            if (!library.owns(c, userId, productId))
                throw new StoreException("Эта игра не куплена на вашем аккаунте");
            if (!library.installedIds(c, userId).contains(productId))
                throw new StoreException("Сначала нажмите «Установить игру»");

            Product p = products.findById(c, productId).orElseThrow(() -> new StoreException("Игра не найдена"));
            String savedPath = userExePaths(userId).getOrDefault(productId, "");
            if (savedPath.isBlank()) savedPath = p.exePath == null ? "" : p.exePath;

            String cleaned = savedPath.trim().replace("\"", "");
            if (!cleaned.isBlank() && cleaned.matches("(?i)^(calc|notepad|mspaint|cmd)(\\.exe)?$")) {
                new ProcessBuilder(cleaned).start();
                return p.title;
            }

            File target = resolveValidFile(cleaned);
            if (target == null) {
                target = autoFindGameOnPc(p.title);
                if (target != null) setLocalExePath(userId, productId, target.getAbsolutePath());
            }
            if (target == null) {
                target = createDemoGameScreen(productId, p.title);
            }

            launchFile(target);
            return p.title;
        } catch (StoreException e) {
            throw e;
        } catch (Exception e) {
            throw new StoreException("Не удалось запустить игру: " + e.getMessage());
        }
    }

    private File resolveValidFile(String path) {
        if (path == null || path.isBlank()) return null;
        File f = new File(path.trim());
        return (f.exists() && f.isFile()) ? f : null;
    }

    private void launchFile(File target) throws Exception {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String name = target.getName().toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            if (name.endsWith(".exe") || name.endsWith(".bat") || name.endsWith(".cmd")) {
                ProcessBuilder pb = new ProcessBuilder(target.getAbsolutePath());
                if (target.getParentFile() != null) pb.directory(target.getParentFile());
                pb.start();
            } else {
                new ProcessBuilder("cmd", "/c", "start", "\"\"", target.getAbsolutePath()).start();
            }
        } else {
            Desktop.getDesktop().open(target);
        }
    }

    private File autoFindGameOnPc(String title) {
        String home = System.getProperty("user.home", "");
        String appData = System.getenv("APPDATA");
        String[] roots = {
            home + "\\Desktop",
            home + "\\OneDrive\\Desktop",
            appData != null ? appData + "\\Microsoft\\Windows\\Start Menu\\Programs" : "",
            "C:\\ProgramData\\Microsoft\\Windows\\Start Menu\\Programs",
            "C:\\Games",
            "D:\\Games",
            "C:\\Program Files (x86)\\Steam\\steamapps\\common",
            "C:\\Program Files\\Epic Games"
        };

        String clean = title.toLowerCase(Locale.ROOT).replaceAll("[^a-zа-я0-9 ]", " ").trim();
        List<String> words = new ArrayList<>();
        for (String w : clean.split("\\s+")) {
            if (w.length() >= 3 && !w.equals("arena") && !w.equals("edition")) words.add(w);
        }
        if (words.isEmpty()) return null;

        for (String r : roots) {
            if (r == null || r.isBlank()) continue;
            File found = scanDir(new File(r), words, 0);
            if (found != null) return found;
        }
        return null;
    }

    private File scanDir(File dir, List<String> words, int depth) {
        if (depth > 3 || !dir.exists() || !dir.isDirectory()) return null;
        File[] files = dir.listFiles();
        if (files == null) return null;
        for (File f : files) {
            if (f.isFile()) {
                String n = f.getName().toLowerCase(Locale.ROOT);
                if ((n.endsWith(".lnk") || n.endsWith(".exe") || n.endsWith(".url"))
                        && !n.contains("unins") && !n.contains("crash") && !n.contains("setup") && !n.contains("redist")) {
                    int hits = 0;
                    for (String w : words) {
                        if (n.contains(w)) hits++;
                    }
                    if (hits >= Math.min(2, words.size())) return f;
                }
            }
        }
        for (File f : files) {
            if (f.isDirectory()) {
                File sub = scanDir(f, words, depth + 1);
                if (sub != null) return sub;
            }
        }
        return null;
    }

    private File createDemoGameScreen(long productId, String title) throws Exception {
        Path html = Path.of(System.getProperty("java.io.tmpdir"), "nurstore_game_" + productId + ".html");
        String safe = title.replace("<", "&lt;").replace(">", "&gt;");
        String body = "<!DOCTYPE html><html lang='ru'><head><meta charset='UTF-8'><title>" + safe +
                "</title><style>body{margin:0;height:100vh;display:flex;align-items:center;justify-content:center;" +
                "background:#0f1722;color:#fff;font-family:sans-serif}.box{padding:36px 48px;border:1px solid #2a475e;" +
                "border-radius:12px;background:#1b2838;text-align:center}h1{color:#66c0f4;margin:10px 0}" +
                "button{margin-top:18px;padding:10px 22px;background:#5c7e10;color:#fff;border:0;border-radius:4px;" +
                "font-size:15px;cursor:pointer}</style></head><body><div class='box'><div>◉ NURSTORE LAUNCHER</div>" +
                "<h1>" + safe + "</h1><p>Игра успешно запущена (локальный .exe не найден, открыт игровой экран).</p>" +
                "<button onclick='window.close()'>Закрыть игру</button></div></body></html>";
        Files.writeString(html, body, StandardCharsets.UTF_8);
        return html.toFile();
    }

    public Set<Long> installedIds(long userId) {
        try (Connection c = db.getConnection()) { return library.installedIds(c, userId); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public List<Product> library(long userId) {
        try (Connection c = db.getConnection()) { return products.library(c, userId); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings("rawtypes")
    public List orderHistory(long userId) {
        try (Connection c = db.getConnection()) { return orders.history(c, userId); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings("rawtypes")
    public List notifications(long userId, boolean markRead) {
        try (Connection c = db.getConnection()) {
            List list = notifications.list(c, userId);
            if (markRead) notifications.markAllRead(c, userId);
            return list;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    // ---------- АДМИН-ПАНЕЛЬ ----------
    @SuppressWarnings({"rawtypes", "unchecked"})
    public List adminUsers(long adminId, String q) {
        requireAdmin(adminId);
        try (Connection c = db.getConnection()) {
            List out = new ArrayList();
            for (User u : users.search(c, q)) {
                Map m = new LinkedHashMap();
                m.put("id", u.id());
                m.put("username", u.username());
                m.put("firstName", u.firstName());
                m.put("lastName", u.lastName());
                m.put("email", u.email());
                m.put("balance", u.balance());
                m.put("role", u.role());
                m.put("banned", u.banned());
                m.put("gamesCount", products.library(c, u.id()).size());
                out.add(m);
            }
            return out;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void adminSetBanned(long adminId, long targetUserId, boolean banned) {
        requireAdmin(adminId);
        if (adminId == targetUserId) throw new StoreException("Нельзя заблокировать самого себя");
        try (Connection c = db.getConnection()) {
            User target = users.findById(c, targetUserId).orElseThrow(() -> new StoreException("Пользователь не найден"));
            if (target.isAdmin()) throw new StoreException("Нельзя заблокировать администратора");
            users.setBanned(c, targetUserId, banned);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void adminUpdateProduct(long adminId, long productId, long price, int discountPercent, String exePath, boolean featured) {
        requireAdmin(adminId);
        if (price < 0) throw new StoreException("Цена не может быть отрицательной");
        if (discountPercent < 0 || discountPercent > 95) throw new StoreException("Скидка должна быть от 0 до 95%");
        try (Connection c = db.getConnection()) {
            products.findById(c, productId).orElseThrow(() -> new StoreException("Игра не найдена"));
            products.updateAdminFields(c, productId, price, discountPercent, exePath, featured);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void adminAddProduct(long adminId, String title, String type, String genre, String developer,
                                String description, long price, int discountPercent, int releaseYear,
                                int ageRating, String imageUrl, String exePath, boolean featured) {
        requireAdmin(adminId);
        if (title == null || title.trim().length() < 2) throw new StoreException("Укажите название игры");
        if (genre == null || genre.isBlank()) genre = "Action";
        if (developer == null || developer.isBlank()) developer = "NurStore Studio";
        if (description == null || description.isBlank()) description = "Новая игра в каталоге NurStore.";
        if (imageUrl == null || imageUrl.isBlank())
            imageUrl = "https://images.unsplash.com/photo-1542751371-adc38448a05e?w=600&q=80";
        if (price < 0) throw new StoreException("Цена не может быть отрицательной");
        if (discountPercent < 0 || discountPercent > 95) throw new StoreException("Скидка от 0 до 95%");

        try (Connection c = db.getConnection()) {
            products.create(c, title.trim(), type == null || type.isBlank() ? "GAME" : type,
                    genre.trim(), developer.trim(), description.trim(), price, discountPercent,
                    releaseYear <= 0 ? 2026 : releaseYear, ageRating, imageUrl.trim(), exePath, featured);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void adminDeleteProduct(long adminId, long productId) {
        requireAdmin(adminId);
        try (Connection c = db.getConnection()) {
            products.delete(c, productId);
        } catch (SQLException e) {
            throw new StoreException("Нельзя удалить игру, по которой уже есть покупки у игроков");
        }
    }

    // ---------- СООБЩЕСТВО ----------
    @SuppressWarnings({"rawtypes", "unchecked"})
    public List searchPlayers(String q, Long currentUserId) {
        try (Connection c = db.getConnection()) {
            List res = new ArrayList();
            for (User u : users.search(c, q)) {
                if (u.banned()) continue;
                Map m = new LinkedHashMap();
                m.put("id", u.id());
                m.put("username", u.username());
                m.put("firstName", u.firstName());
                m.put("lastName", u.lastName());
                m.put("avatar", u.avatar());
                m.put("gamesCount", products.library(c, u.id()).size());
                m.put("relation", currentUserId == null ? "GUEST" : social.friendshipStatus(c, currentUserId, u.id()));
                res.add(m);
            }
            return res;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public Map playerProfile(long targetId, Long viewerId) {
        try (Connection c = db.getConnection()) {
            User u = users.findById(c, targetId).orElseThrow(() -> new StoreException("Игрок не найден"));
            Map m = new LinkedHashMap();
            m.put("id", u.id());
            m.put("username", u.username());
            m.put("firstName", u.firstName());
            m.put("lastName", u.lastName());
            m.put("bio", u.bio());
            m.put("avatar", u.avatar());
            m.put("isAdult", u.isAdult());
            m.put("role", u.role());
            m.put("banned", u.banned());
            if (viewerId != null && viewerId == targetId) {
                m.put("email", u.email());
                m.put("birthDate", u.birthDate());
            }
            m.put("relation", viewerId == null ? "GUEST" : social.friendshipStatus(c, viewerId, targetId));
            m.put("library", products.library(c, targetId));
            m.put("reviews", social.reviewsByUser(c, targetId));
            m.put("friends", social.friendsList(c, targetId));
            return m;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void sendFriendRequest(long meId, long targetId) {
        if (meId == targetId) throw new StoreException("Нельзя добавить самого себя в друзья");
        try (Connection c = db.getConnection()) {
            User me = users.findById(c, meId).orElseThrow();
            users.findById(c, targetId).orElseThrow(() -> new StoreException("Игрок не найден"));
            String status = social.friendshipStatus(c, meId, targetId);
            if ("FRIEND".equals(status)) throw new StoreException("Вы уже друзья");
            if ("OUTGOING".equals(status)) throw new StoreException("Запрос в друзья уже отправлен");
            if ("INCOMING".equals(status)) {
                social.acceptRequest(c, meId, targetId);
                notifications.add(c, targetId, "Игрок " + me.username() + " принял(а) вашу заявку в друзья.");
                return;
            }
            social.sendRequest(c, meId, targetId);
            notifications.add(c, targetId, "Новая заявка в друзья от игрока " + me.username() + ".");
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void acceptFriendRequest(long meId, long requesterId) {
        try (Connection c = db.getConnection()) {
            User me = users.findById(c, meId).orElseThrow();
            if (!social.acceptRequest(c, meId, requesterId))
                throw new StoreException("Входящая заявка не найдена");
            notifications.add(c, requesterId, "Игрок " + me.username() + " принял(а) вашу заявку в друзья!");
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void removeFriend(long meId, long otherId) {
        try (Connection c = db.getConnection()) {
            social.removeFriendship(c, meId, otherId);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings("rawtypes")
    public List friends(long userId) {
        try (Connection c = db.getConnection()) { return social.friendsList(c, userId); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public void writeReview(long userId, long productId, boolean recommended, String content) {
        if (content == null || content.trim().length() < 5)
            throw new StoreException("Текст отзыва должен содержать минимум 5 символов");
        try (Connection c = db.getConnection()) {
            if (!library.owns(c, userId, productId))
                throw new StoreException("Оставлять отзывы можно только на игры из вашей библиотеки");
            social.saveReview(c, userId, productId, recommended, content.trim());
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings("rawtypes")
    public List recentReviews() {
        try (Connection c = db.getConnection()) { return social.recentReviews(c); }
        catch (SQLException e) { throw new IllegalStateException(e); }
    }
    // ---------- ЛИЧНЫЙ ЧАТ МЕЖДУ ДРУЗЬЯМИ ----------
    @SuppressWarnings({"rawtypes", "unchecked"})
    public Map chatHistory(long meId, long friendId, long afterId) {
        if (meId == friendId) throw new StoreException("Нельзя открыть чат с самим собой");
        try (Connection c = db.getConnection()) {
            User friend = users.findById(c, friendId).orElseThrow(() -> new StoreException("Игрок не найден"));
            if (!"FRIEND".equals(social.friendshipStatus(c, meId, friendId))) {
                throw new StoreException("Переписка доступна только с игроками из списка друзей");
            }
            List messages = social.conversation(c, meId, friendId, afterId);
            social.markConversationRead(c, meId, friendId);

            Map res = new LinkedHashMap();
            Map partner = new LinkedHashMap();
            partner.put("id", friend.id());
            partner.put("username", friend.username());
            partner.put("firstName", friend.firstName());
            partner.put("lastName", friend.lastName());
            partner.put("avatar", friend.avatar());
            res.put("friend", partner);
            res.put("messages", messages);
            return res;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public Map sendChatMessage(long meId, long friendId, String text) {
        if (meId == friendId) throw new StoreException("Нельзя отправить сообщение самому себе");
        if (text == null || text.trim().isEmpty()) throw new StoreException("Введите текст сообщения");
        String cleaned = text.trim();
        if (cleaned.length() > 1000) throw new StoreException("Сообщение не должно превышать 1000 символов");
        try (Connection c = db.getConnection()) {
            users.findById(c, friendId).orElseThrow(() -> new StoreException("Получатель не найден"));
            if (!"FRIEND".equals(social.friendshipStatus(c, meId, friendId))) {
                throw new StoreException("Отправлять сообщения можно только друзьям");
            }
            long msgId = social.sendMessage(c, meId, friendId, cleaned);
            Map res = new LinkedHashMap();
            res.put("ok", true);
            res.put("id", msgId);
            return res;
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    public int unreadChatCount(long userId) {
        try (Connection c = db.getConnection()) {
            return social.totalUnreadMessages(c, userId);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }
}