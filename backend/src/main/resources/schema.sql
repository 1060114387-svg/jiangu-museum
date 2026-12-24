CREATE TABLE IF NOT EXISTS category (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 name VARCHAR(32) NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS account (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 username VARCHAR(40) NOT NULL UNIQUE,
 password_hash VARCHAR(100) NOT NULL,
 nickname VARCHAR(40) NOT NULL,
 authority VARCHAR(16) NOT NULL,
 enabled BOOLEAN NOT NULL,
 revision INT NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS relic (
 id BIGINT PRIMARY KEY AUTO_INCREMENT,
 code VARCHAR(40) NOT NULL UNIQUE,
 name VARCHAR(80) NOT NULL,
 category_id BIGINT NOT NULL,
 dynasty VARCHAR(32) NOT NULL,
 material VARCHAR(80) NOT NULL,
 dimensions VARCHAR(80) NOT NULL,
 location VARCHAR(100) NOT NULL,
 status VARCHAR(16) NOT NULL,
 description VARCHAR(3000) NOT NULL,
 image MEDIUMTEXT NOT NULL,
 source VARCHAR(300),
 featured INT NOT NULL DEFAULT 0,
 deleted INT NOT NULL DEFAULT 0,
 revision INT NOT NULL DEFAULT 0,
 CONSTRAINT fk_relic_category FOREIGN KEY(category_id) REFERENCES category(id),
 INDEX idx_catalog(deleted, category_id, dynasty, status, id),
 INDEX idx_status(deleted, status, id),
 INDEX idx_dynasty(deleted, dynasty, id),
 INDEX idx_featured(deleted, featured, id),
 INDEX idx_name(deleted, name)
);
