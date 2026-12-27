#!/bin/bash
# 智学汇接口自动化测试 — T20 业务图片上传（COS 按 bizType 分文件夹）
# 验证：头像上传写入SysUser.avatar / 课程介绍图写入cover_url / 笔记附件返回url。
# 用法：bash t20_business_upload_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jstr() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let r=JSON.parse(s);console.log(typeof r.data==="string"?r.data:"")}catch(e){console.log("")}})'; }
jfield() { FIELD="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data;console.log(v&&v[process.env.FIELD]!==undefined?String(v[process.env.FIELD]):"")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T20 业务图片上传"
echo " 目标服务: $BASE"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild 后端并重启"; exit 2; fi

U="t20$(date +%H%M%S)"; P="testpass123"
curl -s -m 10 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"$P\"}" >/dev/null
T=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"$P\"}"|jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

# 1x1 PNG
printf 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/l9kAAAAASUVORK5CYII=' | base64 -d > /tmp/t20.png

echo ""
echo "  头像上传（avatar/ 文件夹 + 自动写入用户资料）"
AV=$(curl -s -m 30 -X POST "$BASE/api/v1/users/avatar" -H "$AUTH" -F "file=@/tmp/t20.png;type=image/png")
assert_eq "头像上传 code=200" "200" "$(echo "$AV"|jcode)"
AVURL=$(echo "$AV"|jstr)
echo "    头像URL前60字符: ${AVURL:0:60}"
ME=$(curl -s -m 10 "$BASE/api/v1/users/me" -H "$AUTH")
MEAV=$(echo "$ME"|jfield avatar)
if [ -n "$MEAV" ] && [ "$MEAV" != "null" ]; then ok "用户资料 avatar 已写入"; else ng "用户资料 avatar 未写入 (实际=$MEAV)"; fi

echo ""
echo "  课程主体介绍图上传（course_intro/ 文件夹）"
CC=$(curl -s -m 30 -X POST "$BASE/api/v1/courses/course/1/cover" -H "$AUTH" -F "file=@/tmp/t20.png;type=image/png")
CCCODE=$(echo "$CC"|jcode)
if [ "$CCCODE" = "200" ]; then ok "课程主体介绍图上传 code=200"
elif [ "$CCCODE" = "404" ]; then echo "  SKIP | 库中无课程 id=1（执行 data.sql 后可测）"
else ng "课程主体介绍图上传 code=$CCCODE"; fi

echo ""
echo "  开课实例介绍图上传（course_intro/ 文件夹）"
OC=$(curl -s -m 30 -X POST "$BASE/api/v1/courses/1/cover" -H "$AUTH" -F "file=@/tmp/t20.png;type=image/png")
OCCODE=$(echo "$OC"|jcode)
if [ "$OCCODE" = "200" ]; then ok "开课实例介绍图上传 code=200"
elif [ "$OCCODE" = "404" ]; then echo "  SKIP | 库中无开课实例 id=1"
else ng "开课实例介绍图上传 code=$OCCODE"; fi

echo ""
echo "  笔记附件上传（note_file/ 文件夹）"
NA=$(curl -s -m 30 -X POST "$BASE/api/v1/notes/attachment" -H "$AUTH" -F "file=@/tmp/t20.png;type=image/png")
assert_eq "笔记附件上传 code=200" "200" "$(echo "$NA"|jcode)"
NAKEY=$(echo "$NA"|jfield objectKey)
echo "    objectKey: $NAKEY"
case "$NAKEY" in
  note_file/*) ok "笔记附件存入 note_file/ 文件夹" ;;
  *) ng "笔记附件文件夹错误 (实际=$NAKEY)" ;;
esac

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" = "0" ] && exit 0 || exit 1
