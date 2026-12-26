<div align="center">

# NurStore

**A Steam-style game store in plain Java 17 that shows six design patterns working together**

![Java 17](https://img.shields.io/badge/Java-17-2a475e?style=flat-square&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.8%2B-2a475e?style=flat-square&logo=apachemaven&logoColor=white)
![SQLite](https://img.shields.io/badge/SQLite-3-2a475e?style=flat-square&logo=sqlite&logoColor=white)
![JUnit 5](https://img.shields.io/badge/JUnit-5-2a475e?style=flat-square&logo=junit5&logoColor=white)

English · [Русский](README.ru.md)

[Demo video](https://youtu.be/FEJ-sXJyeX8) ·
[Slides](docs/NurStore-presentation.pptx) ·
[Quick start](#quick-start) ·
[Design patterns](#design-patterns) ·
[Project structure](#project-structure) ·
[Team](#team)

<img src="docs/images/en/store.jpg" width="820" alt="NurStore home page with a Black Friday banner, a featured game and search filters">

</div>

## Features

- **Store.** 110 games, add-ons and apps, with search, genre and price filters, and sorting. Titles rated 18+ are hidden from accounts under 18.
- **Checkout.** Pay from the in-app wallet or with a test card, get a PDF receipt, and return a purchase within 14 days.
- **Library.** Your games, with a simulated install and a launch button that can open a program on your PC.
- **Community.** Player profiles, friends, private chat, reviews and notifications.
- **NurAI assistant.** Suggests games by budget, genre or age rating. It works offline, or through Google Gemini if you add an API key.
- **Telegram.** Sign in with a QR code and get alerts from a bot, if you connect one.
- **Admin panel.** Change prices and discounts, add or remove games, and ban players.
- **Interface.** Russian, Kazakh and English, with dark and light themes. Game descriptions and some dialogs are in Russian only.

<table>
  <tr>
    <td width="50%"><img src="docs/images/en/library.jpg" alt="Library page with two games and a purchase history table"><br><b>Library</b> with PDF receipts and refunds</td>
    <td width="50%"><img src="docs/images/en/chat.jpg" alt="Private chat window between two friends"><br><b>Private chat</b> between friends</td>
  </tr>
  <tr>
    <td width="50%"><img src="docs/images/en/assistant.jpg" alt="NurAI assistant suggesting games for up to 10,000 tenge"><br><b>NurAI</b> picking games for a budget</td>
    <td width="50%"><img src="docs/images/en/admin.jpg" alt="Admin panel with prices, discounts and buttons for each game"><br><b>Admin panel</b> for prices and discounts</td>
  </tr>
</table>

## Quick start

You need [JDK 17](https://adoptium.net/temurin/releases/?version=17) or newer and [Maven](https://maven.apache.org/download.cgi) 3.8 or newer.

```bash
git clone https://github.com/Nurkanat-com/nurstore.git
cd nurstore
mvn compile exec:java
```

Open <http://localhost:8081>. The first start creates the database, the catalog and these demo accounts:

| Account | Login | Password |
|---|---|---|
| Player | `nurdeus` | `nurdeus123` |
| Admin | `admin` | `admin123` |

- **Test card:** any 16 digits work, and a number ending in `0000` is always declined. Never enter a real card.
- **Tests:** `mvn test` runs all 11.
- **Fresh start:** stop the app with `Ctrl+C` and delete `nurstore.db`.

> [!WARNING]
> This is a course project, not a production app. The admin password is public, so run it only on your own computer or on a network you trust.

### Settings

Everything works without them. To change something, set an environment variable before you start the app.

| Variable | Default | What it does |
|---|---|---|
| `PORT` | `8081` | Port the site opens on |
| `DB_URL` | `jdbc:sqlite:nurstore.db` | Where the database is stored |
| `PRICING_MODE` | `BLACK_FRIDAY` | `BLACK_FRIDAY` adds 10 points to every discount (90% at most), `SALE` uses each product's own discount, `REGULAR` turns discounts off |
| `GEMINI_API_KEY` | not set | Lets NurAI answer through Google Gemini |
| `NURSTORE_BOT_TOKEN` | not set | Connects your Telegram bot for QR sign-in and alerts |
| `NURSTORE_BOT_USERNAME` | `nurstore_auth_bot` | Username of that bot |

For example, to use port 9000:

```powershell
# Windows (PowerShell)
$env:PORT = "9000"; mvn compile exec:java
```

```bash
# macOS and Linux
PORT=9000 mvn compile exec:java
```

## Design patterns

| Pattern | What it does in NurStore | Code |
|---|---|---|
| Singleton | Gives the whole app one way into the database | [`Database`](src/main/java/kz/store/db/Database.java) |
| Repository | Keeps the SQL for users, products and orders in one layer | [`repository/`](src/main/java/kz/store/repository) |
| Factory Method | Turns a database row into a `Game`, `Dlc` or `Software` | [`ProductCreator`](src/main/java/kz/store/factory/ProductCreator.java), [`ProductFactory`](src/main/java/kz/store/factory/ProductFactory.java) |
| Strategy | Switches between regular, sale and Black Friday prices | [`pricing/`](src/main/java/kz/store/pricing) |
| Adapter | Lets an old-style bank API work like any other payment method | [`CardPaymentAdapter`](src/main/java/kz/store/payment/CardPaymentAdapter.java) |
| Observer | Updates the library and sends a notification after each order | [`OrderEventBus`](src/main/java/kz/store/observer/OrderEventBus.java) |

All six take part in a single purchase, in [`StoreService.buy()`](src/main/java/kz/store/service/StoreService.java):

```mermaid
%%{init: {"flowchart": {"nodeSpacing": 40, "rankSpacing": 28}}}%%
flowchart TD
    open["Open a transaction<br><b>Singleton</b>"] --> load["Load the product<br><b>Repository + Factory Method</b>"]
    load --> price["Work out the price<br><b>Strategy</b>"]
    price --> pay["Take the payment<br><b>Adapter</b>"]
    pay -- paid --> order["Save the order<br><b>Repository</b>"]
    pay -- declined --> cancel["Roll back: nothing is saved"]
    order --> event["Announce the purchase<br><b>Observer</b>"]
    event --> library["Add the game to the library"]
    event --> notice["Send a notification"]
    library --> done["Commit: everything is saved together"]
    notice --> done
```

A new pricing rule or order listener takes one new class and one line to register it.

## Project structure

| Path | What's inside |
|---|---|
| [`App.java`](src/main/java/kz/store/App.java) | Starts the app and creates the demo accounts |
| [`web/`](src/main/java/kz/store/web) | HTTP server and REST API |
| [`service/`](src/main/java/kz/store/service) | Store logic, NurAI assistant and Telegram bot |
| [`repository/`](src/main/java/kz/store/repository) | Database queries |
| [`factory/`](src/main/java/kz/store/factory), [`pricing/`](src/main/java/kz/store/pricing), [`payment/`](src/main/java/kz/store/payment), [`observer/`](src/main/java/kz/store/observer), [`db/`](src/main/java/kz/store/db) | Design patterns |
| [`model/`](src/main/java/kz/store/model) | Users, products and orders |
| [`util/`](src/main/java/kz/store/util) | JSON, password hashing and PDF receipts |
| [`resources/db/`](src/main/resources/db) | Database schema and the product catalog |
| [`resources/static/`](src/main/resources/static) | Web interface: HTML, CSS and JavaScript |
| [`src/test/`](src/test/java/kz/store) | Tests for the patterns, purchases, refunds and age limits |
| [`docs/`](docs) | Slides and screenshots |

The backend uses only the JDK and the SQLite driver, with no web framework. Data lives in nine tables, and passwords are stored as salted PBKDF2 hashes.

## Team

Design patterns course project at IITU, Almaty, 2026.

| | Worked on |
|---|---|
| [Les Nurkanat](https://github.com/Nurkanat-com) | Architecture, Singleton, Strategy, Factory Method, Repository, database schema |
| [Muhambet Zhasulan](https://github.com/Zhasulan-M) | Adapter, Observer, purchase transactions, tests |
| [Abdirsheev Zhandos](https://github.com/zhandos-patterns) | REST API, password hashing, web interface, documentation |
