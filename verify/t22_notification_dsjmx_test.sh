#!/bin/bash
# 智学汇（EduShareNext）站内消息通知完整链路测试 —— 以 dsjmx 为消息接收者
# 覆盖：插眼笔记 → 他人评论 → dsjmx 收到 COMMENT 通知 → 未读数变化 → 标已读 → 全部已读
# 说明：dsjmx 是【消息接收者】，需提供其可登录凭据；actor 为临时注册的评论触发者。
# 用法：DSJMX_PWD=你的密码 bash t22_notification_dsjmx_test.sh [BaseUrl]
#       DSJMX_USER=dsjmx DSJMX_PWD=xxx 可覆盖账号/密码（默认 dsjmx / testpass123）
BASE="${1:-http://10.8.0.2:8080}"
DSJMX_USER="${DSJMX_USER:-dsjmx}"
DSJMX_PWD="${DSJMX_PWD:-12345678}"
TS=$(date +%H%M%S)
ACTOR="n22${TS}"
PWD_="testpass123"
PASS=0; FAIL=0

jcode()   { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log(JSON.parse(s).code)}catch(e){console.log("ERR")}})'; }
jtoken()  { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{console.log((JSON.parse(s).data||{}).token||"")}catch(e){console.log("")}})'; }
jfield()  { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null||d["'"$1"'"]===undefined?"":d["'"$1"'"])}catch(e){console.log("")}})'; }
jdata()   { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let d=JSON.parse(s).data;console.log(d==null?"":d)}catch(e){console.log("")}})'; }
# 在消息数组里按 noteId + type 精确找一条，输出其某字段（id/actorName/commentContent/read/createdAt）
jmsg_field() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{try{let a=JSON.parse(s).data||[];let m=a.find(x=>String(x.noteId)==="'"$1"'"&&x.type==="'"$2"'");console.log(!m||m["'"$3"'"]===undefined?"":m["'"$3"'"])}catch(e){console.log("")}})'; }

ok() { echo "  PASS | $1"; PASS=$((PASS+1)); }
ng() { echo "  FAIL | $1"; FAIL=$((FAIL+1)); }
assert_code() { local n="$1" e="$2" r="$3" c; c=$(echo "$r"|jcode); if [ "$c" = "$e" ]; then ok "$n | code=$c"; else ng "$n | 期望=$e 实际=$c 原文=$r"; fi; }
assert_eq()   { local n="$1" e="$2" a="$3"; if [ "$a" = "$e" ]; then ok "$n"; else ng "$n | 期望=$e 实际=$a"; fi; }

login() {
  curl -s -m 15 -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"$2\"}" | jtoken
}
reg_login() {
  curl -s -m 15 -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"$2\",\"nickname\":\"$1\"}" >/dev/null
  login "$1" "$2"
}

echo "=============================================="
echo " 站内消息通知链路测试（接收者: $DSJMX_USER）"
echo " 目标服务: $BASE | 触发者: $ACTOR"
echo "=============================================="

HC=$(curl -s -m 8 -o /dev/null -w "%{http_code}" "$BASE/" 2>/dev/null)
if [ "$HC" = "000" ]; then echo "!! 服务不可达: $BASE —— 请在能访问该网段的环境运行，或先启动 EduShareApplication"; exit 2; fi

# --- 前置：dsjmx 登录（接收者）+ actor 注册登录（触发者） ---
T_DSJMX=$(login "$DSJMX_USER" "$DSJMX_PWD")
if [ -z "$T_DSJMX" ]; then
  echo "!! dsjmx($DSJMX_USER) 登录失败：请确认账号密码，用 DSJMX_PWD=xxx 覆盖后重试"
  exit 1
fi
A_DSJMX="Authorization: Bearer $T_DSJMX"
ok "dsjmx($DSJMX_USER) 登录成功"

T_ACTOR=$(reg_login "$ACTOR" "$PWD_")
if [ -z "$T_ACTOR" ]; then echo "!! actor 注册/登录失败"; exit 1; fi
A_ACTOR="Authorization: Bearer $T_ACTOR"
ok "actor($ACTOR) 注册+登录成功"

# --- 记录 dsjmx 初始未读数（用户可能已有历史未读，用增量判断） ---
R=$(curl -s -m 15 "$BASE/api/v1/notifications/unread-count" -H "$A_DSJMX")
BEFORE=$(echo "$R" | jdata)
[ -n "$BEFORE" ] && ok "dsjmx 初始未读数=$BEFORE" || ng "读取初始未读数失败: $R"

# --- 1. actor 创建一条笔记（作为被插眼/被评论对象） ---
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes" -H 'Content-Type: application/json' -H "$A_ACTOR" \
  -d "{\"scopeType\":\"OTHER\",\"title\":\"通知链路测试 $TS\",\"content\":\"用于验证站内消息链路，可忽略\",\"share\":true}")
assert_code "actor 创建笔记" 200 "$R"
NID=$(echo "$R" | jfield id)
if [ -z "$NID" ]; then ng "取笔记 id 失败: $R"; exit 1; fi
ok "取到笔记 id=$NID"

# --- 2. dsjmx 插眼该笔记（成为评论提醒的接收者） ---
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/watch" -H "$A_DSJMX")
assert_code "dsjmx 插眼笔记" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/notes/$NID/watch" -H "$A_DSJMX")
WATCHING=$(echo "$R" | jfield watching)
assert_eq "确认插眼状态 watching=true" "true" "$WATCHING"

# --- 3. actor 评论该笔记（事务提交后 NoteCommentNotifyListener 给插眼者 dsjmx 生成 COMMENT 通知） ---
CMT="通知链路测试评论 $TS"
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notes/$NID/comments" -H 'Content-Type: application/json' -H "$A_ACTOR" \
  -d "{\"content\":\"$CMT\"}")
assert_code "actor 评论笔记（触发通知）" 200 "$R"
sleep 1   # 等待 AFTER_COMMIT 事务事件处理

# --- 4. dsjmx 未读数应增加 ---
R=$(curl -s -m 15 "$BASE/api/v1/notifications/unread-count" -H "$A_DSJMX")
AFTER=$(echo "$R" | jdata)
if [ -n "$AFTER" ] && [ "$AFTER" -gt "$BEFORE" ]; then
  ok "未读数增加: $BEFORE → $AFTER"
else
  ng "未读数未增加: $BEFORE → $AFTER（检查 NoteCommentNotifyListener / edu_notification 表）"
fi

# --- 5. dsjmx 消息列表应含该笔记的 COMMENT 通知，且触发者是 actor ---
R=$(curl -s -m 15 "$BASE/api/v1/notifications?limit=100" -H "$A_DSJMX")
MSG_ID=$(echo "$R" | jmsg_field "$NID" "COMMENT" "id")
MSG_ACTOR=$(echo "$R" | jmsg_field "$NID" "COMMENT" "actorName")
MSG_CMT=$(echo "$R" | jmsg_field "$NID" "COMMENT" "commentContent")
if [ -n "$MSG_ID" ]; then
  ok "dsjmx 收到 COMMENT 通知 | id=$MSG_ID actorName=$MSG_ACTOR 摘要=$MSG_CMT"
else
  ng "未在消息列表找到 noteId=$NID 的 COMMENT 通知: $R"
fi

# --- 6. dsjmx 标记该消息已读 → 未读数下降 ---
if [ -n "$MSG_ID" ]; then
  R=$(curl -s -m 15 -X POST "$BASE/api/v1/notifications/$MSG_ID/read" -H "$A_DSJMX")
  assert_code "标记该消息已读" 200 "$R"
  R=$(curl -s -m 15 "$BASE/api/v1/notifications/unread-count" -H "$A_DSJMX")
  AFTER_READ=$(echo "$R" | jdata)
  if [ -n "$AFTER_READ" ] && [ "$AFTER_READ" -lt "$AFTER" ]; then
    ok "标已读后未读数下降: $AFTER → $AFTER_READ"
  else
    ng "标已读后未读数未下降: $AFTER → $AFTER_READ"
  fi
fi

# --- 7. 一键全部已读 → 未读数归零 ---
R=$(curl -s -m 15 -X POST "$BASE/api/v1/notifications/read-all" -H "$A_DSJMX")
assert_code "一键全部已读" 200 "$R"
R=$(curl -s -m 15 "$BASE/api/v1/notifications/unread-count" -H "$A_DSJMX")
FINAL=$(echo "$R" | jdata)
assert_eq "全部已读后未读数=0" "0" "$FINAL"

echo "=============================================="
echo " 结果: PASS=$PASS  FAIL=$FAIL"
echo "=============================================="
echo " 备注：PUBLISH 通知（关注→发布）需管理员审核笔记才能触发，"
echo "       本脚本未纳入；如需测试请提供 ADMIN 账号另跑。"
[ "$FAIL" -eq 0 ] && exit 0 || exit 1
