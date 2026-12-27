#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — 审核功能（人工/系统/AI）
# 用法：bash t06_audit_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
TS=$(date +%H%M%S)
UNAME="aud${TS}"
UADMIN="t05b111049"
PWD_="testpass123"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }
jcount() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;let a=Array.isArray(d)?d:(d&&d.records)||[];console.log(a.length)}catch(e){console.log(-1)}})'; }
jsource0() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(Array.isArray(d)&&d.length?d[0].source:"")}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — 审核功能（人工/系统/AI）"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先执行 migration_audit.sql 改库、Rebuild Project 并重启"; exit 2; fi

curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"审核测试\"}" >/dev/null
T=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功（普通学生）"

TADMIN=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UADMIN\",\"password\":\"$PWD_\"}" | jtoken)
if [ -z "$TADMIN" ]; then echo "!! 管理员账号 $UADMIN 登录失败（请确认密码为 $PWD_ 且已设 ADMIN）"; exit 1; fi
AADMIN="Authorization: Bearer $TADMIN"
echo "  前置：管理员 $UADMIN 登录成功"

# 建笔记并分享（进入 PENDING）
echo ""
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"offeringId":1,"title":"审核测试笔记","content":"审核流程测试内容","share":true}')
assert_code "创建并分享笔记" 200 "$R"
NID=$(echo "$R"|jfield id)
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_eq "分享后待审核=PENDING" "PENDING" "$(echo "$R"|jfield auditStatus)"

# 1. 普通学生人工审核 → 403（MANUAL 要求 ADMIN）
echo ""
R=$(curl -s -m 15 -X POST "$BASE/api/v1/audit/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"noteId\":$NID,\"decision\":\"APPROVED\",\"source\":\"MANUAL\",\"reason\":\"学生尝试人工审核\"}")
assert_code "学生人工审核被拒(403)" 403 "$R"

# 2. 非法来源 → 6002
R=$(curl -s -m 15 -X POST "$BASE/api/v1/audit/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"noteId\":$NID,\"decision\":\"APPROVED\",\"source\":\"UNKNOWN\"}")
assert_code "非法来源被拒(6002)" 6002 "$R"

# 3. 仍为 PENDING（被拒的审核没有改状态）
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_eq "被拒后仍 PENDING" "PENDING" "$(echo "$R"|jfield auditStatus)"

# 4. 管理员人工审核通过 → 200（MANUAL + ADMIN）
echo ""
R=$(curl -s -m 15 -X POST "$BASE/api/v1/audit/notes" -H "$AADMIN" -H 'Content-Type: application/json' \
  -d "{\"noteId\":$NID,\"decision\":\"APPROVED\",\"source\":\"MANUAL\",\"reason\":\"管理员人工审核通过\"}")
assert_code "管理员人工审核通过" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_eq "审核后状态=APPROVED" "APPROVED" "$(echo "$R"|jfield auditStatus)"

# 5. 重复审核 → 6001
R=$(curl -s -m 15 -X POST "$BASE/api/v1/audit/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"noteId\":$NID,\"decision\":\"REJECTED\",\"source\":\"AI\"}")
assert_code "重复审核被拒(6001)" 6001 "$R"

# 6. 审核记录查询：来源是 MANUAL
R=$(curl -s -m 15 "$BASE/api/v1/audit/notes/$NID/records" -H "$AUTH")
assert_code "查询审核记录" 200 "$R"
assert_eq "记录来源=MANUAL" "MANUAL" "$(echo "$R"|jsource0)"
if [ "$(echo "$R"|jcount)" -ge 1 ]; then ok "审计记录已落库"; else ng "审计记录为空 | 原文=$R"; fi

# 7. 他人现可访问已通过的共享笔记
echo ""
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID" -H "$AUTH")
assert_eq "审核通过后 visibility=SHARED" "SHARED" "$(echo "$R"|jfield visibility)"

# 8. AI 来源：新笔记走 AI 驳回
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"offeringId":1,"title":"AI审核测试","content":"AI 来源审核测试内容","share":true}')
NID2=$(echo "$R"|jfield id)
R=$(curl -s -m 15 -X POST "$BASE/api/v1/audit/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"noteId\":$NID2,\"decision\":\"REJECTED\",\"source\":\"AI\",\"reason\":\"AI 判定内容不宜公开\"}")
assert_code "AI 审核驳回" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/audit/notes/$NID2/records" -H "$AUTH")
assert_eq "记录来源=AI" "AI" "$(echo "$R"|jsource0)"

echo ""
echo " 备注：MANUAL 需 ADMIN 角色（测试用 $UADMIN）；SYSTEM / AI 为内部能力，任意登录用户可触发。"
echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
