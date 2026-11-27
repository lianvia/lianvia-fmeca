-- =====================================================================
-- 建库脚本（M0-03）
-- 执行：mysql -h <host> -P 3306 -u root -p < deploy/scripts/create-db.sql
-- 说明：服务器默认字符集为 utf8mb3，必须显式指定 utf8mb4 + utf8mb4_0900_ai_ci
-- =====================================================================

CREATE DATABASE IF NOT EXISTS fmeca_dev
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

-- 校验：应返回 utf8mb4 / utf8mb4_0900_ai_ci
SELECT schema_name, default_character_set_name, default_collation_name
FROM information_schema.schemata
WHERE schema_name = 'fmeca_dev';
