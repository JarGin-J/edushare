#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T03 学习通导入模块
# 用法：bash t03_learningpass_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
UNAME="t03$(date +%H%M%S)"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
# data 数组按条件过滤计数：字段=值
jcount() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let a=JSON.parse(s).data;if(!Array.isArray(a)){console.log(-1);return}let k="'"$1"'",v="'"$2"'";console.log(v===""?a.length:a.filter(x=>String(x[k])===v).length)}catch(e){console.log(-1)}})'; }
# data 对象里某数组字段的长度（ImportResultDTO.added 等）
jarrlen() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;let a=d&&d["'"$1"'"];console.log(Array.isArray(a)?a.length:-1)}catch(e){console.log(-1)}})'; }
# data 对象里某标量字段
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }
assert_ge() { local n="$1" e="$2" a="$3"; if [ -n "$a" ] && [ "$a" -ge "$e" ] 2>/dev/null; then ok "$n (实际=$a)"; else ng "$n | 期望>=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T03 学习通导入模块"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"T03测试\"}" >/dev/null
LR=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}")
T=$(echo "$LR" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token，登录响应: $LR"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功，token 已获取"

echo ""
# 1. 唯一匹配：学校+学期+课程名 → offering 1
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/match" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"schoolName":"示例大学","semester":"2026秋季","courseName":"Java程序设计"}]}')
assert_code "匹配(唯一)" 200 "$R"
assert_eq "唯一匹配 UNIQUE 数=1" "1" "$(echo "$R"|jcount matchType UNIQUE)"

# 2. 歧义：仅课程名（不同学期两个实例）→ 多个候选 AMBIGUOUS
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/match" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"courseName":"Java程序设计"}]}')
assert_code "匹配(歧义)" 200 "$R"
assert_ge "歧义候选 AMBIGUOUS>=2" 2 "$(echo "$R"|jcount matchType AMBIGUOUS)"

# 3. 无法匹配：不存在的学校
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/match" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"schoolName":"不存在大学","courseName":"Java程序设计"}]}')
assert_code "匹配(无学校)" 200 "$R"
assert_eq "无法匹配 NONE 数=1" "1" "$(echo "$R"|jcount matchType NONE)"

# 4. 课程编号匹配：JAVA001（两学期同编号 → 歧义，验证不按名称合并）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/match" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"courseCode":"JAVA001"}]}')
assert_code "匹配(课程编号)" 200 "$R"
assert_ge "编号候选 AMBIGUOUS>=2" 2 "$(echo "$R"|jcount matchType AMBIGUOUS)"

# 5. 导入：唯一匹配自动加入 → added=1，写任务
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"schoolName":"示例大学","semester":"2026秋季","courseName":"Java程序设计"}]}')
assert_code "导入(唯一匹配)" 200 "$R"
assert_eq "导入 added=1" "1" "$(echo "$R"|jarrlen added)"
TASKID=$(echo "$R"|jfield taskId)
if [ -n "$TASKID" ] && [ "$TASKID" != "0" ]; then ok "生成同步任务 taskId=$TASKID"; else ng "生成同步任务 | taskId=$TASKID"; fi

# 6. 再次导入同一课程 → existing=1（幂等识别已有）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"schoolName":"示例大学","semester":"2026秋季","courseName":"Java程序设计"}]}')
assert_code "导入(重复)" 200 "$R"
assert_eq "重复导入 existing=1" "1" "$(echo "$R"|jarrlen existing)"

# 7. 导入无法匹配的课程 → 当前策略自动建课并加入，归入 added（unmatched=0）
#    历史版本曾返回 unmatched=1；用户确认"自动建课并加入"后行为变更，故改断言为 added>=1。
R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"courses":[{"schoolName":"不存在大学","courseName":"Java程序设计"}]}')
assert_code "导入(无法匹配→自动建课)" 200 "$R"
assert_ge "自动建课 added>=1" 1 "$(echo "$R"|jarrlen added)"

# 8. 查看同步任务详情
if [ -n "$TASKID" ] && [ "$TASKID" != "0" ]; then
  R=$(curl -s -m 15 "$BASE/api/v1/learningpass/tasks/$TASKID" -H "$AUTH")
  assert_code "查看同步任务" 200 "$R"
fi

# 9. 同步历史列表
R=$(curl -s -m 15 "$BASE/api/v1/learningpass/tasks" -H "$AUTH")
assert_code "同步历史" 200 "$R"
assert_ge "历史任务数>=2" 2 "$(echo "$R"|jcount source '' )"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
