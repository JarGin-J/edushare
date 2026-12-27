#!/bin/bash
# 智学汇接口自动化测试 — T19 统一对象存储模块
# 验证：/storage/status 引擎状态；上传→查询→签名URL→预览→删除全流程。
# 用法：bash t19_storage_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { FIELD="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data;console.log(v&&v[process.env.FIELD]!==undefined?String(v[process.env.FIELD]):"")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T19 统一对象存储"
echo " 目标服务: $BASE"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild 后端并重启、并执行 migration_storage_object.sql"; exit 2; fi

U="t19$(date +%H%M%S)"; P="testpass123"
curl -s -m 10 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"$P\"}" >/dev/null
T=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"$P\"}"|jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

echo ""
echo "  引擎状态"
S=$(curl -s -m 10 "$BASE/api/v1/storage/status" -H "$AUTH")
assert_eq "status code=200" "200" "$(echo "$S"|jcode)"
echo "    provider=$(echo "$S"|jfield provider) backend=$(echo "$S"|jfield backend) cosConfigured=$(echo "$S"|jfield cosConfigured)"

echo ""
echo "  上传最小 PNG（multipart）"
# 1x1 透明 PNG
printf 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l9kAAAAASUVORK5CYII=' | base64 -d > /tmp/t19.png
UP=$(curl -s -m 30 -X POST "$BASE/api/v1/storage/upload?bizType=other" -H "$AUTH" -F "file=@/tmp/t19.png;type=image/png")
assert_eq "上传 code=200" "200" "$(echo "$UP"|jcode)"
OID=$(echo "$UP"|jfield id)
echo "    对象 id=$OID backend=$(echo "$UP"|jfield backend)"

echo ""
echo "  查询对象信息"
G=$(curl -s -m 10 "$BASE/api/v1/storage/objects/$OID" -H "$AUTH")
assert_eq "查询 code=200" "200" "$(echo "$G"|jcode)"

echo ""
echo "  生成签名 URL"
URL=$(curl -s -m 10 "$BASE/api/v1/storage/objects/$OID/url?expireSeconds=300" -H "$AUTH")
assert_eq "签名URL code=200" "200" "$(echo "$URL"|jcode)"

echo ""
echo "  内联预览（HTTP 200）"
PVC=$(curl -s -m 10 -o /dev/null -w "%{http_code}" "$BASE/api/v1/storage/objects/$OID/preview" -H "$AUTH")
assert_eq "预览 HTTP=200" "200" "$PVC"

echo ""
echo "  删除对象"
D=$(curl -s -m 10 -X DELETE "$BASE/api/v1/storage/objects/$OID" -H "$AUTH")
assert_eq "删除 code=200" "200" "$(echo "$D"|jcode)"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" = "0" ] && exit 0 || exit 1
