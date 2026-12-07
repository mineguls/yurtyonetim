-- =====================================================================
-- Yurt Yönetim Sistemi - v2 geçiş betiği (mevcut kurulumlar için)
-- schema.sql'i yeniden çalıştırmak tüm verileri siler. Var olan bir yurt_db'yi
-- verileri koruyarak güncellemek için bu betiği BİR KEZ çalıştırın:
--   mysql -u root -p yurt_db < db/migration_v2.sql
-- Eklenenler: users.address (öğrenci profil adresi), rooms.features (oda özellikleri)
-- =====================================================================

ALTER TABLE users ADD COLUMN address  VARCHAR(255) NULL AFTER phone;
ALTER TABLE rooms ADD COLUMN features VARCHAR(255) NULL AFTER status;
