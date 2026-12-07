package kz.store.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kz.store.model.Product;
import kz.store.model.User;

public class AiAssistantService {

    public static final String GEMINI_API_KEY = System.getenv().getOrDefault(
            "GEMINI_API_KEY",
            "AQ.Ab8RN6LYM_b4NFfM4PYrPoYKxzjyqp7q1eeqDRdKrjWCTiji8w"
    );

    private final StoreService store;
    private final HttpClient http;
    private volatile String lastCloudError = "";

    public AiAssistantService(StoreService store) {
        this.store = store;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public boolean isCloudEnabled() {
        return GEMINI_API_KEY != null && !GEMINI_API_KEY.isBlank();
    }

    public String ask(Long userId, String rawMessage) {
        if (rawMessage == null || rawMessage.isBlank()) {
            throw new StoreException("Введите сообщение для ИИ-помощника");
        }
        String message = rawMessage.trim();
        if (message.length() > 1000) {
            message = message.substring(0, 1000);
        }

        User user = userId != null ? store.getUser(userId) : null;
        boolean adult = user == null || user.isAdult();
        List<Product> catalog = store.search(null, null, null, null, adult);
        Set<Long> ownedIds = user != null
                ? store.library(user.id()).stream().map(p -> p.id).collect(Collectors.toSet())
                : Set.of();

        if (isCloudEnabled()) {
            String cloudReply = askGemini(user, catalog, ownedIds, message);
            if (cloudReply != null && !cloudReply.isBlank()) {
                return cloudReply;
            }
        }

        String localReply = askLocalAssistant(user, catalog, ownedIds, message);
        if (isCloudEnabled() && !lastCloudError.isBlank()) {
            return localReply + "\n\n[Локальный режим — ошибка облачного API: " + lastCloudError + "]";
        }
        return localReply;
    }

    private String askGemini(User user, List<Product> catalog, Set<Long> ownedIds, String userMessage) {
        String key = GEMINI_API_KEY.trim();
        String prompt = buildSystemContext(user, catalog, ownedIds) + "\n\nВопрос пользователя: " + userMessage;
        String body = "{\"contents\":[{\"role\":\"user\",\"parts\":[{\"text\":\"" + escapeJson(prompt) + "\"}]}]}";

        String[] models = {
                "gemini-3.5-flash-lite",
                "gemini-3-flash"
        };

        for (String model : models) {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + model + ":generateContent";
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                        .header("Content-Type", "application/json; charset=utf-8")
                        .header("x-goog-api-key", key)
                        .timeout(Duration.ofSeconds(20))
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();

                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    String text = extractGeminiText(resp.body());
                    if (text != null && !text.isBlank()) {
                        lastCloudError = "";
                        return text;
                    }
                } else {
                    lastCloudError = "HTTP " + resp.statusCode();
                    System.err.println("[NurAI Error] " + model + " -> HTTP " + resp.statusCode() + ": " + resp.body());
                }
            } catch (Exception e) {
                lastCloudError = e.getClass().getSimpleName() + ": " + e.getMessage();
                System.err.println("[NurAI Exception] " + lastCloudError);
            }
        }
        return null;
    }

    private String buildSystemContext(User user, List<Product> catalog, Set<Long> ownedIds) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ты — NurAI, умный игровой ИИ-помощник цифровой платформы NurStore (Казахстан, валюта тенге ₸). ");
        sb.append("Отвечай на ЛЮБЫЕ вопросы пользователя (как по NurStore и играм, так и на общие темы) кратко, понятно и дружелюбно на языке вопроса.\n");
        sb.append("Справка по функциям NurStore:\n");
        sb.append("- Текущий ценовой режим магазина: ").append(store.pricing().name())
                .append(" (BLACK_FRIDAY — максимальные скидки до 80%, SALE — сезонная распродажа, REGULAR — обычные цены).\n");
        sb.append("- Вход в аккаунт: кнопка «Войти» в правом верхнем углу (по логину и паролю, например тестовый nurdeus / nurdeus123, или мгновенный вход по QR-коду через Telegram-бота @nurstore_auth_bot).\n");
        sb.append("- Регистрация: кнопка «Регистрация» в шапке сайта (имя, фамилия, логин, email, дата рождения для проверки 18+ и пароль).\n");
        sb.append("- Пополнение и оплата: кошелёк NurStore (пополняется кнопкой «Пополнить кошелёк» или кликом по балансу) либо банковская карта.\n");
        sb.append("- Библиотека, чеки и возврат: во вкладке «Библиотека» можно скачать PDF-чек каждой покупки, оформить возврат в течение ")
                .append(StoreService.REFUND_DAYS).append(" дней, установить игру и запустить её через .exe файл (настройка пути через кнопку ⚙).\n");
        sb.append("- Сообщество: поиск игроков, добавление в друзья, личный чат в реальном времени и лента отзывов.\n");

        if (user != null) {
            sb.append("Текущий пользователь: ").append(user.username())
                    .append(", баланс: ").append(user.balance()).append(" ₸, ")
                    .append(user.isAdult() ? "доступен контент 18+." : "режим 18- (игры 18+ скрыты).").append("\n");
        } else {
            sb.append("Текущий пользователь: гость (не авторизован).\n");
        }

        sb.append("Каталог игр NurStore:\n");
        for (Product p : catalog) {
            long finalPrice = store.pricing().finalPrice(p);
            int disc = store.pricing().effectiveDiscount(p);
            sb.append("- ").append(p.title)
                    .append(" | Жанр: ").append(p.genre)
                    .append(" | Цена: ").append(finalPrice == 0 ? "Бесплатно" : finalPrice + " ₸")
                    .append(disc > 0 ? " (скидка -" + disc + "%)" : "")
                    .append(" | Рейтинг: ").append(p.ageRating).append("+")
                    .append(ownedIds.contains(p.id) ? " [УЖЕ КУПЛЕНА]" : "")
                    .append("\n");
        }
        return sb.toString();
    }

    private String askLocalAssistant(User user, List<Product> catalog, Set<Long> ownedIds, String message) {
        String q = message.toLowerCase(Locale.ROOT);

        if ((q.contains("черн") || q.contains("чёрн")) && q.contains("пятниц") || q.contains("black friday")) {
            return "«Чёрная пятница» (Black Friday) — это специальный акционный режим ценообразования в NurStore (сейчас активен: "
                    + store.pricing().name() + "), при котором на игры действуют повышенные скидки до 70–80%.";
        }

        if (q.contains("войти") || q.contains("зайти") || q.contains("вход") || q.contains("аккаунт") || q.contains("логин") || q.contains("парол")) {
            return "Войти в аккаунт NurStore можно двумя способами:\n" +
                    "1. Нажмите кнопку «Войти» в правом верхнем углу и введите логин и пароль (например, nurdeus / nurdeus123).\n" +
                    "2. В этом же окне отсканируйте QR-код камерой телефона через @nurstore_auth_bot (если Telegram заранее привязан в «Моём профиле»).";
        }
        if (q.contains("регистр") || q.contains("создать аккаунт") || q.contains("зарегистр")) {
            return "Нажмите кнопку «Регистрация» в правом верхнем углу сайта, заполните имя, логин, email, дату рождения (от неё зависит доступ к играм 18+) и пароль.";
        }

        Integer targetRating = extractAgeRating(q);
        if (targetRating != null || q.contains("рейтинг") || q.contains("возраст") || q.contains("взросл")) {
            int rating = targetRating != null ? targetRating : 18;
            if (rating >= 18 && user != null && !user.isAdult()) {
                return "Для вашего аккаунта включён режим 18-, поэтому игры с рейтингом 18+ скрыты в каталоге NurStore.";
            }
            List<Product> byRating = catalog.stream().filter(p -> p.ageRating == rating).collect(Collectors.toList());
            if (byRating.isEmpty()) {
                return "В каталоге NurStore сейчас нет игр с возрастным рейтингом " + rating + "+.";
            }
            return formatRecommendations("Игры в NurStore с рейтингом " + rating + "+ (" + byRating.size() + " шт.):", byRating, ownedIds);
        }

        if (q.contains("telegram") || q.contains("телеграм") || q.contains("тг") || q.contains("qr") || q.contains("кьюар")) {
            return "Чтобы войти по QR-коду:\n" +
                    "1. Войдите в аккаунт и откройте «Мой профиль» → «Привязать Telegram».\n" +
                    "2. Отсканируйте QR-код и нажмите Start в @nurstore_auth_bot.\n" +
                    "3. После этого в окне «Войти» можно входить в один скан без пароля.";
        }

        if (q.contains("возврат") || q.contains("чек") || q.contains("pdf")) {
            return "PDF-чек каждой покупки доступен во вкладке «Библиотека» в таблице истории заказов (кнопка PDF). Там же можно оформить возврат в течение " + StoreService.REFUND_DAYS + " дней.";
        }
        if (q.contains("пополн") || q.contains("баланс") || q.contains("кошел")) {
            String balInfo = user != null ? "Ваш текущий баланс: " + user.balance() + " ₸.\n" : "";
            return balInfo + "Пополнить кошелёк NurStore можно кнопкой «Пополнить кошелёк» на главной странице или нажав на сумму баланса в шапке сайта.";
        }
        if (q.contains("запуст") || q.contains("exe") || q.contains("установ")) {
            return "Откройте «Библиотеку», нажмите «Установить игру», затем «Запустить». Через кнопку ⚙ на карточке игры можно задать путь к .exe файлу (например, calc.exe или notepad.exe).";
        }
        if (q.contains("друг") || q.contains("друз") || q.contains("чат") || q.contains("сообщ")) {
            return "Перейдите во вкладку «Сообщество» → «Игроки», отправьте заявку в друзья, а после принятия откройте личный чат кнопкой «Чат».";
        }

        if (q.contains("бесплат") || q.contains("free") || q.contains("даром")) {
            List<Product> freeGames = catalog.stream().filter(p -> store.pricing().finalPrice(p) == 0).collect(Collectors.toList());
            return freeGames.isEmpty() ? "Сейчас бесплатных игр в каталоге нет." : formatRecommendations("Бесплатные игры в NurStore:", freeGames, ownedIds);
        }

        List<Product> available = catalog.stream().filter(p -> !ownedIds.contains(p.id)).collect(Collectors.toList());
        if (available.isEmpty()) available = new ArrayList<>(catalog);

        Long maxBudget = extractBudget(q);
        if (maxBudget == null && (q.contains("мой бюджет") || q.contains("по баланс") || q.contains("хватит")) && user != null) {
            maxBudget = user.balance();
        }
        if (maxBudget != null) {
            final long limit = maxBudget;
            List<Product> inBudget = available.stream()
                    .filter(p -> store.pricing().finalPrice(p) <= limit)
                    .sorted(Comparator.comparingInt((Product p) -> store.pricing().effectiveDiscount(p)).reversed())
                    .limit(5).collect(Collectors.toList());
            return inBudget.isEmpty()
                    ? "В пределах " + limit + " ₸ подходящих некупленных игр пока нет."
                    : formatRecommendations("Подборка игр в пределах " + limit + " ₸:", inBudget, ownedIds);
        }

        if (q.contains("скидк") || q.contains("акци") || q.contains("дешев") || q.contains("выгод")) {
            List<Product> discounted = available.stream()
                    .filter(p -> store.pricing().effectiveDiscount(p) > 0)
                    .sorted(Comparator.comparingInt((Product p) -> store.pricing().effectiveDiscount(p)).reversed())
                    .limit(5).collect(Collectors.toList());
            if (!discounted.isEmpty()) return formatRecommendations("Сейчас действуют максимальные скидки на эти игры:", discounted, ownedIds);
        }

        List<Product> matched = catalog.stream()
                .filter(p -> q.contains(p.genre.toLowerCase(Locale.ROOT))
                        || q.contains(p.title.toLowerCase(Locale.ROOT))
                        || (q.contains("шутер") && p.genre.toLowerCase(Locale.ROOT).contains("шутер"))
                        || ((q.contains("рпг") || q.contains("rpg")) && p.genre.toLowerCase(Locale.ROOT).contains("rpg"))
                        || ((q.contains("гонк") || q.contains("авто")) && p.genre.toLowerCase(Locale.ROOT).contains("гонк"))
                        || (q.contains("спорт") && p.genre.toLowerCase(Locale.ROOT).contains("спорт"))
                        || (q.contains("инди") && p.genre.toLowerCase(Locale.ROOT).contains("инди"))
                        || (q.contains("программ") && p.genre.toLowerCase(Locale.ROOT).contains("программ")))
                .limit(5).collect(Collectors.toList());
        if (!matched.isEmpty()) return formatRecommendations("Вот что нашёл в каталоге по вашему запросу:", matched, ownedIds);

        List<Product> top = available.stream()
                .sorted(Comparator.comparingInt((Product p) -> store.pricing().effectiveDiscount(p)).reversed())
                .limit(3).collect(Collectors.toList());
        String greet = user != null ? "Привет, " + user.username() + "! " : "Привет! ";
        return greet + formatRecommendations("Рекомендую обратить внимание на эти игры из NurStore:", top, ownedIds);
    }

    private String formatRecommendations(String header, List<Product> list, Set<Long> ownedIds) {
        StringBuilder sb = new StringBuilder(header).append("\n");
        for (Product p : list) {
            long fp = store.pricing().finalPrice(p);
            int d = store.pricing().effectiveDiscount(p);
            sb.append("• ").append(p.title)
                    .append(" (").append(p.genre).append(", ").append(p.ageRating).append("+) — ")
                    .append(fp == 0 ? "Бесплатно" : fp + " ₸")
                    .append(d > 0 ? " [-" + d + "%]" : "")
                    .append(ownedIds.contains(p.id) ? " [В библиотеке]" : "")
                    .append("\n");
        }
        return sb.toString().trim();
    }

    private Integer extractAgeRating(String text) {
        Matcher m = Pattern.compile("\\b(0|6|12|16|18)\\s*\\+").matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    private Long extractBudget(String text) {
        Matcher m = Pattern.compile("(?:до|за|бюджет|меньше|дешевле)\\s*(\\d{3,7})").matcher(text);
        return m.find() ? Long.parseLong(m.group(1)) : null;
    }

    private static String escapeJson(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    private static String extractGeminiText(String json) {
        String lastText = null;
        int searchFrom = 0;
        while (true) {
            int keyIdx = json.indexOf("\"text\"", searchFrom);
            if (keyIdx < 0) break;
            int colonIdx = json.indexOf(':', keyIdx + 6);
            if (colonIdx < 0) break;
            int startQuote = json.indexOf('"', colonIdx + 1);
            if (startQuote < 0) break;

            StringBuilder out = new StringBuilder();
            boolean esc = false;
            int endQuote = startQuote + 1;
            for (; endQuote < json.length(); endQuote++) {
                char c = json.charAt(endQuote);
                if (esc) {
                    switch (c) {
                        case 'n' -> out.append('\n');
                        case 'r' -> out.append('\r');
                        case 't' -> out.append('\t');
                        case '"' -> out.append('"');
                        case '\\' -> out.append('\\');
                        case 'u' -> {
                            if (endQuote + 4 < json.length()) {
                                String hex = json.substring(endQuote + 1, endQuote + 5);
                                out.append((char) Integer.parseInt(hex, 16));
                                endQuote += 4;
                            }
                        }
                        default -> out.append(c);
                    }
                    esc = false;
                } else if (c == '\\') {
                    esc = true;
                } else if (c == '"') {
                    break;
                } else {
                    out.append(c);
                }
            }
            lastText = out.toString().trim();
            searchFrom = endQuote + 1;
        }
        return lastText;
    }
}