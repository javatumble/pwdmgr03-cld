-- Run once as a MySQL administrator (for example:  mysql -u root -p < docs/mysql-setup.sql )
-- The tables themselves are created by the application on first start.

CREATE DATABASE IF NOT EXISTS vault CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'vault'@'localhost' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON vault.* TO 'vault'@'localhost';
FLUSH PRIVILEGES;
