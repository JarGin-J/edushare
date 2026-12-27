#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T02 课程模块
# 用法：bash t02_course_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
UNAME="t02$(date +%H%M%S)"
PWD_="testpass123"
PASS=0; FAIL=0

# 从 JSON 取 code
jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
# 从 JSON 取 data.token
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
# 取 data.<key> 的数值（如 total）
jnum() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data;console.log(v==null?"":(v["'"$1"'"]===undefined?"":v["'"$1"'"]))}catch(e){console.log("")}})'; }
# 取 data 本身的标量值（data 直接是数字时，如 members 接口）
jscalar() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data;console.log(typeof v==="object"?"":(v===null?"":v))}catch(e){console.log("")}})'; }
# 取 data 数组的长度（data 本身是数组时 key 传空）
jlen() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;if(Array.isArray(d))console.log(d.length);else if(d&&Array.isArray(d["'"$1"'"]))console.log(d["'"$1"'"].length);else console.log("")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }
assert_ge() { local n="$1" e="$2" a="$3"; if [ -n "$a" ] && [ "$a" -ge "$e" ] 2>/dev/null; then ok "$n (实际=$a)"; else ng "$n | 期望>=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T02 课程模块"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

# 连通性
HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先在 IDEA Rebuild Project 并重启 EduShareApplication"; exit 2; fi

# 前置：注册 + 登录
curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"T02测试\"}" >/dev/null
LR=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}")
T=$(echo "$LR" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token，登录响应: $LR"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功，token 已获取"

echo ""
# 1. 新用户课程列表（空）
R=$(curl -s -m 15 "$BASE/api/v1/courses?page=1&size=20" -H "$AUTH")
assert_code "课程列表(新用户)" 200 "$R"
assert_eq "课程列表 total=0" "0" "$(echo "$R"|jnum total)"

# 2. 课程详情（初始化数据 offering id=1）
R=$(curl -s -m 15 "$BASE/api/v1/courses/1" -H "$AUTH")
assert_code "课程详情(id=1)" 200 "$R"

# 3. 课程章节（初始化数据 2 条）
R=$(curl -s -m 15 "$BASE/api/v1/courses/1/chapters" -H "$AUTH")
assert_code "课程章节(id=1)" 200 "$R"
assert_eq "章节数=2" "2" "$(echo "$R"|jlen)"

# 4. 不存在的课程
R=$(curl -s -m 15 "$BASE/api/v1/courses/999999" -H "$AUTH")
assert_code "课程详情(不存在)" 404 "$R"

# 5. 加入课程
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH")
assert_code "加入课程(id=1)" 200 "$R"

# 6. 加入后列表应有 1 条
R=$(curl -s -m 15 "$BASE/api/v1/courses?page=1&size=20" -H "$AUTH")
assert_eq "加入后 total=1" "1" "$(echo "$R"|jnum total)"

# 7. 成员数 >=1
R=$(curl -s -m 15 "$BASE/api/v1/courses/1/members" -H "$AUTH")
assert_code "成员统计(id=1)" 200 "$R"
assert_ge "成员数>=1" 1 "$(echo "$R"|jscalar)"

# 8. 重复加入（幂等）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH")
assert_code "重复加入(幂等)" 200 "$R"

# 9. 退出课程
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/leave" -H "$AUTH")
assert_code "退出课程(id=1)" 200 "$R"

# 10. 退出后列表应为空
R=$(curl -s -m 15 "$BASE/api/v1/courses?page=1&size=20" -H "$AUTH")
assert_eq "退出后 total=0" "0" "$(echo "$R"|jnum total)"

# 11. 再次退出（非成员→2003）
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/leave" -H "$AUTH")
assert_code "重复退出(非成员)" 2003 "$R"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" -eq 0 ] && exit 0 || exit 1
