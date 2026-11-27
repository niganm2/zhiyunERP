#!/usr/bin/env bash
# ============================================================
# 智云轻量 ERP · 一键建库
# 在虚拟机里执行：chmod +x init.sh && ./init.sh '你的MySQLRoot密码'
# 默认连接容器 erp-mysql；容器名不同时：
#   MYSQL_CONTAINER=mysql ./init.sh '密码'
# 前提：docker compose 已启动 mysql 服务
# ============================================================
set -euo pipefail

ROOT_PWD=${1:?用法: ./init.sh 'MySQL root 密码'}
CONTAINER=${MYSQL_CONTAINER:-erp-mysql}
DIR=$(cd "$(dirname "$0")" && pwd)

FILES=(
  00_init.sql
  01_erp_sys.sql
  02_erp_md.sql
  03_erp_inv.sql
  04_erp_trade.sql
  05_erp_prd.sql
  06_seed.sql
)

for f in "${FILES[@]}"; do
  echo ">>> 执行 $f"
  docker exec -i "$CONTAINER" mysql -uroot -p"$ROOT_PWD" --default-character-set=utf8mb4 < "$DIR/$f"
done

echo ">>> 完成，校验表数量："
docker exec -i "$CONTAINER" mysql -uroot -p"$ROOT_PWD" -e "
SELECT table_schema AS db, COUNT(*) AS tables
FROM information_schema.tables
WHERE table_schema IN ('erp_sys','erp_md','erp_inv','erp_trade','erp_prd')
GROUP BY table_schema;"
