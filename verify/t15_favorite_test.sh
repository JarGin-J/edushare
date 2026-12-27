#!/usr/bin/env bash
# 智学汇接口自动化测试 — 收藏夹与置顶
# 用法: bash t15_favorite_test.sh [baseUrl]
set -u
BASE="${1:-http://10.8.0.2:8080}"
API="$BASE/api/v1"
TS=$(date +%H%M%S)
U="fav$TS"

pass=0; fail=0
check(){ if [ "$2" = "$3" ]; then echo "  PASS | $1 | $2"; pass=$((pass+1)); else echo "  FAIL | $1 | expect=$3 got=$2"; fail=$((fail+1)); fi; }

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
echo "=============================================="
echo " 智学汇接口自动化测试 — 收藏夹与置顶"
echo " 目标服务: $BASE | 测试用户: $U"
echo "=============================================="
if [ "$HC" = "000" ]; then echo "  服务不可达，请确认后端已启动"; exit 1; fi

# 注册+登录
curl -s -X POST "$API/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"testpass123\",\"nickname\":\"favtest\"}" >/dev/null
LOGIN=$(curl -s -X POST "$API/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$U\",\"password\":\"testpass123\"}")
CODE=$(echo "$LOGIN" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
TOKEN=$(echo "$LOGIN" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).data.token))')
AUTH="Authorization: Bearer $TOKEN"
check "注册+登录" "$CODE" "200"
echo ""

# 建收藏夹
CREATE=$(curl -s -X POST "$API/favorites" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"name":"我的测试合集","description":"自动化","sortOrder":0}')
FC=$(echo "$CREATE" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
FID=$(echo "$CREATE" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).data.id))')
check "新建收藏夹" "$FC" "200"

# 列表
LIST=$(curl -s "$API/favorites" -H "$AUTH")
LC=$(echo "$LIST" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
LN=$(echo "$LIST" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).data.length))')
check "收藏夹列表 code" "$LC" "200"
check "收藏夹列表含新建" "$LN" "1"

# 添加条目（知识内容 id=1 若存在；用 FILE 类型避免依赖知识数据）
ADD=$(curl -s -X POST "$API/favorites/$FID/items" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"itemType":"FILE","itemId":999999,"title":"测试文件"}')
AC=$(echo "$ADD" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
IID=$(echo "$ADD" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).data.id))')
check "添加收藏条目" "$AC" "200"

# 幂等重复添加
ADD2=$(curl -s -X POST "$API/favorites/$FID/items" -H "$AUTH" -H 'Content-Type: application/json' \
  -d '{"itemType":"FILE","itemId":999999,"title":"测试文件"}')
IID2=$(echo "$ADD2" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).data.id))')
check "重复添加幂等(同条目ID)" "$IID2" "$IID"

# 条目列表
ITEMS=$(curl -s "$API/favorites/$FID/items" -H "$AUTH")
IC=$(echo "$ITEMS" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
IN=$(echo "$ITEMS" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).data.length))')
check "条目列表 code" "$IC" "200"
check "条目列表去重后=1" "$IN" "1"

# 收藏夹内置顶（按业务条目 ID itemId=999999 查，与 Android 端一致；不是记录主键）
PIN=$(curl -s -X POST "$API/favorites/$FID/items/999999/pin?pinned=true" -H "$AUTH")
PC=$(echo "$PIN" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
PV=$(echo "$PIN" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{const o=JSON.parse(s);console.log(o.data?o.data.pinned:"")})')
check "收藏夹内置顶" "$PC" "200"
check "置顶标志=1" "$PV" "1"

# 知识置顶(scope 非法)
BAD=$(curl -s -X POST "$API/favorites/knowledge/1/pin?scope=BAD&pinned=true" -H "$AUTH")
BC=$(echo "$BAD" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
check "非法置顶范围(400)" "$BC" "400"

# 越权访问他人收藏夹
OTHER=$(curl -s "$API/favorites/999999/items" -H "$AUTH")
OC=$(echo "$OTHER" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
check "不存在的收藏夹(404)" "$OC" "404"

# 移除条目 + 删除收藏夹
RM=$(curl -s -X DELETE "$API/favorites/$FID/items?itemType=FILE&itemId=999999" -H "$AUTH")
RMC=$(echo "$RM" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
check "移除条目" "$RMC" "200"
DEL=$(curl -s -X DELETE "$API/favorites/$FID" -H "$AUTH")
DC=$(echo "$DEL" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).code))')
check "删除收藏夹" "$DC" "200"

echo ""
echo "=============================================="
echo " 结果: PASS=$pass  FAIL=$fail"
echo "=============================================="
[ "$fail" -eq 0 ]
