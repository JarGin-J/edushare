#!/bin/bash
# 智学汇（EduShare）接口自动化测试 — T04 文件模块
# 用法：bash t04_file_test.sh [BaseUrl]   默认 http://10.8.0.2:8080
BASE="${1:-http://10.8.0.2:8080}"
UNAME="t04$(date +%H%M%S)"
PWD_="testpass123"
PASS=0; FAIL=0
TMPDIR_TEST=$(mktemp -d)

jcode() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq() { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }
assert_nonempty() { local n="$1" a="$2"; if [ -n "$a" ]; then ok "$n (值=$a)"; else ng "$n | 值为空"; fi; }

echo "=============================================="
echo " 智学汇接口自动化测试 — T04 文件模块"
echo " 目标服务: $BASE | 测试用户: $UNAME"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请先 Rebuild Project 并重启 EduShareApplication"; exit 2; fi

curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\",\"nickname\":\"T04测试\"}" >/dev/null
LR=$(curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$UNAME\",\"password\":\"$PWD_\"}")
T=$(echo "$LR" | jtoken)
if [ -z "$T" ]; then echo "!! 未取到 token，登录响应: $LR"; exit 1; fi
AUTH="Authorization: Bearer $T"
echo "  前置：注册+登录成功，token 已获取"

# 测试文件
echo "hello edushare T04 $(date +%s)" > "$TMPDIR_TEST/note.txt"
EXPECTED_SHA=$(node -e 'const fs=require("fs"),c=require("crypto");console.log(c.createHash("sha256").update(fs.readFileSync(process.argv[1])).digest("hex"))' "$TMPDIR_TEST/note.txt")

echo ""
# 1. 上传 txt
R=$(curl -s -m 15 -X POST "$BASE/api/v1/files/upload" -H "$AUTH" -F "file=@$TMPDIR_TEST/note.txt")
assert_code "上传 txt" 200 "$R"
FID=$(echo "$R"|jfield id)
assert_nonempty "上传返回 fileId" "$FID"
SHA=$(echo "$R"|jfield sha256)
assert_eq "sha256 正确" "$EXPECTED_SHA" "$SHA"
SIZE=$(echo "$R"|jfield fileSize)
assert_nonempty "返回文件大小" "$SIZE"

# 2. 文件信息
R=$(curl -s -m 15 "$BASE/api/v1/files/$FID" -H "$AUTH")
assert_code "查询文件信息" 200 "$R"
assert_eq "信息返回同一文件" "$FID" "$(echo "$R"|jfield id)"

# 3. 下载：内容比对
curl -s -m 15 "$BASE/api/v1/files/$FID/download" -H "$AUTH" -o "$TMPDIR_TEST/downloaded.txt"
if cmp -s "$TMPDIR_TEST/note.txt" "$TMPDIR_TEST/downloaded.txt"; then ok "下载内容一致"; else ng "下载内容不一致"; fi

# 4. 不允许的类型
echo "bad" > "$TMPDIR_TEST/bad.exe"
R=$(curl -s -m 15 -X POST "$BASE/api/v1/files/upload" -H "$AUTH" -F "file=@$TMPDIR_TEST/bad.exe")
assert_code "拒绝 exe 类型" 3003 "$R"

# 5. 无 token 访问：Spring Security 对匿名用户返回 403
R=$(curl -s -m 15 "$BASE/api/v1/files/$FID")
if echo "$R" | grep -q '"status":403'; then ok "未登录访问被拒(403)"; else ng "未登录访问未被拒 | 原文=$R"; fi

# 6. 删除
R=$(curl -s -m 15 -X DELETE "$BASE/api/v1/files/$FID" -H "$AUTH")
assert_code "删除文件" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/files/$FID" -H "$AUTH")
assert_code "删除后查询不存在" 404 "$R"

rm -rf "$TMPDIR_TEST"
echo ""
echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
