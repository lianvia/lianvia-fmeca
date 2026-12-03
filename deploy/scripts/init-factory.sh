#!/usr/bin/env bash
# =====================================================================
# 新厂初始化（M5-06 定稿）
# 用法：cp .env.example .env（填 FACTORY_CODE / DB_NAME / 密码）
#       ./scripts/init-factory.sh
# 流程：起 MySQL/Redis → 等 MySQL 健康 → 起应用（Flyway 自动迁移）
#       → 等 /actuator/health → 起 Nginx → 冒烟验证
# 管理员与标准包：均由 Flyway 种子自动创建，无需手工步骤——
#   - 管理员 admin/admin123（V1__platform.sql，首登后立即改密）
#   - 方法基线：字典/SOD 判据/参数/15 项检查/模板库（R__*_seed）
#   - 如需带出"源厂界面编辑差异"，登录后用 数据交换 页导出种子包再导入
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

echo "[init] 1/4 等待 MySQL 健康检查通过..."
mysql_ok=0
for _ in $(seq 1 60); do
  if docker compose exec -T mysql mysqladmin ping -h 127.0.0.1 -uroot -p"${DB_ROOT_PWD}" --silent >/dev/null 2>&1; then
    mysql_ok=1
    break
  fi
  sleep 2
done
[ "$mysql_ok" = "1" ] || { echo "[init] 失败：MySQL 120s 内未就绪，查 docker compose logs mysql" >&2; exit 1; }

docker compose up -d app nginx

echo "[init] 2/4 等待应用健康（Flyway 迁移随启动执行，最多 180s）..."
app_ok=0
for _ in $(seq 1 36); do
  if docker compose exec -T app curl -fsS http://127.0.0.1:8080/actuator/health >/dev/null 2>&1; then
    app_ok=1
    break
  fi
  sleep 5
done
[ "$app_ok" = "1" ] || { echo "[init] 失败：应用 180s 内未健康，查 docker compose logs app" >&2; exit 1; }

echo "[init] 3/4 冒烟验证（登录接口 + 种子完整性）"
login_code="$(docker compose exec -T app curl -s -o /dev/null -w '%{http_code}' \
  -X POST http://127.0.0.1:8080/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123"}')"
[ "$login_code" = "200" ] || { echo "[init] 失败：管理员登录返回 ${login_code}" >&2; exit 1; }
dict_count="$(docker compose exec -T mysql sh -c "MYSQL_PWD='${DB_ROOT_PWD}' mysql -uroot ${DB_NAME} -N -e 'SELECT COUNT(*) FROM sys_dict_data'")"
echo "[init]   内置字典 ${dict_count} 条（预期 ≥100，来自 R__dict_seed）"

echo "[init] 4/4 完成：访问 http://<主机>:${HTTP_PORT:-8080}"
echo "[init] 默认账号 admin/admin123——首次登录后请立即修改密码"
echo "[init] 日志：docker compose logs -f app"
