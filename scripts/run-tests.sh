#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
if ! command -v mvn >/dev/null 2>&1; then
  echo "错误: 未找到 mvn，请先安装 Maven 或将 mvn 加入 PATH。" >&2
  exit 1
fi
cd "$ROOT/backend"
mvn -B test
cd "$ROOT/frontend-admin"
npm ci
npm test
npm run build
echo "全部测试与构建完成。"
