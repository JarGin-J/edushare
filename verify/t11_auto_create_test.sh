#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T11 学习通课程自动建课 + 幂等
# 验证用户 2026-12-06 决策：无法匹配的课程按学习通 courseId/clazzId 自动建开课实例并加入。
# 用法：bash t11_auto_create_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
UNAME="t11$(date +%H%M%S)"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jlen() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;if(d&&Array.isArray(d["'"$1"'"]))console.log(d["'"$1"'"].length);else console.log("")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_ge() { local n="$1" e="$2" a="$3"; if [ -n "$a" ] && [ "$a" -ge "$e" ] 2>/dev/null; then ok "$n (实际=$a)"; else ng "$n | 期望>=$e 实际=$a"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T11 自动建课 + 幂等"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先在 IDEA Rebuild Project 并重启 EduShareApplication"; exit 2; fi

curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"T11测试\"}" >/dev/null
LR=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}")
T=$(echo "$LR" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token，登录响应: $LR"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

# 学习通真实抓取并去重后的4门课（courseId=学习通courseId, classId=clazzId）
BODY=$(node -e '
const courses=[
  {courseName:"数据库原理及应用",courseCode:"218915763",classCode:"159164966",semester:"2026秋季",teacherName:"学习通导入"},
  {courseName:"数字多媒体技术",courseCode:"254859478",classCode:"153179087",semester:"2026秋季",teacherName:"学习通导入"},
  {courseName:"Python程序设计",courseCode:"207172240",classCode:"153034149",semester:"2026秋季",teacherName:"学习通导入"},
  {courseName:"计算机网络",courseCode:"254812083",classCode:"153112363",semester:"2026秋季",teacherName:"学习通导入"}
];
console.log(JSON.stringify({source:"LEARNING_PASS",courses}));
')
echo ""
echo "  第一次导入（4门课程库里不存在 → 应自动建课并加入）"
R1=$(curl -s -m 20 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' -d "$BODY")
assert_code "首次导入" 200 "$R1"
assert_ge "自动建课 added>=4" 4 "$(echo "$R1"|jlen added)"
assert_eq "无法匹配 unmatched=0" "0" "$(echo "$R1"|jlen unmatched)"

echo ""
echo "  第二次导入（同样4门 → 应幂等，归入 existing）"
R2=$(curl -s -m 20 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' -d "$BODY")
assert_code "再次导入" 200 "$R2"
assert_ge "幂等 existing>=4" 4 "$(echo "$R2"|jlen existing)"
assert_eq "重复建课 added=0" "0" "$(echo "$R2"|jlen added)"

echo ""
echo "  验证我的课程列表已包含自动建的课"
R3=$(curl -s -m 15 "$BASE/api/v1/courses?page=1&size=20" -H "$AUTH")
assert_code "课程列表" 200 "$R3"
TN=$(echo "$R3" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).data.total||0)}catch(e){console.log(0)}})')
assert_ge "已加入课程 total>=4" 4 "$TN"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" -eq 0 ]
