-- ============================================================
-- 智云轻量 ERP · 数据库初始化（MySQL 8.0）
-- 执行：mysql -uroot -p < 00_init.sql
-- DataGrip 连接：Host=虚拟机IP  Port=3307  User=erp  Password=Erp@123456
-- 说明：DataGrip 需要宿主机能访问 MySQL，docker-compose 中必须有
--       ports: ["3307:3306"]，并在 CentOS 防火墙放行 3307。
-- ============================================================

SET NAMES utf8mb4;

CREATE DATABASE IF NOT EXISTS erp_sys   DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS erp_md    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS erp_inv   DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS erp_trade DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS erp_prd   DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- 应用连接账号（不要用 root 连 DataGrip）
CREATE USER IF NOT EXISTS 'erp'@'%' IDENTIFIED BY 'Erp@123456';
ALTER USER 'erp'@'%' IDENTIFIED BY 'Erp@123456';

GRANT ALL PRIVILEGES ON erp_sys.*   TO 'erp'@'%';
GRANT ALL PRIVILEGES ON erp_md.*    TO 'erp'@'%';
GRANT ALL PRIVILEGES ON erp_inv.*   TO 'erp'@'%';
GRANT ALL PRIVILEGES ON erp_trade.* TO 'erp'@'%';
GRANT ALL PRIVILEGES ON erp_prd.*   TO 'erp'@'%';

FLUSH PRIVILEGES;
