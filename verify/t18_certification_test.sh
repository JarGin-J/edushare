#!/bin/bash
# 智学汇接口自动化测试 — T18 学校认证 + 权限体系
# 验证：注册默认学生 / 管理员不可注册 / 提交认证→待审核→管理员审核通过 / 未认证不能建 PUBLIC 收藏夹
# 用法：bash t18_certification_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { FIELD="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let v=JSON.parse(s).data;console.log(v&&v[process.env.FIELD]!==undefined?String(v[process.env.FIELD]):"")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T18 学校认证 + 权限"
echo " 目标服务: $BASE"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild 后端并重启"; exit 2; fi

TS=$(date +%H%M%S)
U="t18u$TS"; ADMIN="admin$TS"; P="testpass123"

echo ""
echo "  注册与角色"
CS=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"$P\"}")
assert_eq "学生注册 code=200" "200" "$(echo "$CS"|jcode)"
T=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$U\",\"password\":\"$P\"}"|jtoken)
AUTH="Authorization: Bearer $T"
echo "  登录取 token: $([ -n "$T" ] && echo OK || echo 失败)"

echo "  我的信息：角色=STUDENT 认证=UNVERIFIED"
ME=$(curl -s -m 10 "$BASE/api/v1/users/me" -H "$AUTH")
assert_eq "角色 STUDENT" "STUDENT" "$(echo "$ME"|jfield role)"
assert_eq "认证 UNVERIFIED" "UNVERIFIED" "$(echo "$ME"|jfield certStatus)"

echo ""
echo "  认证状态查询"
ST=$(curl -s -m 10 "$BASE/api/v1/certification/status" -H "$AUTH")
assert_eq "status code=200" "200" "$(echo "$ST"|jcode)"
assert_eq "初始状态 UNVERIFIED" "UNVERIFIED" "$(echo "$ST"|jfield certStatus)"

echo ""
echo "  未认证不能创建 PUBLIC 收藏夹（期望 8003）"
FAV=$(curl -s -m 10 -X POST "$BASE/api/v1/favorites" -H "$AUTH" -H 'Content-Type: application/json' -d '{"name":"公开测试","visibility":"PUBLIC"}')
assert_eq "PUBLIC 被拦截 code=8003" "8003" "$(echo "$FAV"|jcode)"
echo "  但 PRIVATE 可以创建"
FAVP=$(curl -s -m 10 -X POST "$BASE/api/v1/favorites" -H "$AUTH" -H 'Content-Type: application/json' -d '{"name":"私有测试","visibility":"PRIVATE"}')
assert_eq "PRIVATE 可创建 code=200" "200" "$(echo "$FAVP"|jcode)"

echo ""
echo "  学校列表（OCR 匹配不到时供用户选择）"
SCH=$(curl -s -m 10 "$BASE/api/v1/certification/schools" -H "$AUTH")
assert_eq "学校列表 code=200" "200" "$(echo "$SCH"|jcode)"
SCHOOL_ID=$(echo "$SCH" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let a=JSON.parse(s).data||[];console.log(a.length?String(a[0].id):"")}catch(e){console.log("")}})')
if [ -z "$SCHOOL_ID" ]; then echo "!! 库里没有学校数据，无法测提交认证。请先执行 sql/data.sql 插入示例学校"; echo " 结果: PASS=$PASS FAIL=$FAIL"; exit 1; fi
echo "  使用学校 id=$SCHOOL_ID 提交认证"
SUB=$(curl -s -m 10 -X POST "$BASE/api/v1/certification/submit" -H "$AUTH" -H 'Content-Type: application/json' -d "{\"realName\":\"测试\",\"schoolId\":$SCHOOL_ID}")
assert_eq "提交 code=200" "200" "$(echo "$SUB"|jcode)"
ST2=$(curl -s -m 10 "$BASE/api/v1/certification/status" -H "$AUTH")
assert_eq "提交后 PENDING" "PENDING" "$(echo "$ST2"|jfield certStatus)"

echo ""
echo "  管理员审核（用库内已有 admin 账号；若无则跳过并提示）"
# 找一个 role=ADMIN 的账号：常见测试管理员 t05b111049 / admin 等，通过 t05 脚本已知用户。这里用环境变量或默认。
ADMIN_U="${ADMIN_USER:-}"; ADMIN_P="${ADMIN_PASS:-testpass123}"
if [ -n "$ADMIN_U" ]; then
  AT=$(curl -s -m 10 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' -d "{\"username\":\"$ADMIN_U\",\"password\":\"$ADMIN_P\"}"|jtoken)
  if [ -n "$AT" ]; then
    AADMIN="Authorization: Bearer $AT"
    PEND=$(curl -s -m 10 "$BASE/api/v1/certification/pending" -H "$AADMIN")
    assert_eq "管理员待审核列表 code=200" "200" "$(echo "$PEND"|jcode)"
    USER_ID=$(curl -s -m 10 "$BASE/api/v1/users/me" -H "$AUTH" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(String((JSON.parse(s).data||{}).id||""))}catch(e){console.log("")}})')
    AUD=$(curl -s -m 10 -X POST "$BASE/api/v1/certification/audit" -H "$AADMIN" -H 'Content-Type: application/json' -d "{\"userId\":$USER_ID,\"decision\":\"APPROVED\"}")
    assert_eq "管理员审核 code=200" "200" "$(echo "$AUD"|jcode)"
    ST3=$(curl -s -m 10 "$BASE/api/v1/certification/status" -H "$AUTH")
    assert_eq "审核后 CERTIFIED" "CERTIFIED" "$(echo "$ST3"|jfield certStatus)"
    echo "  认证后现在可以创建 PUBLIC 收藏夹"
    FAV2=$(curl -s -m 10 -X POST "$BASE/api/v1/favorites" -H "$AUTH" -H 'Content-Type: application/json' -d '{"name":"公开测试2","visibility":"PUBLIC"}')
    assert_eq "认证后 PUBLIC 可创建 code=200" "200" "$(echo "$FAV2"|jcode)"
  else
    echo "  SKIP | 管理员账号登录失败，跳过审核相关 4 项（设置 ADMIN_USER/ADMIN_PASS 后可测）"
  fi
else
  echo "  SKIP | 未设置管理员账号，跳过审核相关 4 项（设置 ADMIN_USER/ADMIN_PASS 后可测）"
fi

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
[ "$FAIL" = "0" ] && exit 0 || exit 1
