package kz.store.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Executors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import kz.store.model.*;
import kz.store.service.StoreException;
import kz.store.service.StoreService;
import kz.store.service.TelegramBotService;
import kz.store.util.Json;

/** HTTP-сервер на JDK (com.sun.net.httpserver): REST API + статические файлы. */
public class WebServer {
    private TelegramBotService tg;
    private kz.store.service.AiAssistantService ai;

    public void setAiAssistant(kz.store.service.AiAssistantService ai) {
        this.ai = ai;
    }
    private final StoreService store;
    private final HttpServer server;

    public WebServer(StoreService store, int port) throws IOException {
        this.store = store;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", this::api);
        server.createContext("/", this::statics);
        server.setExecutor(Executors.newCachedThreadPool());
    }

    public void setTelegramBot(TelegramBotService tg) {
        this.tg = tg;
    }

    public void start() { server.start(); }
    public void stop() { server.stop(0); }

    private boolean allowAdult(Long uid) {
        if (uid == null) return true;
        return store.getUser(uid).isAdult();
    }

    // ---------- API ----------
    private void api(HttpExchange ex) {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            Map<String, String> params = parse(ex.getRequestURI().getRawQuery());
            if (method.equals("POST")) {
                params.putAll(parse(new String(ex.getRequestBody().readNBytes(3_145_728), StandardCharsets.UTF_8)));
            }
            Long uid = sessionUser(ex);

            // Скачивание PDF-чека
            if (method.equals("GET") && path.matches("/api/receipt/\\d+")) {
                long orderId = Long.parseLong(path.substring(13));
                byte[] pdf = store.generateReceiptPdf(need(uid), orderId);
                ex.getResponseHeaders().set("Content-Type", "application/pdf");
                ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"nurstore-receipt-" + orderId + ".pdf\"");
                ex.sendResponseHeaders(200, pdf.length);
                try (var out = ex.getResponseBody()) {
                    out.write(pdf);
                }
                return;
            }

            boolean adult = allowAdult(uid);
            Object result;
            switch (method + " " + path) {
                case "GET /api/games" -> {
                    Long max = params.get("maxPrice") == null || params.get("maxPrice").isBlank() ? null : Long.parseLong(params.get("maxPrice"));
                    List<Object> list = new ArrayList<>();
                    for (Product p : store.search(params.get("q"), params.get("genre"), null, params.get("sort"), adult)) {
                        Map<String, Object> m = productJson(p);
                        if (max == null || (long) m.get("finalPrice") <= max) list.add(m);
                    }
                    result = list;
                }
                case "GET /api/genres" -> result = store.genres();
                case "POST /api/register" -> {
                    long id = store.register(
                            params.get("username"),
                            params.get("firstName"),
                            params.get("lastName"),
                            params.get("email"),
                            (int) num(params, "day"),
                            (int) num(params, "month"),
                            (int) num(params, "year"),
                            params.get("password"),
                            params.get("confirmPassword")
                    );
                    startSession(ex, id);
                    result = me(id);
                }
                case "POST /api/login" -> {
                    long id = store.login(params.get("username"), params.get("password"));
                    startSession(ex, id);
                    result = me(id);
                }
                case "POST /api/logout" -> {
                    ex.getResponseHeaders().add("Set-Cookie", "sid=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
                    result = Map.of("ok", true);
                }
                case "POST /api/ai/chat" -> {
                    if (ai == null) throw new StoreException("ИИ-помощник не инициализирован");
                    String reply = ai.ask(uid, params.get("message"));
                    result = Map.of("reply", reply, "mode", ai.isCloudEnabled() ? "GEMINI" : "SMART");
                }
                // ---------- TELEGRAM & QR АВТОРИЗАЦИЯ ----------
                case "POST /api/auth/qr/create" -> {
                    if (tg == null) throw new StoreException("Telegram-бот не запущен");
                    String token = tg.createLoginSession();
                    String url = "https://t.me/" + tg.getBotUsername() + "?start=login_" + token;
                    result = Map.of("token", token, "bot", tg.getBotUsername(), "url", url);
                }
                case "GET /api/auth/qr/status" -> {
                    if (tg == null) throw new StoreException("Telegram-бот не запущен");
                    String token = params.getOrDefault("token", "");
                    String status = tg.checkSessionStatus(token);
                    if ("CONFIRMED".equals(status)) {
                        Long confirmedUid = tg.consumeConfirmedLogin(token);
                        if (confirmedUid != null) {
                            startSession(ex, confirmedUid);
                            result = Map.of("status", "CONFIRMED", "username", tg.getUsernameById(confirmedUid));
                        } else {
                            result = Map.of("status", "EXPIRED");
                        }
                    } else {
                        result = Map.of("status", status);
                    }
                }
                case "GET /api/telegram/status" -> {
                    boolean linked = uid != null && tg != null && tg.isLinked(uid);
                    result = Map.of("linked", linked, "bot", tg != null ? tg.getBotUsername() : "");
                }
                case "POST /api/telegram/link" -> {
                    long meId = need(uid);
                    if (tg == null) throw new StoreException("Telegram-бот не запущен");
                    String token = tg.createLinkSession(meId);
                    String url = "https://t.me/" + tg.getBotUsername() + "?start=link_" + token;
                    result = Map.of("token", token, "bot", tg.getBotUsername(), "url", url);
                }
                case "POST /api/telegram/unlink" -> {
                    long meId = need(uid);
                    if (tg != null) tg.unlink(meId);
                    result = Map.of("ok", true);
                }
                // ------------------------------------------------
                case "GET /api/me" -> result = uid == null ? Map.of("user", false, "pricing", store.pricing().name()) : me(uid);
                case "POST /api/profile/update" -> {
                    long meId = need(uid);
                    store.updateProfile(meId, params.get("firstName"), params.get("lastName"), params.get("bio"), params.get("avatar"));
                    result = me(meId);
                }
                case "POST /api/topup" -> {
                    long meId = need(uid);
                    store.topUp(meId, num(params, "amount"), params.get("card"), params.get("expiry"), params.get("cvv"));
                    result = me(meId);
                }
                case "POST /api/buy" -> {
                    long meId = need(uid);
                    long productId = num(params, "productId");
                    store.buy(meId, productId, params.getOrDefault("method", "wallet"), params.get("card"));
                    if (tg != null) {
                        Product p = store.getProduct(productId, true);
                        tg.notifyUser(meId, "🛒 Покупка в NurStore оформлена: " + p.title + "\nPDF-чек доступен в разделе «Библиотека».");
                    }
                    result = me(meId);
                }
                case "POST /api/refund" -> {
                    store.refund(need(uid), num(params, "orderId"));
                    result = me(uid);
                }
                case "POST /api/install" -> {
                    long meId = need(uid);
                    store.toggleInstall(meId, num(params, "productId"), "1".equals(params.get("installed")));
                    result = Map.of("ok", true);
                }
                case "POST /api/library/path" -> {
                    long meId = need(uid);
                    store.setLocalExePath(meId, num(params, "productId"), params.get("exePath"));
                    result = Map.of("ok", true);
                }
                case "POST /api/launch" -> {
                    long meId = need(uid);
                    String launchedTitle = store.launchGame(meId, num(params, "productId"));
                    result = Map.of("ok", true, "title", launchedTitle);
                }
                case "GET /api/library" -> {
                    long meId = need(uid);
                    Set<Long> installed = store.installedIds(meId);
                    Map<Long, String> paths = store.userExePaths(meId);
                    List<Object> lib = new ArrayList<>();
                    for (Product p : store.library(meId)) {
                        Map<String, Object> pj = productJson(p);
                        pj.put("installed", installed.contains(p.id));
                        String effectivePath = paths.getOrDefault(p.id, p.exePath);
                        pj.put("localExePath", effectivePath == null ? "" : effectivePath);
                        lib.add(pj);
                    }
                    result = Map.of("games", lib, "orders", store.orderHistory(meId), "refundDays", StoreService.REFUND_DAYS);
                }
                case "GET /api/notifications" -> result = store.notifications(need(uid), "1".equals(params.get("read")));
                case "GET /api/players" -> result = store.searchPlayers(params.get("q"), uid);
                case "GET /api/friends" -> result = store.friends(need(uid));
                case "POST /api/friends/request" -> {
                    long meId = need(uid);
                    long targetId = num(params, "targetId");
                    store.sendFriendRequest(meId, targetId);
                    if (tg != null) {
                        tg.notifyUser(targetId, "👋 Игрок " + tg.getUsernameById(meId) + " отправил вам заявку в друзья в NurStore!");
                    }
                    result = Map.of("ok", true);
                }
                case "POST /api/friends/accept" -> {
                    store.acceptFriendRequest(need(uid), num(params, "requesterId"));
                    result = Map.of("ok", true);
                }
                case "POST /api/friends/remove" -> {
                    store.removeFriend(need(uid), num(params, "targetId"));
                    result = Map.of("ok", true);
                }
                // ---------- ЛИЧНЫЙ ЧАТ ----------
                case "GET /api/chat" -> {
                    long meId = need(uid);
                    long friendId = num(params, "friendId");
                    long afterId = (params.get("afterId") == null || params.get("afterId").isBlank()) ? 0L : Long.parseLong(params.get("afterId"));
                    result = store.chatHistory(meId, friendId, afterId);
                }
                case "POST /api/chat/send" -> {
                    long meId = need(uid);
                    long friendId = num(params, "friendId");
                    String content = params.get("content");
                    result = store.sendChatMessage(meId, friendId, content);
                    if (tg != null && content != null && !content.isBlank()) {
                        tg.notifyUser(friendId, "💬 Сообщение от " + tg.getUsernameById(meId) + " в NurStore:\n" + content.trim());
                    }
                }
                case "GET /api/reviews" -> result = store.recentReviews();
                case "POST /api/reviews" -> {
                    store.writeReview(need(uid), num(params, "productId"), "1".equals(params.get("recommended")), params.get("content"));
                    result = Map.of("ok", true);
                }
                // ---------- АДМИН API ----------
                case "GET /api/admin/users" -> result = store.adminUsers(need(uid), params.get("q"));
                case "POST /api/admin/ban" -> {
                    store.adminSetBanned(need(uid), num(params, "userId"), "1".equals(params.get("banned")));
                    result = Map.of("ok", true);
                }
                case "POST /api/admin/product/update" -> {
                    store.adminUpdateProduct(
                            need(uid),
                            num(params, "productId"),
                            num(params, "price"),
                            (int) num(params, "discount"),
                            params.get("exePath"),
                            "1".equals(params.get("featured"))
                    );
                    result = Map.of("ok", true);
                }
                case "POST /api/admin/product/add" -> {
                    store.adminAddProduct(
                            need(uid),
                            params.get("title"),
                            params.get("type"),
                            params.get("genre"),
                            params.get("developer"),
                            params.get("description"),
                            num(params, "price"),
                            (int) num(params, "discount"),
                            (int) num(params, "year"),
                            (int) num(params, "ageRating"),
                            params.get("imageUrl"),
                            params.get("exePath"),
                            "1".equals(params.get("featured"))
                    );
                    result = Map.of("ok", true);
                }
                case "POST /api/admin/product/delete" -> {
                    store.adminDeleteProduct(need(uid), num(params, "productId"));
                    result = Map.of("ok", true);
                }
                default -> {
                    if (method.equals("GET") && path.matches("/api/games/\\d+")) {
                        result = productJson(store.getProduct(Long.parseLong(path.substring(11)), adult));
                    } else if (method.equals("GET") && path.matches("/api/players/\\d+")) {
                        long targetId = Long.parseLong(path.substring(13));
                        Map<String, Object> prof = store.playerProfile(targetId, uid);
                        @SuppressWarnings("unchecked")
                        List<Product> rawLib = (List<Product>) prof.get("library");
                        List<Object> jsonLib = new ArrayList<>();
                        for (Product p : rawLib) jsonLib.add(productJson(p));
                        prof.put("library", jsonLib);
                        result = prof;
                    } else {
                        send(ex, 404, "application/json", Json.write(Map.of("error", "Не найдено")).getBytes(StandardCharsets.UTF_8));
                        return;
                    }
                }
            }
            send(ex, 200, "application/json", Json.write(result).getBytes(StandardCharsets.UTF_8));
        } catch (StoreException | NumberFormatException e) {
            String msg = e instanceof NumberFormatException ? "Проверьте правильность числовых полей" : e.getMessage();
            int code = "Требуется вход в аккаунт".equals(msg) ? 401 : 400;
            try {
                send(ex, code, "application/json", Json.write(Map.of("error", msg)).getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {}
        } catch (IOException ignored) {
        } catch (Exception e) {
            e.printStackTrace();
            try {
                send(ex, 500, "application/json", Json.write(Map.of("error", "Внутренняя ошибка сервера")).getBytes(StandardCharsets.UTF_8));
            } catch (IOException ignored) {}
        }
    }

    private long countUnread(long id) {
        long count = 0;
        for (Object item : store.notifications(id, false)) {
            if (item instanceof Map<?, ?> map && Boolean.FALSE.equals(map.get("read"))) {
                count++;
            }
        }
        return count;
    }

    private Map<String, Object> me(long id) {
        User u = store.getUser(id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("user", true);
        m.put("id", u.id());
        m.put("username", u.username());
        m.put("firstName", u.firstName());
        m.put("lastName", u.lastName());
        m.put("email", u.email());
        m.put("birthDate", u.birthDate());
        m.put("bio", u.bio());
        m.put("avatar", u.avatar());
        m.put("isAdult", u.isAdult());
        m.put("isAdmin", u.isAdmin());
        m.put("role", u.role());
        m.put("balance", u.balance());
        m.put("unread", countUnread(id));
        m.put("unreadChat", store.unreadChatCount(id));
        m.put("pricing", store.pricing().name());
        return m;
    }

    private Map<String, Object> productJson(Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.id);
        m.put("title", p.title);
        m.put("type", p.type());
        m.put("typeLabel", p.typeLabel());
        m.put("genre", p.genre);
        m.put("developer", p.developer);
        m.put("description", p.description);
        m.put("price", p.price);
        m.put("discount", store.pricing().effectiveDiscount(p));
        m.put("rawDiscount", p.discountPercent);
        m.put("finalPrice", store.pricing().finalPrice(p));
        m.put("year", p.releaseYear);
        m.put("ageRating", p.ageRating);
        m.put("imageUrl", p.imageUrl);
        m.put("exePath", p.exePath == null ? "" : p.exePath);
        m.put("color1", p.color1);
        m.put("color2", p.color2);
        m.put("featured", p.featured);
        return m;
    }

    // ---------- вспомогательное ----------
    private long need(Long uid) {
        if (uid == null) throw new StoreException("Требуется вход в аккаунт");
        return uid;
    }

    private long num(Map<String, String> p, String key) {
        String v = p.get(key);
        if (v == null || v.isBlank()) throw new StoreException("Не указано поле: " + key);
        return Long.parseLong(v.trim());
    }

    private String sign(long userId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec("NurStore_Local_Session_Key_2026".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(String.valueOf(userId).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Long sessionUser(HttpExchange ex) {
        String sid = cookie(ex, "sid");
        if (sid == null) return null;
        String[] parts = sid.split("\\.", 2);
        if (parts.length != 2) return null;
        try {
            long uid = Long.parseLong(parts[0]);
            if (!sign(uid).equals(parts[1])) return null;
            store.getUser(uid);
            return uid;
        } catch (Exception e) {
            return null;
        }
    }

    private void startSession(HttpExchange ex, long userId) {
        String sid = userId + "." + sign(userId);
        ex.getResponseHeaders().add("Set-Cookie", "sid=" + sid + "; Path=/; HttpOnly; SameSite=Lax");
    }

    private String cookie(HttpExchange ex, String name) {
        String h = ex.getRequestHeaders().getFirst("Cookie");
        if (h == null) return null;
        for (String part : h.split(";")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) return kv[1];
        }
        return null;
    }

    private Map<String, String> parse(String raw) {
        Map<String, String> m = new HashMap<>();
        if (raw == null || raw.isEmpty()) return m;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            m.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return m;
    }

    // ---------- статика ----------
    private void statics(HttpExchange ex) {
        try {
            String path = ex.getRequestURI().getPath();
            String name = path.equals("/") ? "index.html" : path.substring(1);
            if (!name.matches("[A-Za-z0-9_-]+\\.(html|css|js)")) {
                send(ex, 404, "text/plain", "404".getBytes(StandardCharsets.UTF_8));
                return;
            }
            try (InputStream in = WebServer.class.getResourceAsStream("/static/" + name)) {
                if (in == null) {
                    send(ex, 404, "text/plain", "404".getBytes(StandardCharsets.UTF_8));
                    return;
                }
                ex.getResponseHeaders().set("Cache-Control", "no-store, no-cache, must-revalidate");
                String type = name.endsWith(".css") ? "text/css" : name.endsWith(".js") ? "application/javascript" : "text/html";
                send(ex, 200, type + "; charset=utf-8", in.readAllBytes());
            }
        } catch (IOException ignored) {
        }
    }

    private void send(HttpExchange ex, int code, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type.contains("json") ? "application/json; charset=utf-8" : type);
        ex.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        ex.sendResponseHeaders(code, body.length);
        try (var out = ex.getResponseBody()) {
            out.write(body);
        }
    }
}