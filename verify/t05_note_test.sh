#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T05 笔记模块
# 用法：bash t05_note_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
TS=$(date +%H%M%S)
UNAME="t05${TS}"
UNAME2="t05b${TS}"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }
jcount() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;let a=Array.isArray(d)?d:(d&&d.records)||[];console.log(a.length)}catch(e){console.log(-1)}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

reg_login() {
  local u="$1"
  curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\",\"nickname\":\"T05测试\"}" >/dev/null
  curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\"}" | jtoken
}

echo "=============================================="
echo " 智学汇接口自动化测试 — T05 笔记模块"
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
# 1. 创建私有笔记
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"offeringId":1,"title":"T05测试笔记","content":"Java 封装继承多态 测试内容","share":false}')
assert_code "创建笔记" 200 "$R"
NID=$(echo "$R"|jfield id)
assert_eq "默认私有 visibility=PRIVATE" "PRIVATE" "$(echo "$R"|jfield visibility)"
assert_eq "初始版本=1" "1" "$(echo "$R"|jfield currentVersion)"

# 2. 详情（自己）
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_code "详情(自己)" 200 "$R"

# 3. 私有笔记他人不可访问
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH2")
assert_code "私有笔记他人访问被拒" 3002 "$R"

# 4. 搜索能搜到自己的笔记
R=$(curl -s -m 15 -G "$BASE/api/v1/notes/search" -H "$AUTH" --data-urlencode "keyword=T05测试笔记")
assert_code "搜索" 200 "$R"
if [ "$(echo "$R"|jcount)" -ge 1 ]; then ok "搜到自己的笔记"; else ng "未搜到自己的笔记 | 原文=$R"; fi

# 5. 修改笔记 → 版本+1
R=$(curl -s -m 15 -X PUT "$BASE/api/v1/notes/$NID" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"title":"T05测试笔记(改)","content":"更新后的内容"}')
assert_code "修改笔记" 200 "$R"
assert_eq "版本递增=2" "2" "$(echo "$R"|jfield currentVersion)"

# 6. 分享 → SHARED/PENDING
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/share" -H "$AUTH")
assert_code "分享笔记" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_eq "分享后 visibility=SHARED" "SHARED" "$(echo "$R"|jfield visibility)"
assert_eq "分享后待审核=PENDING" "PENDING" "$(echo "$R"|jfield auditStatus)"

# 7. 收藏（幂等）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/favorite" -H "$AUTH")
assert_code "收藏" 200 "$R"
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/favorite" -H "$AUTH")
assert_code "重复收藏(幂等)" 200 "$R"
R=$(curl -s -m 15 -X DELETE "$BASE/api/v1/notes/$NID/favorite" -H "$AUTH")
assert_code "取消收藏" 200 "$R"

# 8. 点赞（幂等）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/like" -H "$AUTH")
assert_code "点赞" 200 "$R"
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/like" -H "$AUTH")
assert_code "重复点赞(幂等)" 200 "$R"

# 9. 评论
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/comments" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"content":"T05测试评论"}')
assert_code "添加评论" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID/comments" -H "$AUTH")
assert_code "评论列表" 200 "$R"
if [ "$(echo "$R"|jcount)" -ge 1 ]; then ok "评论列表含该评论"; else ng "评论列表为空 | 原文=$R"; fi

# 10. 删除
R=$(curl -s -m 15 -X DELETE "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_code "删除笔记" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_code "删除后详情不存在" 3001 "$R"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
