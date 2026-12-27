#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T17 图片 OCR 识别模块
# 验证：GET /ocr/status 引擎状态；POST /ocr/recognize 本地识别与错误码。
# 说明：本地识别需要 tessdata 训练数据；缺数据时 status 会显示 OK/缺失，recognize 返回 7001。
# 用法：bash t17_ocr_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
json_field() { FIELD="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data;console.log(v&&v[process.env.FIELD]!==undefined?String(v[process.env.FIELD]):"")}catch(e){console.log("")}})'; }
json_obj_has() { KEY="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data||{};console.log(Object.prototype.hasOwnProperty.call(v,process.env.KEY)?"YES":"NO")}catch(e){console.log("NO")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T17 图片 OCR 识别模块"
echo " 目标服务: $BASE"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild 后端并重启"; exit 2; fi

U="t17$(date +%H%M%S)"; P="testpass123"
curl -s -m 10 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"$P\"}" >/dev/null
T=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"$P\"}"|jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

echo ""
echo "  引擎状态诊断"
S=$(curl -s -m 10 "$BASE/api/v1/ocr/status" -H "$AUTH")
assert_eq "status code=200" "200" "$(echo "$S"|jcode)"
assert_eq "status 含 localAvailable" "YES" "$(echo "$S"|json_obj_has localAvailable)"
assert_eq "status 含 apiAvailable" "YES" "$(echo "$S"|json_obj_has apiAvailable)"
echo "    策略=$(echo "$S"|json_field strategy) 本地=$(echo "$S"|json_field localAvailable) API=$(echo "$S"|json_field apiAvailable)"

echo ""
echo "  本地识别（无图片应返回 7003）"
BAD=$(curl -s -m 10 -X POST "$BASE/api/v1/ocr/recognize" -H "$AUTH" -H 'Content-Type: application/json' -d '{}')
assert_eq "空图片 code=7003" "7003" "$(echo "$BAD"|jcode)"

echo ""
echo "  非法 base64（应返回 7003）"
BAD2=$(curl -s -m 10 -X POST "$BASE/api/v1/ocr/recognize" -H "$AUTH" -H 'Content-Type: application/json' -d '{"imageBase64":"!!!not-base64!!!"}')
assert_eq "非法base64 code=7003" "7003" "$(echo "$BAD2"|jcode)"

echo ""
echo "  API 未配置时显式报错（应返回 7004 或成功，不出现 500）"
API=$(curl -s -m 20 -X POST "$BASE/api/v1/ocr/recognize" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"imageBase64":"data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l9kAAAAASUVORK5CYII=","engine":"api"}')
ACODE=$(echo "$API"|jcode)
if [ "$ACODE" = "7004" ] || [ "$ACODE" = "200" ]; then ok "API通道未配置显式报错或可识别 ($ACODE)"; else ng "API通道 | 期望7004或200 实际=$ACODE"; fi

echo ""
echo "  本地识别最小 PNG（有训练数据应 200；无训练数据应 7001）"
LOC=$(curl -s -m 30 -X POST "$BASE/api/v1/ocr/recognize" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"imageBase64":"data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l9kAAAAASUVORK5CYII=","engine":"local"}')
LCODE=$(echo "$LOC"|jcode)
if [ "$LCODE" = "200" ] || [ "$LCODE" = "7001" ]; then ok "本地通道状态正常 ($LCODE)"; else ng "本地通道 | 期望200或7001 实际=$LCODE"; fi

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" = "0" ] && exit 0 || exit 1
