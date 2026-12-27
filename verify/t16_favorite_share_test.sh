#!/usr/bin/env bash
# 智学汇接口自动化测试 — 收藏夹分享系统（私有/公共共享/指定用户共享 + 权限）
# 用法: bash t16_favorite_share_test.sh [baseUrl]
# 前置：后端已 Rebuild 且已执行 sql/migration_favorite_share.sql
set -u
BASE="${1:-http://10.8.0.2:8080}"
API="$BASE/api/v1"
TS=$(date +%H%M%S)
UA="fa$TS"   # 创建者 A
UB="fb$TS"   # 访问者 B

pass=0; fail=0
check(){ if [ "$2" = "$3" ]; then echo "  PASS | $1 | $2"; pass=$((pass+1)); else echo "  FAIL | $1 | expect=$3 got=$2"; fail=$((fail+1)); fi; }

jcode(){ node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jfield(){ FIELD="$1" node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let j=JSON.parse(s);let v=j.data;for(const k of process.env.FIELD.split("."))v=v[k];console.log(v===undefined?"":v)}catch(e){console.log("ERR")}})'; }
jlen(){ node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).data.length)}catch(e){console.log("ERR")}})'; }

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
echo "=============================================="
echo " 智学汇接口自动化测试 — 收藏夹分享系统"
echo " 目标服务: $BASE | 创建者: $UA | 访问者: $UB"
echo "=============================================="
if [ "$HC" = "000" ]; then echo "  服务不可达，请确认后端已启动"; exit 1; fi

reg_login(){
  curl -s -X POST "$API/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"testpass123\",\"nickname\":\"sharet\"}" >/dev/null
  curl -s -X POST "$API/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"testpass123\"}"
}
LA=$(reg_login "$UA"); TA=$(echo "$LA" | jfield token)
LB=$(reg_login "$UB"); TB=$(echo "$LB" | jfield token)
AUTH_A="Authorization: Bearer $TA"; AUTH_B="Authorization: Bearer $TB"
check "注册+登录 双用户" "$(echo "$LA"|jcode)/$(echo "$LB"|jcode)" "200/200"
echo ""

# 1) A 建公共共享收藏夹
CP=$(curl -s -X POST "$API/favorites" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d '{"name":"公共合集","description":"所有人可见","visibility":"PUBLIC","sortOrder":0}')
FPUB=$(echo "$CP" | jfield id)
check "A建PUBLIC收藏夹" "$(echo "$CP"|jcode)" "200"

# 2) A 建私有收藏夹
CPR=$(curl -s -X POST "$API/favorites" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d '{"name":"私有合集","description":"仅自己","visibility":"PRIVATE","sortOrder":1}')
FPRI=$(echo "$CPR" | jfield id)
check "A建PRIVATE收藏夹" "$(echo "$CPR"|jcode)" "200"

# 3) B 列表：能看到 PUBLIC，看不到 PRIVATE
LB_LIST=$(curl -s "$API/favorites" -H "$AUTH_B")
echo "$LB_LIST" > /tmp/t16_blist.json
B_HAS_PUB=$(FPUB="$FPUB" node -e 'let j=require("/tmp/t16_blist.json");console.log(j.data.some(f=>f.id==Number(process.env.FPUB))?"y":"n")')
B_HAS_PRI=$(FPRI="$FPRI" node -e 'let j=require("/tmp/t16_blist.json");console.log(j.data.some(f=>f.id==Number(process.env.FPRI))?"y":"n")')
check "B能看到A的PUBLIC" "$B_HAS_PUB" "y"
check "B看不到A的PRIVATE" "$B_HAS_PRI" "n"
echo ""

# 4) A 把私有改为 SHARED 授权给 B（VIEW）
# 先取 B 的 userId（通过 candidates）
CAND=$(curl -s "$API/favorites/$FPRI/candidates" -H "$AUTH_A")
B_UID=$(echo "$CAND" | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{let j=JSON.parse(s);let u=j.data.find(x=>x.username===process.env.UB);console.log(u?u.id:"")})' UB="$UB")
check "A取候选用户含B" "$([ -n "$B_UID" ] && echo y || echo n)" "y"

SHARE=$(curl -s -X PUT "$API/favorites/$FPRI/share" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"visibility\":\"SHARED\",\"userIds\":[$B_UID],\"permission\":\"VIEW\"}")
check "A设SHARED授权B(VIEW)" "$(echo "$SHARE"|jcode)" "200"

# 5) B 列表现在能看到，权限 VIEW
LB_LIST2=$(curl -s "$API/favorites" -H "$AUTH_B"); echo "$LB_LIST2" > /tmp/t16_blist2.json
B_HAS_SHARED=$(FPRI="$FPRI" node -e 'let j=require("/tmp/t16_blist2.json");console.log(j.data.some(f=>f.id==Number(process.env.FPRI))?"y":"n")')
B_PERM=$(FPRI="$FPRI" node -e 'let j=require("/tmp/t16_blist2.json");let f=j.data.find(x=>x.id==Number(process.env.FPRI));console.log(f?f.myPermission:"")')
check "B能看到A的SHARED" "$B_HAS_SHARED" "y"
check "B权限=VIEW" "$B_PERM" "VIEW"

# 6) B VIEW 权限尝试添加条目 → 403
ADDV=$(curl -s -X POST "$API/favorites/$FPRI/items" -H "$AUTH_B" -H 'Content-Type: application/json' \
  -d '{"itemType":"FILE","itemId":888888,"title":"B越权添加"}')
check "B(VIEW)添加被拒403" "$(echo "$ADDV"|jcode)" "403"

# 7) A 改为 EDIT 权限
curl -s -X PUT "$API/favorites/$FPRI/share" -H "$AUTH_A" -H 'Content-Type: application/json' \
  -d "{\"visibility\":\"SHARED\",\"userIds\":[$B_UID],\"permission\":\"EDIT\"}" >/dev/null
LB_LIST3=$(curl -s "$API/favorites" -H "$AUTH_B"); echo "$LB_LIST3" > /tmp/t16_blist3.json
B_PERM2=$(FPRI="$FPRI" node -e 'let j=require("/tmp/t16_blist3.json");let f=j.data.find(x=>x.id==Number(process.env.FPRI));console.log(f?f.myPermission:"")')
check "B权限升为EDIT" "$B_PERM2" "EDIT"

ADDE=$(curl -s -X POST "$API/favorites/$FPRI/items" -H "$AUTH_B" -H 'Content-Type: application/json' \
  -d '{"itemType":"FILE","itemId":888888,"title":"B编辑添加"}')
check "B(EDIT)添加成功" "$(echo "$ADDE"|jcode)" "200"

# 8) 可见性筛选：B 筛 PRIVATE 应为空，筛 SHARED 含共享
FPRI_LIST=$(curl -s "$API/favorites?visibility=PRIVATE" -H "$AUTH_B")
FSH_LIST=$(curl -s "$API/favorites?visibility=SHARED" -H "$AUTH_B")
echo "$FPRI_LIST" > /tmp/t16_fpri.json; echo "$FSH_LIST" > /tmp/t16_fsh.json
PCOUNT=$(node -e 'let j=require("/tmp/t16_fpri.json");console.log(j.data.length)')
SCOUNT=$(FPRI="$FPRI" node -e 'let j=require("/tmp/t16_fsh.json");console.log(j.data.filter(f=>f.id==Number(process.env.FPRI)).length)')
check "B筛PRIVATE为空" "$PCOUNT" "0"
check "B筛SHARED含共享" "$SCOUNT" "1"

# 9) B 不能删 A 的收藏夹（仅创建者）
DEL=$(curl -s -X DELETE "$API/favorites/$FPRI" -H "$AUTH_B")
check "B(VIEW/EDIT)删除被拒" "$(echo "$DEL"|jcode)" "404"

echo ""
echo "=============================================="
echo " 结果: PASS=$pass  FAIL=$fail"
echo "=============================================="
