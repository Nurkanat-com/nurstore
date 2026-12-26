<div align="center">

# NurStore

**Магазин игр в стиле Steam на чистой Java 17, в котором вместе работают шесть паттернов проектирования**

![Java 17](https://img.shields.io/badge/Java-17-2a475e?style=flat-square&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-2a475e?style=flat-square&logo=apachemaven&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-3-2a475e?style=flat-square&logo=sqlite&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit-5-2a475e?style=flat-square&logo=junit5&logoColor=white)

[English](README.md) · Русский

[Видео](https://youtu.be/FEJ-sXJyeX8) ·
[Презентация](docs/NurStore-presentation.pptx) ·
[Запуск](#запуск) ·
[Паттерны](#паттерны-проектирования) ·
[Структура](#структура-проекта) ·
[Команда](#команда)

<img src="docs/images/ru/store.jpg" width="820" alt="Главная страница NurStore: баннер «Чёрная пятница», рекомендуемая игра и фильтры поиска">

</div>

## Возможности

- **Магазин.** 110 игр, дополнений и программ, поиск, фильтры по жанру и цене, сортировка. Игры 18+ скрыты от несовершеннолетних.
- **Покупка.** Оплата с кошелька или тестовой картой, PDF-чек на каждый заказ и возврат в течение 14 дней.
- **Библиотека.** Купленные игры с имитацией установки и кнопкой запуска, которая может открыть программу на вашем компьютере.
- **Сообщество.** Профили игроков, друзья, личный чат, отзывы и уведомления.
- **Помощник NurAI.** Подбирает игры по бюджету, жанру или возрастному рейтингу. Работает без интернета, а с ключом API отвечает через Google Gemini.
- **Telegram.** Вход по QR-коду и уведомления от бота, если вы его подключите.
- **Админ-панель.** Цены и скидки, добавление и удаление игр, блокировка игроков.
- **Интерфейс.** Русский, казахский и английский языки, тёмная и светлая темы. Описания игр и часть окон есть только на русском.

<table>
  <tr>
    <td width="50%"><img src="docs/images/ru/library.jpg" alt="Библиотека с двумя играми и таблицей покупок"><br><b>Библиотека</b> с PDF-чеками и возвратом</td>
    <td width="50%"><img src="docs/images/ru/chat.jpg" alt="Окно личного чата между друзьями"><br><b>Личный чат</b> с друзьями</td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/ru/assistant.jpg" alt="Помощник NurAI подбирает игры до 10 000 тенге"><br><b>NurAI</b> подбирает игры под бюджет</td>
    <td width="50%"><img src="docs/images/ru/admin.jpg" alt="Админ-панель с ценами, скидками и кнопками для каждой игры"><br><b>Админ-панель</b> с ценами и скидками</td>
  </tr>
</table>

## Запуск

Понадобятся [JDK 17](https://adoptium.net/temurin/releases/?version=17) или новее и [Maven](https://maven.apache.org/download.cgi) 3.8 или новее.

```bash
git clone https://github.com/Nurkanat-com/nurstore.git
cd nurstore
mvn compile exec:java
```

Откройте <http://localhost:8081>. При первом запуске создаются база данных, каталог и демо-аккаунты:

| Аккаунт | Логин | Пароль |
|---|---|---|
| Игрок | `nurdeus` | `nurdeus123` |
| Администратор | `admin` | `admin123` |

- **Тестовая карта:** подойдут любые 16 цифр, а номер, который заканчивается на `0000`, всегда отклоняется. Не вводите данные настоящей карты.
- **Тесты:** `mvn test` запускает все 11.
- **Начать заново:** остановите приложение (`Ctrl+C`) и удалите файл `nurstore.db`.

> [!WARNING]
> Это учебный проект, а не готовый продукт. Пароль администратора известен всем, поэтому запускайте его только на своём компьютере или в сети, которой доверяете.

### Настройки

Всё работает и без них. Чтобы что-то изменить, задайте переменную окружения перед запуском.

| Переменная | По умолчанию | Что делает |
|---|---|---|
| `PORT` | `8081` | Порт, на котором открывается сайт |
| `DB_URL` | `jdbc:sqlite:nurstore.db` | Где хранится база данных |
| `PRICING_MODE` | `BLACK_FRIDAY` | `BLACK_FRIDAY` добавляет 10 пунктов к каждой скидке (максимум 90%), `SALE` берёт скидку из карточки товара, `REGULAR` отключает скидки |
| `GEMINI_API_KEY` | не задан | NurAI отвечает через Google Gemini |
| `NURSTORE_BOT_TOKEN` | не задан | Подключает вашего Telegram-бота для входа по QR-коду и уведомлений |
| `NURSTORE_BOT_USERNAME` | `nurstore_auth_bot` | Имя этого бота |

Например, чтобы запустить сайт на порту 9000:

```powershell
# Windows (PowerShell)
$env:PORT = "9000"; mvn compile exec:java
```

```bash
# macOS и Linux
PORT=9000 mvn compile exec:java
```

## Паттерны проектирования

| Паттерн | Что делает в NurStore | Код |
|---|---|---|
| Singleton (одиночка) | Даёт всему приложению одну точку доступа к базе данных | [`Database`](src/main/java/kz/store/db/Database.java) |
| Repository (репозиторий) | Собирает SQL-запросы к пользователям, товарам и заказам в одном слое | [`repository/`](src/main/java/kz/store/repository) |
| Factory Method (фабричный метод) | Превращает строку из базы в `Game`, `Dlc` или `Software` | [`ProductCreator`](src/main/java/kz/store/factory/ProductCreator.java), [`ProductFactory`](src/main/java/kz/store/factory/ProductFactory.java) |
| Strategy (стратегия) | Переключает цены: обычные, со скидкой или «Чёрная пятница» | [`pricing/`](src/main/java/kz/store/pricing) |
| Adapter (адаптер) | Подключает старый банковский API как обычный способ оплаты | [`CardPaymentAdapter`](src/main/java/kz/store/payment/CardPaymentAdapter.java) |
| Observer (наблюдатель) | Обновляет библиотеку и отправляет уведомление после каждого заказа | [`OrderEventBus`](src/main/java/kz/store/observer/OrderEventBus.java) |

Все шесть участвуют в одной покупке, в методе [`StoreService.buy()`](src/main/java/kz/store/service/StoreService.java):

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 40, "rankSpacing": 28}}}%%
flowchart TD
    open["Открыть транзакцию<br><b>Singleton</b>"] --> load["Загрузить товар<br><b>Repository + Factory Method</b>"]
    load --> price["Рассчитать цену<br><b>Strategy</b>"]
    price --> pay["Принять оплату<br><b>Adapter</b>"]
    pay -- оплачено --> order["Сохранить заказ<br><b>Repository</b>"]
    pay -- отказ --> cancel["Откат: ничего не сохраняется"]
    order --> event["Сообщить о покупке<br><b>Observer</b>"]
    event --> library["Добавить игру в библиотеку"]
    event --> notice["Отправить уведомление"]
    library --> done["Фиксация: всё сохраняется вместе"]
    notice --> done
```

Чтобы добавить новое правило скидок или нового наблюдателя заказов, нужен один новый класс и одна строка для его подключения.

## Структура проекта

| Путь | Что внутри |
|---|---|
| [`App.java`](src/main/java/kz/store/App.java) | Запускает приложение и создаёт демо-аккаунты |
| [`web/`](src/main/java/kz/store/web) | HTTP-сервер и REST API |
| [`service/`](src/main/java/kz/store/service) | Логика магазина, помощник NurAI и Telegram-бот |
| [`repository/`](src/main/java/kz/store/repository) | Запросы к базе данных |
| [`factory/`](src/main/java/kz/store/factory), [`pricing/`](src/main/java/kz/store/pricing), [`payment/`](src/main/java/kz/store/payment), [`observer/`](src/main/java/kz/store/observer), [`db/`](src/main/java/kz/store/db) | Паттерны проектирования |
| [`model/`](src/main/java/kz/store/model) | Пользователи, товары и заказы |
| [`util/`](src/main/java/kz/store/util) | JSON, хеширование паролей и PDF-чеки |
| [`resources/db/`](src/main/resources/db) | Схема базы данных и каталог товаров |
| [`resources/static/`](src/main/resources/static) | Веб-интерфейс: HTML, CSS и JavaScript |
| [`src/test/`](src/test/java/kz/store) | Тесты паттернов, покупок, возвратов и возрастных ограничений |
| [`docs/`](docs) | Презентация и скриншоты |

Бэкенд использует только JDK и драйвер SQLite, без веб-фреймворков. Данные хранятся в девяти таблицах, а пароли — в виде хешей PBKDF2 с солью.

## Команда

Курсовой проект по паттернам проектирования, IITU, Алматы, 2026.

| | Вклад |
|---|---|
| [Les Nurkanat](https://github.com/Nurkanat-com) | Архитектура, Singleton, Strategy, Factory Method, Repository, схема базы данных |
| [Muhambet Zhasulan](https://github.com/Zhasulan-M) | Adapter, Observer, транзакции покупок, тесты |
| [Abdirsheev Zhandos](https://github.com/zhandos-patterns) | REST API, хеширование паролей, веб-интерфейс, документация |
