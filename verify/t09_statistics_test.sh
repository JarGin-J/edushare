#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T09 群体统计模块
# 用法：bash t09_statistics_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
TS=$(date +%H%M%S)
UNAME="t09${TS}"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

reg_login() {
  local u="$1"
  curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\",\"nickname\":\"T09测试\"}" >/dev/null
  curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\"}" | jtoken
}

echo "=============================================="
echo " 智学汇接口自动化测试 — T09 群体统计模块"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

T=$(reg_login "$UNAME")
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：测试用户注册+登录成功"

echo ""
# 0. 前置：加入课程 + 创建笔记 + 发起分析（让统计有数据）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH" -H 'Content-Type: application/json' -d '{"joinSource":"MANUAL"}')
assert_code "前置：加入课程1" 200 "$R"
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"offeringId":1,"title":"T09统计测试笔记","content":"继承 多态 封装 统计分析测试内容","share":false}')
NID=$(echo "$R"|jfield id)
if [ -z "$NID" ]; then echo "!! 未取到笔记ID，终止"; exit 1; fi
R=$(curl -s -m 15 -X POST "$BASE/api/v1/ai/notes/$NID/analyze" -H "$AUTH")
assert_code "前置：发起分析" 200 "$R"
TID=$(echo "$R"|jfield taskId)
for i in $(seq 1 20); do
  ST=$(curl -s -m 15 "$BASE/api/v1/ai/tasks/$TID" -H "$AUTH" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).status||"")}catch(e){console.log("")}})')
  [ "$ST" = "SUCCESS" ] && break
  sleep 0.3
done
assert_eq "前置：分析完成" "SUCCESS" "$ST"

# 1. 个人统计
echo ""
R=$(curl -s -m 15 "$BASE/api/v1/statistics/personal" -H "$AUTH")
assert_code "个人统计" 200 "$R"
TN=$(echo "$R"|jfield totalNotes)
if [ -n "$TN" ] && [ "$TN" -ge 1 ] 2>/dev/null; then ok "笔记总数≥1: $TN"; else ng "笔记总数异常: $TN"; fi
DISC=$(echo "$R"|jfield disclaimer)
if [ -n "$DISC" ]; then ok "个人统计含免责声明"; else ng "个人统计缺免责声明"; fi
RESULT=$(echo "$R" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{let d=JSON.parse(s).data||{};console.log([d.knowledgeCoverage!=null,d.weakPoints!=null,d.trend!=null,d.suggestions!=null].join(","))})')
assert_eq "个人统计字段齐全" "true,true,true,true" "$RESULT"

# 2. 群体统计（人数不足5，细分数据应为空）
R=$(curl -s -m 15 "$BASE/api/v1/statistics/courses/1/group" -H "$AUTH")
assert_code "课程群体统计" 200 "$R"
PC=$(echo "$R"|jfield participantCount)
if [ -n "$PC" ] && [ "$PC" -ge 1 ] 2>/dev/null; then ok "参与人数≥1: $PC"; else ng "参与人数异常: $PC"; fi
NC=$(echo "$R"|jfield noteCount)
if [ -n "$NC" ] && [ "$NC" -ge 1 ] 2>/dev/null; then ok "笔记数≥1: $NC"; else ng "笔记数异常: $NC"; fi
# 人数不足时 distribution/weakPoints 应为空对象，不泄露细分
if [ "${PC:-0}" -lt 5 ] 2>/dev/null; then
  DIST=$(echo "$R" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{let d=JSON.parse(s).data||{};console.log(Object.keys(d.knowledgeDistribution||{}).length)})')
  assert_eq "样本不足不下发细分数据" "0" "$DIST"
fi

# 3. 异常：不存在的课程（无成员）
R=$(curl -s -m 15 "$BASE/api/v1/statistics/courses/999999/group" -H "$AUTH")
assert_code "不存在的课程群体统计(2003)" 2003 "$R"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
