#!/usr/bin/env bash
# =====================================================================
# 数据库备份（M0-10）
# 用法：DB_HOST=127.0.0.1 DB_PASSWORD=xxx DB_NAME=fmeca_pk1 ./backup.sh
# 产出：$BACKUP_DIR/<DB_NAME>_<YYYYmmdd-HHMMSS>.sql.gz，默认保留 30 天
# 说明：附件目录打包待 M5 附件功能上线后追加（当前仅有数据库）
# =====================================================================
set -euo pipefail

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-3306}"
DB_USER="${DB_USER:-root}"
DB_PASSWORD="${DB_PASSWORD:-}"
DB_NAME="${DB_NAME:?请设置 DB_NAME（如 fmeca_pk1）}"
BACKUP_DIR="${BACKUP_DIR:-./data/backup}"
BACKUP_KEEP_DAYS="${BACKUP_KEEP_DAYS:-30}"
MYSQLDUMP_BIN="${MYSQLDUMP_BIN:-mysqldump}"

mkdir -p "$BACKUP_DIR"
ts="$(date +%Y%m%d-%H%M%S)"
out="$BACKUP_DIR/${DB_NAME}_${ts}.sql.gz"

echo "[backup] ${DB_HOST}:${DB_PORT}/${DB_NAME} -> ${out}"

# 密码走环境变量，避免出现在进程列表里
if [ -n "$DB_PASSWORD" ]; then
  export MYSQL_PWD="$DB_PASSWORD"
fi
"$MYSQLDUMP_BIN" -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" \
  --single-transaction --quick --routines --triggers --events \
  --default-character-set=utf8mb4 --set-gtid-purged=OFF \
  "$DB_NAME" | gzip -9 > "$out"
unset MYSQL_PWD

if ! gzip -t "$out" 2>/dev/null; then
  echo "[backup] 失败：备份文件损坏 -> $out" >&2
  exit 1
fi

echo "[backup] 完成：$(du -h "$out" | cut -f1) ${out}"

# 保留策略：删除超过 BACKUP_KEEP_DAYS 天的同名备份
find "$BACKUP_DIR" -name "${DB_NAME}_*.sql.gz" -mtime +"$BACKUP_KEEP_DAYS" -delete 2>/dev/null || true
