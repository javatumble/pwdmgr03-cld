-- The tables of the vault. This script runs every time the application starts;
-- "IF NOT EXISTS" makes it safe to run again. The same statements work on H2 (in MySQL mode) and MySQL 8.

CREATE TABLE IF NOT EXISTS categories (
  id   INT          NOT NULL AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uq_categories_name UNIQUE (name)
);

CREATE TABLE IF NOT EXISTS entries (
  id          INT            NOT NULL AUTO_INCREMENT,
  category_id INT            NULL,
  title       VARCHAR(255)   NOT NULL,
  url         VARCHAR(2048)  NOT NULL DEFAULT '',
  username    VARCHAR(255)   NOT NULL DEFAULT '',
  password    VARCHAR(512)   NOT NULL DEFAULT '',
  notes       VARCHAR(4000)  NOT NULL DEFAULT '',
  created_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT fk_entries_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE SET NULL
);

-- The single login account (id is always 1). The password is stored as a salted hash.
CREATE TABLE IF NOT EXISTS app_user (
  id            INT          NOT NULL,
  username      VARCHAR(100) NOT NULL,
  salt          VARCHAR(64)  NOT NULL,
  password_hash VARCHAR(128) NOT NULL,
  PRIMARY KEY (id)
);
