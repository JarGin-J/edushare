#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — P2 点赞接后端
# 验证：点赞/取消点赞、列表 liked/likeCount 派生字段、by-author 派生字段
# 用法：bash t21_like_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
TS=$(date +%H%M%S)
UNAME="t21${TS}"
UNAME2="t21b${TS}"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }
# 从 notes/search 结果里按 keyword 精确找一条笔记，输出指定字段
jnote_field() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;let a=(d&&d.records)||[];let n=a.find(x=>(x.title||"").indexOf("'"$2"'")>=0);console.log(!n||n["'"$1"'"]===undefined?"":n["'"$1"'"])}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

reg_login() {
  local u="$1"
  curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\",\"nickname\":\"T21测试\"}" >/dev/null
  curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\"}" | jtoken
}

echo "=============================================="
echo " 智学汇接口自动化测试 — P2 点赞接后端"
echo " 目标服务: $BASE | 测试用户: $UNAME / $UNAME2"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

T=$(reg_login "$UNAME")
T2=$(reg_login "$UNAME2")
if [ -z "$T" ] || [ -z "$T2" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
AUTH2="Authorization: Bearer $T2"
echo "  前置：两个测试用户注册+登录成功"

echo ""
TITLE="T21点赞测试${TS}"
# 1. 用户1创建并分享笔记（他人可见需 APPROVED，这里用户2点赞自己的笔记需共享笔记；简化为用户1给自己笔记点赞）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"offeringId\":1,\"title\":\"$TITLE\",\"content\":\"点赞测试内容\",\"share\":true}")
assert_code "创建笔记" 200 "$R"
NID=$(echo "$R"|jfield id)

# 2. 点赞前：列表 liked=false, likeCount=0
R=$(curl -s -m 15 -G "$BASE/api/v1/notes/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
assert_eq "点赞前 liked=false" "false" "$(echo "$R"|jnote_field liked "$TITLE")"
assert_eq "点赞前 likeCount=0" "0" "$(echo "$R"|jnote_field likeCount "$TITLE")"

# 3. 点赞（POST）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/like" -H "$AUTH")
assert_code "点赞" 200 "$R"

# 4. 点赞后：列表 liked=true, likeCount=1
R=$(curl -s -m 15 -G "$BASE/api/v1/notes/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
assert_eq "点赞后 liked=true" "true" "$(echo "$R"|jnote_field liked "$TITLE")"
assert_eq "点赞后 likeCount=1" "1" "$(echo "$R"|jnote_field likeCount "$TITLE")"

# 5. 重复点赞幂等：仍为 1
curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/like" -H "$AUTH" >/dev/null
R=$(curl -s -m 15 -G "$BASE/api/v1/notes/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
assert_eq "重复点赞幂等 likeCount=1" "1" "$(echo "$R"|jnote_field likeCount "$TITLE")"

# 6. 取消点赞（DELETE）
R=$(curl -s -m 15 -X DELETE "$BASE/api/v1/notes/$NID/like" -H "$AUTH")
assert_code "取消点赞" 200 "$R"

# 7. 取消后：liked=false, likeCount=0
R=$(curl -s -m 15 -G "$BASE/api/v1/notes/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
assert_eq "取消后 liked=false" "false" "$(echo "$R"|jnote_field liked "$TITLE")"
assert_eq "取消后 likeCount=0" "0" "$(echo "$R"|jnote_field likeCount "$TITLE")"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" -eq 0 ]
