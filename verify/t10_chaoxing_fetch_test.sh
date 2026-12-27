#!/bin/bash
# 智学汇接口自动化测试 — 学习通后端抓取（Cookie 会话 + Jsoup 解析）
# 用法：bash t10_chaoxing_fetch_test.sh [BaseUrl] [学习通Cookie]
#   BaseUrl 默认 http://10.8.0.2:8080
#   学习通Cookie 可选：从浏览器登录后复制的 Cookie 头；不传则只测"未导入会话"的错误路径
BASE="${1:-http://10.8.0.2:8080}"
CX_COOKIE_ARG="${2:-}"
# 第二个参数可直接是 Cookie 串，也可是一个存 Cookie 的文件路径（自动读取，避免命令行转义问题）
if [ -n "$CX_COOKIE_ARG" ] && [ -f "$CX_COOKIE_ARG" ]; then
  CX_COOKIE=$(cat "$CX_COOKIE_ARG" | tr -d '\r\n')
else
  CX_COOKIE="$CX_COOKIE_ARG"
fi
TS=$(date +%H%M%S)
UNAME="cx${TS}"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — 学习通后端抓取"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"抓取测试\"}" >/dev/null
T=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：测试用户注册+登录成功"

echo ""
# 1. 未导入会话时抓取 → 应返回业务失败（code=500，message 提示会话不存在/过期）
echo "-- 会话错误路径 --"
R=$(curl -s -m 15 "$BASE/api/v1/learningpass/chaoxing/courses" -H "$AUTH")
assert_code "未导入会话抓取返回业务失败" 500 "$R"
MSG=$(echo "$R" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).message||"")}catch(e){console.log("")}})')
if echo "$MSG" | grep -q '会话'; then ok "错误信息含'会话'提示: $MSG"; else ng "错误信息未提示会话: $MSG"; fi

# 2. 清除会话应幂等成功
R=$(curl -s -m 15 -X DELETE "$BASE/api/v1/learningpass/chaoxing/session" -H "$AUTH")
assert_code "清除会话幂等成功" 200 "$R"

echo ""
if [ -n "$CX_COOKIE" ]; then
  echo "-- 真实会话路径（已提供 Cookie）--"
  # 用 node 构造 JSON，避免 Cookie 中的引号/反斜杠破坏 JSON
  BODY=$(COOKIE="$CX_COOKIE" node -e 'console.log(JSON.stringify({cookie:process.env.COOKIE,referer:"https://mooc1-1.chaoxing.com/visit/interaction"}))')
  R=$(curl -s -m 15 -X POST "$BASE/api/v1/learningpass/chaoxing/session" -H "$AUTH" \
    -H 'Content-Type: application/json' --data-binary "$BODY")
  assert_code "导入会话 Cookie" 200 "$R"
  R=$(curl -s -m 30 "$BASE/api/v1/learningpass/chaoxing/courses?recursive=false" -H "$AUTH")
  assert_code "抓取根目录课程" 200 "$R"
  SUCCESS=$(echo "$R" | jfield success)
  assert_eq "结果 success=true" "true" "$SUCCESS"
  TOTAL=$(echo "$R" | jfield total)
  echo "  抓取课程数: $TOTAL"
  if [ -n "$TOTAL" ] && [ "$TOTAL" != "0" ]; then ok "课程数>0"; else ng "课程数为0或空（检查 Cookie 是否有效/选择器是否匹配）"; fi
else
  echo "-- 跳过真实抓取（未提供学习通 Cookie）--"
  echo "  如需测真实抓取：bash $0 $BASE '<cookie字符串>' 或 bash $0 $BASE <存有cookie的文件路径>"
fi

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
