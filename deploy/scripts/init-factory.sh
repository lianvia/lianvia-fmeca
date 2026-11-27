#!/usr/bin/env bash
# =====================================================================
# 新厂初始化（骨架，M0-10）
# 用法：cp .env.example .env（填 FACTORY_CODE / DB_NAME / 密码）
#       ./scripts/init-factory.sh
# 流程：起 MySQL/Redis → 等 MySQL 健康 → 起应用（Flyway 自动迁移）→ 起 Nginx
# 待办（M5 补齐）：建管理员账号、导入标准包（sys_param / SOD / 字典 / 模板）
# =====================================================================
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || { echo "[init] 缺少 deploy/.env，请先 cp .env.example .env 并填写" >&2; exit 1; }

set -a
# shellcheck disable=SC1091
. ./.env
set +a

echo "[init] 工厂 ${FACTORY_CODE:-?} / ${FACTORY_NAME:-?}，库 ${DB_NAME:?请在 .env 配置 DB_NAME}"

docker compose up -d mysql redis

echo "[init] 等待 MySQL 健康检查通过..."
for _ in $(seq 1 60); do
  if docker compose exec -T mysql mysqladmin ping -h 127.0.0.1 -uroot -p"${DB_ROOT_PWD}" --silent >/dev/null 2>&1; then
    echo "[init] MySQL 就绪"
    break
  fi
  sleep 2
done

docker compose up -d app nginx

echo "[init] 已启动。Flyway 迁移随应用启动执行，查看日志："
echo "         docker compose logs -f app"
echo "[init] 完成后访问 http://<主机>:${HTTP_PORT:-8080}"
echo "[init] 待办（M5）：建管理员账号、导入标准包"
