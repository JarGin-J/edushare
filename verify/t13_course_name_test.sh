#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T13 课程名显示修复
# 验证：课程列表/详情返回真实 courseName（来自 edu_course），不再把 courseId 数字当标题。
# 用法：bash t13_course_name_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d&&d["'"$1"'"]!=null?d["'"$1"'"]:"")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T13 课程名显示修复"
echo " 目标服务: $BASE"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild 后端并重启"; exit 2; fi

U="t13$(date +%H%M%S)"; P="testpass123"
curl -s -m 10 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"$P\"}" >/dev/null
T=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"$P\"}"|jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

echo ""
echo "  课程1（Java程序设计）详情应返回真实课程名"
D=$(curl -s -m 10 "$BASE/api/v1/courses/1" -H "$AUTH")
NAME=$(echo "$D"|jfield courseName)
assert_eq "详情返回 code=200" "200" "$(echo "$D"|jcode)"
assert_eq "详情 courseName=Java程序设计" "Java程序设计" "$NAME"

echo ""
echo "  加入课程1后，列表首条应带真实课程名"
curl -s -m 10 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH" >/dev/null
L=$(curl -s -m 10 "$BASE/api/v1/courses?page=1&size=20" -H "$AUTH")
LNAME=$(echo "$L"|node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let r=(JSON.parse(s).data||{}).records||[];console.log(r.length?r[0].courseName:"")}catch(e){console.log("")}})')
assert_eq "列表返回 code=200" "200" "$(echo "$L"|jcode)"
assert_eq "列表首条 courseName=Java程序设计" "Java程序设计" "$LNAME"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" -eq 0 ]
