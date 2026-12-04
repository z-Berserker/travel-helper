#!/bin/bash
# ============================================
#  文旅Demo 本地启动脚本 (Linux/Mac)
#  自动加载 scripts/.env.local 环境变量
# ============================================

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
ENV_FILE="$SCRIPT_DIR/scripts/.env.local"

if [ ! -f "$ENV_FILE" ]; then
    echo "[错误] 未找到 scripts/.env.local"
    echo "[提示] 请先复制: cp scripts/.env.local.example scripts/.env.local"
    echo "[提示] 然后填入真实密钥值"
    exit 1
fi

# 加载环境变量
set -a
source "$ENV_FILE"
set +a

echo "[OK] 环境变量已加载"
echo "  AMAP_KEY=${AMAP_KEY:0:8}..."
echo "  MEITUAN_TOKEN=${MEITUAN_TOKEN:0:8}..."
echo "  DB_HOST=$DB_HOST"

# 启动后端
echo ""
echo "[启动] 后端服务 (端口8080)..."
cd "$SCRIPT_DIR/backend"
./mvnw spring-boot:run
