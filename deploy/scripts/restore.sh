#!/usr/bin/env bash
# =====================================================================
# 数据库恢复（M0-10）
# 用法：DB_HOST=127.0.0.1 DB_PASSWORD=xxx DB_NAME=fmeca_pk1 \
#         ./restore.sh <备份文件> [目标库]
#   - 不传目标库时恢复到 DB_NAME
#   - 恢复演练可指定另一个库名（如 fmeca_dev_restore），脚本会自动建库
# 安全：
#   1. 先 gzip -t 校验备份完整性
#   2. 目标库已存在时拒绝执行，确需覆盖请显式 FORCE=1
# =====================================================================
set -euo pipefail

BACKUP_FILE="${1:?用法: restore.sh <备份文件> [目标库]}"
TARGET_DB="${2:-${DB_NAME:?请设置 DB_NAME 或显式传目标库}}"

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"
DB_USER="${DB_USER:-root}"
DB_PASSWORD="${DB_PASSWORD:-}"
MYSQL_BIN="${MYSQL_BIN:-mysql}"
FORCE="${FORCE:-0}"

[ -f "$BACKUP_FILE" ] || { echo "[restore] 备份文件不存在：$BACKUP_FILE" >&2; exit 1; }
if ! gzip -t "$BACKUP_FILE" 2>/dev/null; then
  echo "[restore] 备份文件损坏：$BACKUP_FILE" >&2
  exit 1
fi

if [ -n "$DB_PASSWORD" ]; then
  export MYSQL_PWD="$DB_PASSWORD"
fi

exists="$("$MYSQL_BIN" -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" -N -B \
  -e "SELECT SCHEMA_NAME FROM information_schema.SCHEMATA WHERE SCHEMA_NAME='${TARGET_DB}'")"

if [ -n "$exists" ] && [ "$FORCE" != "1" ]; then
  echo "[restore] 目标库已存在：${TARGET_DB}（确需覆盖请加 FORCE=1）" >&2
  exit 1
fi

if [ -z "$exists" ]; then
  echo "[restore] 建库：${TARGET_DB}"
  "$MYSQL_BIN" -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" \
    -e "CREATE DATABASE \`${TARGET_DB}\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci"
fi

echo "[restore] 导入：$BACKUP_FILE -> ${TARGET_DB}"
gunzip -c "$BACKUP_FILE" | "$MYSQL_BIN" -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" "$TARGET_DB"
unset MYSQL_PWD

echo "[restore] 完成：${TARGET_DB}"
