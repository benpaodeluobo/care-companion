#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
export LOCAL_MYSQL_TEST=true
export SPRING_DATASOURCE_PASSWORD="${SPRING_DATASOURCE_PASSWORD:-itxuhang}"
if ! command -v mvn >/dev/null 2>&1; then
  echo "错误: 未找到 mvn，请先安装 Maven。" >&2
  exit 1
fi
echo "请确保：1) 本机 MySQL 已建库 care_companion 并已导入 sql/schema.sql；2) Redis 在 localhost:6379 可访问。"
cd "$ROOT/backend"
mvn -B test -Dtest=LocalMysqlSmokeTest
