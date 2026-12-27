#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T14 课程库加入状态
# 验证：GET /courses/all 返回全部课程并标注 joined（已加入 true / 未加入 false），供 App 绿点/红点区分。
# 用法：bash t14_course_joined_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
# 取某课程 id 的 joined 值（用环境变量传 id，避免 shell 引号拼接错误）
joined_of() { CID="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let r=(JSON.parse(s).data||{}).records||[];let c=r.find(x=>x.id===Number(process.env.CID));console.log(c?String(c.joined):"MISSING")}catch(e){console.log("ERR")}})'; }
# 首条是否已带 joined 字段（区分 true/false 都算有，undefined 算无）
has_joined_field() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let r=(JSON.parse(s).data||{}).records||[];console.log(r.length && typeof r[0].joined==="boolean" ? "YES":"NO")}catch(e){console.log("NO")}})'; }
course_name() { CID="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let r=(JSON.parse(s).data||{}).records||[];let c=r.find(x=>x.id===Number(process.env.CID));console.log(c&&c.courseName?c.courseName:"")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T14 课程库加入状态"
echo " 目标服务: $BASE"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild 后端并重启"; exit 2; fi

U="t14$(date +%H%M%S)"; P="testpass123"
curl -s -m 10 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"$P\"}" >/dev/null
T=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"$P\"}"|jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

echo ""
echo "  全部课程列表（含 joined 标记）"
A1=$(curl -s -m 10 "$BASE/api/v1/courses/all?page=1&size=100" -H "$AUTH")
assert_eq "全部课程 code=200" "200" "$(echo "$A1"|jcode)"
assert_eq "记录带 joined 布尔字段" "YES" "$(echo "$A1"|has_joined_field)"
assert_eq "课程1 courseName=Java程序设计" "Java程序设计" "$(echo "$A1"|course_name 1)"
assert_eq "未加入时课程1 joined=false" "false" "$(echo "$A1"|joined_of 1)"

echo ""
echo "  加入课程1后 joined 应变 true"
curl -s -m 10 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH" >/dev/null
A2=$(curl -s -m 10 "$BASE/api/v1/courses/all?page=1&size=100" -H "$AUTH")
assert_eq "加入后课程1 joined=true" "true" "$(echo "$A2"|joined_of 1)"

echo ""
echo "  退出课程1后 joined 应变回 false"
curl -s -m 10 -X POST "$BASE/api/v1/courses/1/leave" -H "$AUTH" >/dev/null
A3=$(curl -s -m 10 "$BASE/api/v1/courses/all?page=1&size=100" -H "$AUTH")
assert_eq "退出后课程1 joined=false" "false" "$(echo "$A3"|joined_of 1)"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" -eq 0 ]
