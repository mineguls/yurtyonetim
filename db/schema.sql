-- =====================================================================
-- Yurt Yönetim Sistemi - Veritabanı Şeması
-- MySQL 8.0.16+ gereklidir (CHECK kısıtları ve üretilmiş sütunlar için)
-- Çalıştırma: mysql -u root -p < db/schema.sql
-- =====================================================================

CREATE DATABASE IF NOT EXISTS yurt_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_turkish_ci;

USE yurt_db;

-- Tabloları bağımlılık sırasının tersine göre sil (yeniden kurulum için)
DROP TABLE IF EXISTS notifications;
DROP TABLE IF EXISTS leave_requests;
DROP TABLE IF EXISTS placements;
DROP TABLE IF EXISTS staff;
DROP TABLE IF EXISTS students;
DROP TABLE IF EXISTS rooms;
DROP TABLE IF EXISTS dormitories;
DROP TABLE IF EXISTS users;

-- ---------------------------------------------------------------------
-- users: Tüm kullanıcıların ortak bilgileri (öğrenci + personel)
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id            INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    username      VARCHAR(50)   NOT NULL,
    password_hash CHAR(60)      NOT NULL,              -- BCrypt hash her zaman 60 karakter
    role          ENUM('STUDENT', 'STAFF') NOT NULL,
    first_name    VARCHAR(50)   NOT NULL,
    last_name     VARCHAR(50)   NOT NULL,
    email         VARCHAR(100)  NOT NULL,
    phone         VARCHAR(20)   NULL,
    address       VARCHAR(255)  NULL,
    is_active     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_users          PRIMARY KEY (id),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email    UNIQUE (email),
    CONSTRAINT chk_users_username CHECK (CHAR_LENGTH(username) >= 3),
    CONSTRAINT chk_users_email    CHECK (email LIKE '%_@_%._%')
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- dormitories: Yurt binaları
-- ---------------------------------------------------------------------
CREATE TABLE dormitories (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT,
    name        VARCHAR(100) NOT NULL,
    gender      ENUM('FEMALE', 'MALE', 'MIXED') NOT NULL,
    address     VARCHAR(255) NULL,
    floor_count TINYINT UNSIGNED NOT NULL,

    CONSTRAINT pk_dormitories      PRIMARY KEY (id),
    CONSTRAINT uq_dormitories_name UNIQUE (name),
    CONSTRAINT chk_dormitories_floor CHECK (floor_count BETWEEN 1 AND 50)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- rooms: Binalardaki odalar
-- ---------------------------------------------------------------------
CREATE TABLE rooms (
    id            INT UNSIGNED NOT NULL AUTO_INCREMENT,
    dormitory_id  INT UNSIGNED NOT NULL,
    room_number   VARCHAR(10)  NOT NULL,
    floor         TINYINT UNSIGNED NOT NULL,
    capacity      TINYINT UNSIGNED NOT NULL,
    status        ENUM('AVAILABLE', 'MAINTENANCE', 'CLOSED') NOT NULL DEFAULT 'AVAILABLE',
    features      VARCHAR(255) NULL,                -- Örn. "Balkonlu, Banyolu, Çalışma masası"

    CONSTRAINT pk_rooms PRIMARY KEY (id),
    CONSTRAINT fk_rooms_dormitory FOREIGN KEY (dormitory_id)
        REFERENCES dormitories (id) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT uq_rooms_dorm_number UNIQUE (dormitory_id, room_number),  -- Aynı binada aynı oda no olamaz
    CONSTRAINT chk_rooms_capacity CHECK (capacity BETWEEN 1 AND 8)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- students: Öğrenciye özgü bilgiler (users ile 1-1)
-- ---------------------------------------------------------------------
CREATE TABLE students (
    user_id     INT UNSIGNED NOT NULL,
    student_no  VARCHAR(20)  NOT NULL,
    department  VARCHAR(100) NOT NULL,
    class_year  TINYINT UNSIGNED NOT NULL,
    gender      ENUM('FEMALE', 'MALE') NOT NULL,
    birth_date  DATE NULL,

    CONSTRAINT pk_students PRIMARY KEY (user_id),
    CONSTRAINT fk_students_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_students_no UNIQUE (student_no),
    CONSTRAINT chk_students_class CHECK (class_year BETWEEN 1 AND 7)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- staff: Personele özgü bilgiler (users ile 1-1)
-- ---------------------------------------------------------------------
CREATE TABLE staff (
    user_id      INT UNSIGNED NOT NULL,
    employee_no  VARCHAR(20)  NOT NULL,
    title        VARCHAR(100) NOT NULL,
    dormitory_id INT UNSIGNED NULL,              -- Sorumlu olduğu bina (opsiyonel)

    CONSTRAINT pk_staff PRIMARY KEY (user_id),
    CONSTRAINT fk_staff_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_staff_dormitory FOREIGN KEY (dormitory_id)
        REFERENCES dormitories (id) ON DELETE SET NULL,
    CONSTRAINT uq_staff_employee_no UNIQUE (employee_no)
) ENGINE = InnoDB;

-- ---------------------------------------------------------------------
-- placements: Öğrenci-oda yerleşimleri (geçmiş kayıtlar da tutulur)
-- ---------------------------------------------------------------------
CREATE TABLE placements (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT,
    student_id  INT UNSIGNED NOT NULL,
    room_id     INT UNSIGNED NOT NULL,
    start_date  DATE NOT NULL,
    end_date    DATE NULL,
    status      ENUM('ACTIVE', 'ENDED') NOT NULL DEFAULT 'ACTIVE',
    created_by  INT UNSIGNED NULL,               -- Yerleştirmeyi yapan personel
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Üretilmiş sütun: kayıt aktifse öğrenci id'si, değilse NULL.
    -- UNIQUE indeks birden fazla NULL'a izin verdiği için
    -- "öğrenci başına en fazla bir aktif yerleşim" kuralı veritabanında garanti edilir.
    active_student_id INT UNSIGNED
        GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN student_id ELSE NULL END) STORED,

    CONSTRAINT pk_placements PRIMARY KEY (id),
    -- Not: Üretilmiş sütunun temel aldığı student_id üzerinde CASCADE/SET NULL kullanılamaz (MySQL kısıtı)
    CONSTRAINT fk_placements_student FOREIGN KEY (student_id)
        REFERENCES students (user_id) ON DELETE RESTRICT,
    CONSTRAINT fk_placements_room FOREIGN KEY (room_id)
        REFERENCES rooms (id) ON DELETE RESTRICT,
    CONSTRAINT fk_placements_created_by FOREIGN KEY (created_by)
        REFERENCES staff (user_id) ON DELETE SET NULL,
    CONSTRAINT uq_placements_active_student UNIQUE (active_student_id),
    CONSTRAINT chk_placements_dates CHECK (end_date IS NULL OR end_date >= start_date),
    -- Aktif kayıtta bitiş tarihi olmamalı, sonlanmış kayıtta olmalı
    CONSTRAINT chk_placements_status_end CHECK (
        (status = 'ACTIVE' AND end_date IS NULL) OR (status = 'ENDED' AND end_date IS NOT NULL)
    )
) ENGINE = InnoDB;

CREATE INDEX idx_placements_room ON placements (room_id, status);

-- ---------------------------------------------------------------------
-- leave_requests: Öğrenci izin talepleri
-- ---------------------------------------------------------------------
CREATE TABLE leave_requests (
    id           INT UNSIGNED NOT NULL AUTO_INCREMENT,
    student_id   INT UNSIGNED NOT NULL,
    start_date   DATE NOT NULL,
    end_date     DATE NOT NULL,
    destination  VARCHAR(150) NOT NULL,
    reason       VARCHAR(500) NOT NULL,
    status       ENUM('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED') NOT NULL DEFAULT 'PENDING',
    reviewed_by  INT UNSIGNED NULL,
    review_note  VARCHAR(500) NULL,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at  TIMESTAMP NULL,

    CONSTRAINT pk_leave_requests PRIMARY KEY (id),
    CONSTRAINT fk_leave_student FOREIGN KEY (student_id)
        REFERENCES students (user_id) ON DELETE CASCADE,
    CONSTRAINT fk_leave_reviewer FOREIGN KEY (reviewed_by)
        REFERENCES staff (user_id) ON DELETE SET NULL,
    CONSTRAINT chk_leave_dates CHECK (end_date >= start_date),
    -- Bekleyen talebin değerlendirme zamanı olamaz
    CONSTRAINT chk_leave_reviewed_at CHECK (status <> 'PENDING' OR reviewed_at IS NULL)
) ENGINE = InnoDB;

CREATE INDEX idx_leave_student_status ON leave_requests (student_id, status);

-- ---------------------------------------------------------------------
-- notifications: Kullanıcı bildirimleri (Observer deseni ile üretilecek)
-- ---------------------------------------------------------------------
CREATE TABLE notifications (
    id          INT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id     INT UNSIGNED NOT NULL,
    title       VARCHAR(150) NOT NULL,
    message     VARCHAR(1000) NOT NULL,
    is_read     BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_notifications PRIMARY KEY (id),
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id)
        REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB;

CREATE INDEX idx_notifications_user_read ON notifications (user_id, is_read);
