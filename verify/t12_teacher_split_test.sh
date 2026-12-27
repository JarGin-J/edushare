#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T12 教师名拆分建课
# 验证用户 2026-12-06 决策：教师名按顿号拆分，每位老师单独建一门课（独立开课实例），课程名复用同一门。
# 用法：bash t12_teacher_split_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
UNAME="t12$(date +%H%M%S)"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jlen() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;if(d&&Array.isArray(d["'"$1"'"]))console.log(d["'"$1"'"].length);else console.log("")}catch(e){console.log("")}})'; }
# 取 added 列表里所有 teacherName，逗号拼接
jteachers() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log((d.added||[]).map(x=>x.teacherName).join("|"))}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }
assert_ge() { local n="$1" e="$2" a="$3"; if [ -n "$a" ] && [ "$a" -ge "$e" ] 2>/dev/null; then ok "$n (实际=$a)"; else ng "$n | 期望>=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T12 教师名拆分建课"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先在 IDEA Rebuild Project 并重启 EduShareApplication"; exit 2; fi

curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"T12测试\"}" >/dev/null
LR=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}")
T=$(echo "$LR" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token，登录响应: $LR"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功"

# 用真实教师名格式：顿号分隔多位老师 + 末尾"等"，去掉"等"后应拆成 5 位老师
CID="TSPLIT$(date +%H%M%S)"
TEACHER="罗佳、杨菊英、薛丽莹、代博、段鹏等"
BODY=$(node -e '
const [cid,teacher]=process.argv.slice(1);
console.log(JSON.stringify({source:"LEARNING_PASS",courses:[
  {courseName:"教师拆分测试课程",courseCode:cid,classCode:"CLASS001",semester:"2026秋季",teacherName:teacher}
]}));
' "$CID" "$TEACHER")

echo ""
echo "  首次导入（1门课 × 5位老师 → 应建 5 个开课实例）"
R1=$(curl -s -m 20 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' -d "$BODY")
assert_code "首次导入" 200 "$R1"
assert_eq "拆分成5位老师 added=5" "5" "$(echo "$R1"|jlen added)"
TEACH=$(echo "$R1"|jteachers)
echo "    added 教师: $TEACH"
case "$TEACH" in
  *"罗佳"*|*"杨菊英"*) ok "已按顿号拆出多个老师" ;;
  *) ng "教师名未按顿号拆分: $TEACH" ;;
esac
case "$TEACH" in
  *"等"*) ng "末尾的『等』未去除: $TEACH" ;;
  *) ok "已去除末尾的『等』" ;;
esac

echo ""
echo "  二次导入（同样数据 → 应幂等，不再重复建课）"
R2=$(curl -s -m 20 -X POST "$BASE/api/v1/learningpass/import" -H "$AUTH" -H 'Content-Type: application/json' -d "$BODY")
assert_code "再次导入" 200 "$R2"
assert_eq "幂等 added=0" "0" "$(echo "$R2"|jlen added)"
assert_ge "已有 existing>=5" 5 "$(echo "$R2"|jlen existing)"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" -eq 0 ]
