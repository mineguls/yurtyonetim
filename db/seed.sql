-- =====================================================================
-- Yurt Yönetim Sistemi - Örnek Veriler
-- Önce schema.sql çalıştırılmalıdır.
-- Çalıştırma: mysql -u root -p yurt_db < db/seed.sql
--
-- Giriş bilgileri:
--   Personel : personel  / personel123
--   Öğrenci  : ogrenci1 .. ogrenci4 / ogrenci123
-- (Hash'ler com.yurt.security.PasswordHasher ile üretilmiştir, BCrypt cost=12)
-- =====================================================================

USE yurt_db;
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------
-- Binalar
-- ---------------------------------------------------------------------
INSERT INTO dormitories (id, name, gender, address, floor_count) VALUES
    (1, 'Lale Kız Yurdu',     'FEMALE', 'Kampüs Cad. No:12', 3),
    (2, 'Çınar Erkek Yurdu',  'MALE',   'Kampüs Cad. No:18', 2);

-- ---------------------------------------------------------------------
-- Odalar
-- ---------------------------------------------------------------------
INSERT INTO rooms (id, dormitory_id, room_number, floor, capacity, status, features) VALUES
    (1, 1, '101', 1, 2, 'AVAILABLE',   'Banyolu, Çalışma masası'),
    (2, 1, '102', 1, 2, 'AVAILABLE',   'Balkonlu'),
    (3, 1, '201', 2, 4, 'AVAILABLE',   'Ortak banyo'),
    (4, 2, '101', 1, 2, 'AVAILABLE',   'Banyolu'),
    (5, 2, '102', 1, 3, 'AVAILABLE',   NULL),
    (6, 2, '201', 2, 1, 'MAINTENANCE', 'Tek kişilik');

-- ---------------------------------------------------------------------
-- Kullanıcılar
-- ---------------------------------------------------------------------
INSERT INTO users (id, username, password_hash, role, first_name, last_name, email, phone, address) VALUES
    (1, 'personel', '$2a$12$EBhwzFW/z1vVCUXtvStfKe5TIqOW8A7PMWjcwR6KjCBzuNFv9wOAu', 'STAFF',
        'Ayşe', 'Yılmaz', 'ayse.yilmaz@yurt.edu.tr', '05551112233', NULL),
    (2, 'ogrenci1', '$2a$12$DN.qR8fiyqm0RiJo/udz8.pjF7wLkBEb424oQtvgx3o7X8vcBoyEi', 'STUDENT',
        'Zeynep', 'Kaya', 'zeynep.kaya@ogr.edu.tr', '05321234567', 'Atatürk Mah. Gül Sok. No:5, İzmir'),
    (3, 'ogrenci2', '$2a$12$DN.qR8fiyqm0RiJo/udz8.pjF7wLkBEb424oQtvgx3o7X8vcBoyEi', 'STUDENT',
        'Elif', 'Demir', 'elif.demir@ogr.edu.tr', NULL, NULL),
    (4, 'ogrenci3', '$2a$12$DN.qR8fiyqm0RiJo/udz8.pjF7wLkBEb424oQtvgx3o7X8vcBoyEi', 'STUDENT',
        'Mehmet', 'Şahin', 'mehmet.sahin@ogr.edu.tr', '05439876543', 'Cumhuriyet Mah. No:21, Ankara'),
    (5, 'ogrenci4', '$2a$12$DN.qR8fiyqm0RiJo/udz8.pjF7wLkBEb424oQtvgx3o7X8vcBoyEi', 'STUDENT',
        'Can', 'Öztürk', 'can.ozturk@ogr.edu.tr', NULL, NULL);

INSERT INTO staff (user_id, employee_no, title, dormitory_id) VALUES
    (1, 'P-0001', 'Yurt Müdürü', 1);

INSERT INTO students (user_id, student_no, department, class_year, gender, birth_date) VALUES
    (2, '2023001', 'Bilgisayar Mühendisliği', 3, 'FEMALE', '2004-03-15'),
    (3, '2024017', 'İşletme',                 2, 'FEMALE', '2005-07-22'),
    (4, '2022045', 'Makine Mühendisliği',     4, 'MALE',   '2003-11-02'),
    (5, '2025102', 'Hukuk',                   1, 'MALE',   '2006-01-30');

-- ---------------------------------------------------------------------
-- Yerleşimler (öğrenci 5 henüz yerleştirilmemiş)
-- ---------------------------------------------------------------------
INSERT INTO placements (student_id, room_id, start_date, end_date, status, created_by) VALUES
    (2, 1, '2025-09-15', NULL,         'ACTIVE', 1),
    (3, 1, '2025-09-15', NULL,         'ACTIVE', 1),
    (4, 5, '2024-09-16', '2025-06-30', 'ENDED',  1),   -- Geçmiş dönem kaydı
    (4, 4, '2025-09-15', NULL,         'ACTIVE', 1);

-- ---------------------------------------------------------------------
-- İzin talepleri
-- ---------------------------------------------------------------------
INSERT INTO leave_requests (student_id, start_date, end_date, destination, reason, status,
                            reviewed_by, review_note, reviewed_at) VALUES
    (2, '2026-12-19', '2026-12-21', 'İzmir',   'Aile ziyareti', 'PENDING',  NULL, NULL, NULL),
    (4, '2026-11-07', '2026-11-09', 'Ankara',  'Sınav',         'APPROVED', 1, 'Uygun görüldü.', '2026-11-04 10:30:00');

-- ---------------------------------------------------------------------
-- Bildirimler
-- ---------------------------------------------------------------------
INSERT INTO notifications (user_id, title, message, is_read) VALUES
    (4, 'İzin talebiniz onaylandı', '07.11.2026 - 09.11.2026 tarihli izin talebiniz onaylandı.', TRUE),
    (2, 'Hoş geldiniz', 'Lale Kız Yurdu 101 numaralı odaya yerleştirildiniz.', FALSE);
