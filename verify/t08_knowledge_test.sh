#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T08 长期知识库模块
# 用法：bash t08_knowledge_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
TS=$(date +%H%M%S)
UNAME="t08${TS}"
UADMIN="t05b111049"
PWD_="testpass123"
TITLE="T08入库测试笔记$TS"
PASS=0; FAIL=0

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }
jcount() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;let a=Array.isArray(d)?d:(d&&d.records)||[];console.log(a.length)}catch(e){console.log(-1)}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

reg_login() {
  local u="$1"
  curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\",\"nickname\":\"T08测试\"}" >/dev/null
  curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$u\",\"password\":\"$PWD_\"}" | jtoken
}

echo "=============================================="
echo " 智学汇接口自动化测试 — T08 长期知识库模块"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

T=$(reg_login "$UNAME")
TADMIN=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UADMIN\",\"password\":\"$PWD_\"}" | jtoken)
if [ -z "$T" ] || [ -z "$TADMIN" ]; then echo "!! 未取到 token"; exit 1; fi
AUTH="Authorization: Bearer $T"
AADMIN="Authorization: Bearer $TADMIN"
echo "  前置：普通用户 + 管理员登录成功"

echo ""
# 0. 前置：加入课程 + 创建笔记并分享
R=$(curl -s -m 15 -X POST "$BASE/api/v1/courses/1/join" -H "$AUTH" -H 'Content-Type: application/json' -d '{"joinSource":"MANUAL"}')
assert_code "前置：加入课程1" 200 "$R"

R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d "{\"offeringId\":1,\"title\":\"$TITLE\",\"content\":\"封装 继承 多态 面向对象三大特性 长期保存测试\",\"share\":true}")
assert_code "前置：创建并分享笔记" 200 "$R"
NID=$(echo "$R"|jfield id)
if [ -z "$NID" ]; then echo "!! 未取到笔记ID，终止"; exit 1; fi

# 管理员审核通过，使其可入库
R=$(curl -s -m 15 -X POST "$BASE/api/v1/audit/notes" -H "$AADMIN" -H 'Content-Type: application/json' \
  -d "{\"noteId\":$NID,\"decision\":\"APPROVED\",\"source\":\"MANUAL\",\"reason\":\"T08入库测试\"}")
assert_code "前置：管理员审核通过" 200 "$R"

# 1. 入库（FR-048）
echo ""
R=$(curl -s -m 15 -X POST "$BASE/api/v1/knowledge/ingest?noteId=$NID" -H "$AUTH")
assert_code "合规笔记入库" 200 "$R"
KID=$(echo "$R"|jfield id)
if [ -z "$KID" ]; then echo "!! 未取到知识ID，终止"; exit 1; fi
assert_eq "入库状态 ACTIVE" "ACTIVE" "$(echo "$R"|jfield status)"
assert_eq "入库审核 APPROVED" "APPROVED" "$(echo "$R"|jfield auditStatus)"

# 2. 幂等：重复入库返回同一条
R=$(curl -s -m 15 -X POST "$BASE/api/v1/knowledge/ingest?noteId=$NID" -H "$AUTH")
assert_code "重复入库" 200 "$R"
assert_eq "幂等：知识ID复用" "$KID" "$(echo "$R"|jfield id)"

# 3. 检索（keyword）
R=$(curl -s -m 15 -G "$BASE/api/v1/knowledge/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
assert_code "知识检索(keyword)" 200 "$R"
if [ "$(echo "$R"|jcount)" -ge 1 ]; then ok "检索命中≥1条"; else ng "检索无结果 | 原文=$R"; fi

# 4. 按课程检索
R=$(curl -s -m 15 "$BASE/api/v1/knowledge/courses/1?page=1&size=20" -H "$AUTH")
assert_code "课程知识库检索" 200 "$R"

# 5. 详情
R=$(curl -s -m 15 "$BASE/api/v1/knowledge/$KID" -H "$AUTH")
assert_code "知识详情" 200 "$R"
assert_eq "详情标题一致" "$TITLE" "$(echo "$R"|jfield title)"

# 6. 处置：FREEZE → 检索不到 → RESTORE → 恢复
echo ""
R=$(curl -s -m 15 -X POST "$BASE/api/v1/knowledge/$KID/dispose?action=FREEZE" -H "$AUTH")
assert_code "冻结处置" 200 "$R"
R=$(curl -s -m 15 -G "$BASE/api/v1/knowledge/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
if [ "$(echo "$R"|jcount)" -ge 1 ]; then ng "冻结后仍被检索到"; else ok "冻结后检索不到"; fi
R=$(curl -s -m 15 -X POST "$BASE/api/v1/knowledge/$KID/dispose?action=RESTORE" -H "$AUTH")
assert_code "恢复处置" 200 "$R"
R=$(curl -s -m 15 -G "$BASE/api/v1/knowledge/search" -H "$AUTH" --data-urlencode "keyword=$TITLE")
if [ "$(echo "$R"|jcount)" -ge 1 ]; then ok "恢复后重新可检索"; else ng "恢复后仍检索不到"; fi

# 7. 非法处置动作
R=$(curl -s -m 15 -X POST "$BASE/api/v1/knowledge/$KID/dispose?action=DELETE" -H "$AUTH")
assert_code "非法处置动作(400)" 400 "$R"

# 8. 异常：未审核笔记入库被拒
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"offeringId":1,"title":"T08未分享笔记","content":"私有笔记不应可入库","share":false}')
NID2=$(echo "$R"|jfield id)
R=$(curl -s -m 15 -X POST "$BASE/api/v1/knowledge/ingest?noteId=$NID2" -H "$AUTH")
assert_code "私有笔记入库被拒(403)" 403 "$R"

# 9. 异常：不存在的知识详情
R=$(curl -s -m 15 "$BASE/api/v1/knowledge/999999" -H "$AUTH")
assert_code "不存在的知识详情(404)" 404 "$R"

echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
