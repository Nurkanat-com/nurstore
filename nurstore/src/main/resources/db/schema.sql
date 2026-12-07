-- NurStore v2.0: схема базы данных (SQLite)
CREATE TABLE IF NOT EXISTS users (
  id            INTEGER PRIMARY KEY AUTOINCREMENT,
  username      TEXT    NOT NULL UNIQUE,
  first_name    TEXT    NOT NULL DEFAULT '',
  last_name     TEXT    NOT NULL DEFAULT '',
  email         TEXT    NOT NULL DEFAULT '',
  birth_date    TEXT    NOT NULL DEFAULT '2000-01-01',
  bio           TEXT    NOT NULL DEFAULT '',
  avatar        TEXT    NOT NULL DEFAULT '',
  password_hash TEXT    NOT NULL,
  balance       INTEGER NOT NULL DEFAULT 0 CHECK (balance >= 0),
  created_at    TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS products (
  id               INTEGER PRIMARY KEY AUTOINCREMENT,
  title            TEXT    NOT NULL,
  type             TEXT    NOT NULL CHECK (type IN ('GAME','DLC','SOFTWARE')),
  genre            TEXT    NOT NULL,
  developer        TEXT    NOT NULL,
  description      TEXT    NOT NULL,
  price            INTEGER NOT NULL CHECK (price >= 0),
  discount_percent INTEGER NOT NULL DEFAULT 0 CHECK (discount_percent BETWEEN 0 AND 90),
  release_year     INTEGER NOT NULL,
  age_rating       INTEGER NOT NULL DEFAULT 0 CHECK (age_rating IN (0, 6, 12, 16, 18)),
  image_url        TEXT    NOT NULL DEFAULT '',
  color1           TEXT    NOT NULL,
  color2           TEXT    NOT NULL,
  featured         INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS orders (
  id             INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id        INTEGER NOT NULL REFERENCES users(id),
  product_id     INTEGER NOT NULL REFERENCES products(id),
  amount         INTEGER NOT NULL CHECK (amount >= 0),
  payment_method TEXT    NOT NULL CHECK (payment_method IN ('wallet','card')),
  status         TEXT    NOT NULL CHECK (status IN ('PAID','REFUNDED')),
  created_at     TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS library (
  user_id    INTEGER NOT NULL REFERENCES users(id),
  product_id INTEGER NOT NULL REFERENCES products(id),
  installed  INTEGER NOT NULL DEFAULT 0,
  added_at   TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, product_id)
);

CREATE TABLE IF NOT EXISTS notifications (
  id         INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id    INTEGER NOT NULL REFERENCES users(id),
  message    TEXT    NOT NULL,
  is_read    INTEGER NOT NULL DEFAULT 0,
  created_at TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS friendships (
  id           INTEGER PRIMARY KEY AUTOINCREMENT,
  requester_id INTEGER NOT NULL REFERENCES users(id),
  addressee_id INTEGER NOT NULL REFERENCES users(id),
  status       TEXT    NOT NULL CHECK (status IN ('PENDING','ACCEPTED')),
  created_at   TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE(requester_id, addressee_id)
);

CREATE TABLE IF NOT EXISTS reviews (
  id          INTEGER PRIMARY KEY AUTOINCREMENT,
  user_id     INTEGER NOT NULL REFERENCES users(id),
  product_id  INTEGER NOT NULL REFERENCES products(id),
  recommended INTEGER NOT NULL DEFAULT 1,
  content     TEXT    NOT NULL,
  created_at  TEXT    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE(user_id, product_id)
);

CREATE INDEX IF NOT EXISTS idx_orders_user ON orders(user_id);
CREATE INDEX IF NOT EXISTS idx_notif_user  ON notifications(user_id);
CREATE INDEX IF NOT EXISTS idx_friends_req ON friendships(requester_id);
CREATE INDEX IF NOT EXISTS idx_friends_add ON friendships(addressee_id);
CREATE INDEX IF NOT EXISTS idx_reviews_usr ON reviews(user_id);
