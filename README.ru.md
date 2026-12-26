# NurStore — магазин игр в стиле Steam (Java)

Курсовой проект по паттернам проектирования. Backend — чистая Java 17 (`com.sun.net.httpserver`) + SQLite (JDBC), frontend — HTML/CSS/JS без фреймворков.

## Запуск
Требуется: JDK 17+ и Maven 3.8+.

    mvn test          # 10 unit/integration-тестов (JUnit 5)
    mvn compile exec:java

Откройте http://localhost:8080 — демо-аккаунт: **nurdeus / nurdeus123** (на кошельке 50 000 ₸).

Переменные окружения (необязательно): `DB_URL` (по умолчанию `jdbc:sqlite:nurstore.db`), `PORT` (8080),
`PRICING_MODE` = `BLACK_FRIDAY` (по умолчанию) | `SALE` | `REGULAR`..

База создаётся автоматически из `src/main/resources/db/schema.sql` и `seed.sql` при первом запуске.

## Возможности
Поиск и фильтры (жанр, цена, сортировка) · карточка игры · регистрация и вход · покупка с кошелька или картой ·
возврат в течение 14 дней · библиотека · история заказов · уведомления (колокольчик) · пополнение кошелька.
Тестовая карта: любые 16 цифр; номер, оканчивающийся на `0000`, банк отклоняет.

## Паттерны проектирования
| # | Паттерн | Категория | Классы |
|---|---------|-----------|--------|
| 1 | Factory Method | Порождающий | `factory/ProductCreator`, `ProductFactory` → `Game`, `Dlc`, `Software` |
| 2 | Singleton | Порождающий | `db/Database` |
| 3 | Adapter | Структурный | `payment/PaymentGateway`, `CardPaymentAdapter` (адаптирует `LegacyCardApi`), `WalletPaymentGateway` |
| 4 | Observer | Поведенческий | `observer/OrderEventBus`, `LibraryListener`, `NotificationListener` |
| 5 | Strategy | Поведенческий | `pricing/PricingStrategy` → `RegularPricing`, `SalePricing`, `BlackFridayPricing` |

Слой данных: Repository (`repository/*`, только `PreparedStatement`), покупка и возврат выполняются в одной транзакции
(оплата + заказ + библиотека + уведомление — всё или ничего). Пароли — PBKDF2-HMAC-SHA256 с солью.

## Таблицы БД
`users`, `products`, `orders`, `library`, `notifications`.

## Структура
    src/main/java/kz/store/{db,model,factory,pricing,payment,observer,repository,service,web,util}
    src/main/resources/{db/schema.sql, db/seed.sql, static/index.html|style.css|app.js}
    src/test/java/kz/store/PatternsTest.java.
    
