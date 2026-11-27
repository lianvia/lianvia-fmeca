#!/usr/bin/env bash
# =====================================================================
# 升级（骨架，M0-10）
# 用法：APP_VERSION=1.0.1 ./scripts/upgrade.sh
# 流程：备份 → 拉新镜像 → 起应用（Flyway 迁移）→ 健康检查 → 失败提示回滚
# 回滚策略：备份恢复，不写逆向 SQL（见 03 文档 §7）
# =====================================================================
set -euo pipefail
cd "$(dirname "$0")/.."

[ -f .env ] || { echo "[upgrade] 缺少 deploy/.env" >&2; exit 1; }

set -a
# shellcheck disable=SC1091
. ./.env
set +a

PREV_IMAGE="$(docker compose images -q app 2>/dev/null || true)"
ts="$(date +%Y%m%d-%H%M%S)"

echo "[upgrade] 1/5 备份数据库 ${DB_NAME}（容器内执行，落在 ./data/backup）"
docker compose exec -T mysql sh -c \
  "MYSQL_PWD='${DB_ROOT_PWD}' mysqldump -uroot --single-transaction --quick --routines --triggers \
   --set-gtid-purged=OFF '${DB_NAME}' | gzip -9 > '/backup/${DB_NAME}_${ts}.sql.gz'"

echo "[upgrade] 2/5 拉取新镜像 fmeca/app:${APP_VERSION}"
docker compose pull app

echo "[upgrade] 3/5 启动新版（Flyway 在应用启动时迁移）"
docker compose up -d app

echo "[upgrade] 4/5 健康检查（最多等 120s）"
ok=0
for _ in $(seq 1 24); do
  if docker compose exec -T app curl -fsS http://127.0.0.1:8080/actuator/health >/dev/null 2>&1; then
    ok=1
    break
  fi
  sleep 5
done

if [ "$ok" != "1" ]; then
  echo "[upgrade] 5/5 失败：新版本未通过健康检查" >&2
  echo "          备份：./data/backup/${DB_NAME}_${ts}.sql.gz" >&2
  echo "          上一版镜像 ID：${PREV_IMAGE:-未知}" >&2
  echo "          回滚：修改 APP_VERSION 为上一版本后 docker compose up -d app，必要时用 restore.sh 恢复备份" >&2
  exit 1
fi

echo "[upgrade] 5/5 完成：fmeca/app:${APP_VERSION} 运行中（备份 ${DB_NAME}_${ts}.sql.gz）"
