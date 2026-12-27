#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T07 AI 分析模块
# 用法：bash t07_ai_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
TS=$(date +%H%M%S)
UNAME="t07${TS}"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }
jstatus() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log((d&&d.status)||"")}catch(e){console.log("")}})'; }
jcount() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;let a=Array.isArray(d)?d:(d&&d.records)||[];console.log(a.length)}catch(e){console.log(-1)}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

reg_login() {
  local u="$1"
  curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\",\"nickname\":\"T07测试\"}" >/dev/null
  curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\"}" | jtoken
}

echo "=============================================="
echo " 智学汇接口自动化测试 — T07 AI 分析模块"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

T=$(reg_login "$UNAME")
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：测试用户注册+登录成功"

echo ""
# 0. 先加入课程1，确保群体分析有成员
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH" -H 'Content-Type: application/json' -d '{"joinSource":"MANUAL"}')
assert_code "前置：加入课程1" 200 "$R"

# 1. 创建笔记（作为分析素材）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"offeringId":1,"title":"T07分析测试笔记","content":"Java 封装 继承 多态 是面向对象三大特性。封装隐藏内部细节，继承实现代码复用，多态支持运行时动态绑定。","share":false}')
assert_code "创建笔记" 200 "$R"
NID=$(echo "$R"|jfield id)
if [ -z "$NID" ]; then echo "!! 未取到笔记ID，终止"; exit 1; fi

# 2. 发起异步分析
R=$(curl -s -m 15 -X POST "$BASE/api/v1/ai/notes/$NID/analyze" -H "$AUTH")
assert_code "发起异步分析" 200 "$R"
TID=$(echo "$R"|jfield taskId)
if [ -z "$TID" ]; then echo "!! 未取到 taskId，终止"; exit 1; fi
echo "  任务ID: $TID"

# 3. 轮询任务状态直到 SUCCESS（异步执行）
STATUS=""
for i in $(seq 1 20); do
  R=$(curl -s -m 15 "$BASE/api/v1/ai/tasks/$TID" -H "$AUTH")
  STATUS=$(echo "$R"|jstatus)
  if [ "$STATUS" = "SUCCESS" ] || [ "$STATUS" = "FAILED" ]; then break; fi
  sleep 0.3
done
assert_eq "任务执行状态=SUCCESS" "SUCCESS" "$STATUS"

# 4. 同一版本重复提交应复用任务（幂等，taskId 不变）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/ai/notes/$NID/analyze" -H "$AUTH")
assert_code "重复提交分析" 200 "$R"
assert_eq "幂等：taskId 复用" "$TID" "$(echo "$R"|jfield taskId)"

# 5. 查询分析结果（结构化 JSON）
echo ""
R=$(curl -s -m 15 "$BASE/api/v1/ai/notes/$NID/result" -H "$AUTH")
assert_code "查询分析结果" 200 "$R"
MNAME=$(echo "$R"|jfield modelName)
if [ -n "$MNAME" ]; then ok "结果含模型名: $MNAME"; else ng "结果缺模型名"; fi
RESULT=$(echo "$R" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{let d=JSON.parse(s).data||{};console.log([d.summary!=null,d.knowledgePoints!=null,d.possibleErrors!=null,d.suggestions!=null].join(","))})')
assert_eq "结果契约字段齐全" "true,true,true,true" "$RESULT"

# 6. 个人学习报告（含免责声明）
R=$(curl -s -m 15 "$BASE/api/v1/ai/personal/report" -H "$AUTH")
assert_code "个人学习报告" 200 "$R"
DISC=$(echo "$R"|jfield disclaimer)
if [ -n "$DISC" ]; then ok "个人报告含免责声明"; else ng "个人报告缺免责声明"; fi

# 7. 课程群体分析（样本量校验，min-participants=5，当前不足）
R=$(curl -s -m 15 "$BASE/api/v1/ai/courses/1/insight" -H "$AUTH")
assert_code "课程群体分析" 200 "$R"
ASSERT_VAL=$(echo "$R"|node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{let d=JSON.parse(s).data||{};console.log(d.participantCount>=5?"false":"true")})')
assert_eq "样本量不足标记" "$ASSERT_VAL" "$(echo "$R"|node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{console.log((JSON.parse(s).data||{}).insufficientSample)})')"
PC=$(echo "$R"|jfield participantCount)
if [ -n "$PC" ] && [ "$PC" -ge 1 ] 2>/dev/null; then ok "展示参与人数: $PC"; else ng "参与人数异常: $PC"; fi

# 8. 异常路径：不存在的笔记分析
R=$(curl -s -m 15 -X POST "$BASE/api/v1/ai/notes/999999/analyze" -H "$AUTH")
assert_code "不存在的笔记分析(3001)" 3001 "$R"

# 9. 异常路径：不存在的任务
R=$(curl -s -m 15 "$BASE/api/v1/ai/tasks/999999" -H "$AUTH")
assert_code "不存在的任务(4001)" 4001 "$R"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
