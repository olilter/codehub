#!/usr/bin/env bash
# CodeHub 演示数据种子脚本（Git Bash / Linux / macOS）
# 前置：后端已在 8080 运行，MySQL 已初始化 schema.sql
# 作用：注册演示账号 alice/bob，alice 创建公开 demo 仓库（含 README 初始提交）。
# 幂等：已存在的账号/仓库会跳过并提示。
set -u
BASE="${CODEHUB_API:-http://localhost:8080/api}"

jget() { python -c "import json,sys;d=json.load(sys.stdin);print(d$1)" 2>/dev/null; }

login() {
  curl -s -X POST "$BASE/auth/login" -H "Content-Type: application/json" \
    --data-binary "{\"username\":\"$1\",\"password\":\"$2\"}" | jget "['data']['token']"
}

register_or_login() {
  local user="$1" pass="$2" nick="$3"
  local tok
  tok=$(login "$user" "$pass")
  if [ -n "$tok" ] && [ "$tok" != "None" ]; then
    echo "已存在：$user（登录成功，跳过注册）"
    echo "$tok"
    return
  fi
  curl -s -X POST "$BASE/auth/register" -H "Content-Type: application/json" \
    --data-binary "{\"username\":\"$user\",\"password\":\"$pass\",\"nickname\":\"$nick\"}" >/dev/null
  echo "已注册：$user" >&2
  login "$user" "$pass"
}

ALICE_TOKEN=$(register_or_login alice alice123 Alice 2>/dev/null | tail -1)
BOB_TOKEN=$(register_or_login bob bob12345 Bob 2>/dev/null | tail -1)

# alice 创建 demo 仓库（公开，带 README）；同名存在则忽略错误
curl -s -X POST "$BASE/repos" -H "Authorization: Bearer $ALICE_TOKEN" \
  -H "Content-Type: application/json" \
  --data-binary '{"name":"demo","description":"CodeHub 演示仓库","isPublic":true,"initReadme":true}' >/dev/null
echo "demo 仓库就绪（同名存在时跳过）"

# bob 加入 demo 为 DEVELOPER（已是成员则忽略）
DEMO_ID=$(curl -s "$BASE/repos" -H "Authorization: Bearer $ALICE_TOKEN" \
  | python -c "import json,sys;d=json.load(sys.stdin)['data'];print(next((r['id'] for r in d if r['name']=='demo'),''))" 2>/dev/null)
if [ -n "$DEMO_ID" ]; then
  curl -s -X POST "$BASE/repos/$DEMO_ID/members" -H "Authorization: Bearer $ALICE_TOKEN" \
    -H "Content-Type: application/json" --data-binary '{"username":"bob","role":"DEVELOPER"}' >/dev/null
  echo "bob 已加入 demo（重复执行无害）"
fi

echo "完成。演示账号：alice/alice123（拥有者）、bob/bob12345（开发者）"
