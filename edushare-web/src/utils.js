// 内容清洗与展示工具（对齐 Android AttachmentCodec：正文 + <!--EDS_ATTACH:base64(json)-->）

const EDS_PREFIX = '<!--EDS_ATTACH:'
const EDS_SUFFIX = '-->'

function decodeBase64Utf8 (b64) {
  try {
    const bin = atob(b64)
    const bytes = new Uint8Array(bin.length)
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i)
    return new TextDecoder('utf-8').decode(bytes)
  } catch (e) { return '' }
}

function extractLegacyImages (text) {
  const out = []
  const re = /!\[([^\]]*)\]\(([^)]*)\)/g
  let m
  while ((m = re.exec(String(text || ''))) !== null) {
    if (m[2]) out.push({ url: m[2], name: m[1] || '图片', isImage: true })
  }
  return out
}

/** 解析附件列表，对齐 AttachmentCodec.decode：取最后一次 EDS_ATTACH，base64 解成 JSON 数组 */
export function parseAttachments (text) {
  const s = String(text == null ? '' : text)
  const start = s.lastIndexOf(EDS_PREFIX)
  if (start < 0) return extractLegacyImages(s)
  const end = s.indexOf(EDS_SUFFIX, start + EDS_PREFIX.length)
  if (end < 0) return extractLegacyImages(s)
  const token = s.slice(start + EDS_PREFIX.length, end)
  let list = []
  const json = decodeBase64Utf8(token)
  if (json) {
    try { const parsed = JSON.parse(json); if (Array.isArray(parsed)) list = parsed } catch (e) {}
  }
  return list.concat(extractLegacyImages(s.slice(0, start)))
}

/** 正文里的所有图片 URL */
export function noteImages (text) {
  return parseAttachments(text)
    .filter(a => a && a.url && a.isImage !== false)
    .map(a => a.url)
}

/** 正文里的非图片文件附件（供详情页查看/下载） */
export function noteFiles (text) {
  return parseAttachments(text).filter(a => a && a.url && a.isImage === false)
}

export function firstImage (text) {
  const imgs = noteImages(text)
  return imgs.length ? imgs[0] : ''
}

function encodeUtf8Base64 (str) {
  const bytes = new TextEncoder('utf-8').encode(str)
  let bin = ''
  bytes.forEach(b => { bin += String.fromCharCode(b) })
  return btoa(bin)
}

/** 把正文与附件列表编码为存储字符串，对齐 Android AttachmentCodec.encode */
export function encodeAttachments (text, attachments) {
  const list = (attachments || []).filter(a => a && a.url)
  if (!list.length) return String(text == null ? '' : text)
  const payload = list.map(a => ({
    url: a.url || '',
    name: a.name || '',
    objectKey: a.objectKey || '',
    isImage: !!a.isImage,
    contentType: a.contentType || null,
    fileSize: a.fileSize || 0
  }))
  const token = encodeUtf8Base64(JSON.stringify(payload))
  return String(text == null ? '' : text).trimEnd() + '\n\n' + EDS_PREFIX + token + EDS_SUFFIX
}

const BUILD_NOISE = [
  /^\s*Executing tasks:.*$/,
  /^\s*>\s*Task\s+:.*$/,
  /^\s*(Starting|Welcome to) Gradle Daemon.*$/,
  /^\s*BUILD (SUCCESSFUL|FAILED).*$/,
  /^\s*[we]:\s*file:\/\/\/.*$/,
  /^\s*-{3,}\s*$/,
  /^\s*\d+\s+actionable tasks.*$/
]

/** 清洗正文：去附件标记、注释、内联图片、构建日志（图片由附件列表单独展示） */
export function cleanContent (text) {
  let s = String(text == null ? '' : text)
  s = s.replace(/<!--EDS_ATTACH:[\s\S]*?-->/g, '')
  s = s.replace(/<!--[\s\S]*?-->/g, '')
  s = s.replace(/!\[[^\]]*\]\([^)]*\)/g, '')
  s = s.replace(/data:image\/[A-Za-z0-9;+/=\-_,]+/g, '')
  s = s.split('\n').filter(line => !BUILD_NOISE.some(re => re.test(line))).join('\n')
  s = s.replace(/<!--|-->|EDS_ATTACH:[^\s]*/g, '')
  return s.trim()
}

/** 按后端配置的频率与显示范围在内容列表指定槽位插入广告，返回统一流，不影响原内容
 * scope: BOTH 两种模式 / SCHOOL 仅本校 / ALL 仅全校园；本校/全校园可单独配频率，留空沿用 frequency */
export function mergeAds (items, ads, slotPrefix, scope) {
  const mode = scope === 'SCHOOL' || scope === 'ALL' ? scope : 'ALL'
  const enabled = (ads || []).filter(a => {
    if (!a || !a.targetUrl) return false
    const adScope = a.scope || 'BOTH'
    if (!(adScope === 'BOTH' || adScope === mode)) return false
    const raw = mode === 'SCHOOL' ? (a.schoolFrequency ?? a.frequency) : (a.allFrequency ?? a.frequency)
    return Number(raw) > 0
  })
  if (!enabled.length) return (items || []).map((item, i) => ({ kind: 'content', item, key: slotPrefix + '-c-' + (item.id || i) }))
  const freqOf = a => {
    const raw = mode === 'SCHOOL' ? (a.schoolFrequency ?? a.frequency) : (a.allFrequency ?? a.frequency)
    return Math.max(1, Math.min(Number(raw) || 20, 1000))
  }
  const freq = Math.min(...enabled.map(freqOf))
  const out = []
  ;(items || []).forEach((item, i) => {
    out.push({ kind: 'content', item, key: slotPrefix + '-c-' + (item.id || i) })
    if ((i + 1) % freq === 0) {
      const ad = enabled[Math.floor((i + 1) / freq - 1) % enabled.length]
      out.push({ kind: 'ad', item: ad, key: slotPrefix + '-a-' + ad.id + '-' + i })
    }
  })
  return out
}

/** 统一时间展示：后端 JVM 已设 Asia/Shanghai，所有 LocalDateTime 均为北京时间，仅规整为日常格式 yyyy-MM-dd HH:mm */
export function formatTime (v) {
  if (!v) return ''
  return String(v).replace('T', ' ').replace(/\.\d+/, '').slice(0, 16)
}

export function excerpt (text, n) {
  const s = cleanContent(text).replace(/\s+/g, ' ')
  return s.length > n ? s.slice(0, n) + '...' : s
}

const GRADIENTS = [
  'linear-gradient(135deg,#365F91,#6B91B8)',
  'linear-gradient(135deg,#7568D8,#9389E6)',
  'linear-gradient(135deg,#399B79,#7FC4A8)',
  'linear-gradient(135deg,#5A6B8C,#8FA0BC)',
  'linear-gradient(135deg,#6B91B8,#A9C4DA)',
  'linear-gradient(135deg,#8E705B,#C0A58F)',
  'linear-gradient(135deg,#4A6C8C,#8098B4)',
  'linear-gradient(135deg,#3F8F76,#79B79E)'
]

export function grad (text) {
  let h = 0
  const s = String(text == null ? '智学汇' : text)
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) >>> 0
  return GRADIENTS[h % GRADIENTS.length]
}

export function initial (name) {
  const s = String(name == null ? '学' : name).trim()
  return s ? s.charAt(0).toUpperCase() : '学'
}

// ===== 课程封面：1:1 对齐 Android NoteCover.kt 的 CourseCover / coverStyleOf =====
function javaHashCode (s) {
  let h = 0
  const str = String(s == null ? '' : s)
  for (let i = 0; i < str.length; i++) h = (31 * h + str.charCodeAt(i)) | 0
  return h
}

const COVER_PALETTES = {
  database: ['#5F7E99', '#93AFC3'],
  code: ['#6D6689', '#A39CB8'],
  math: ['#8E705B', '#C0A58F'],
  language: ['#72847A', '#A6BAAE'],
  science: ['#637F8C', '#98B4BE'],
  notes: ['#7E7464', '#B8AB94'],
  general: ['#7C747C', '#AFA6AD']
}

const COVER_RULES = [
  { key: 'database', english: 'DATABASE', label: '数据库 · 数据', heroHint: '数据库',
    words: ['数据库','SQL','索引','存储过程','视图','锁','事务','范式','MySQL','Redis','Oracle','NoSQL','查询优化','分库分表','主从','表设计','ER图'] },
  { key: 'code', english: 'CODE', label: '编程 · 代码', heroHint: '编程',
    words: ['代码','编程','程序','软件','算法','数据结构','网络','Java','Python','C语言','Kotlin','Android','Spring','接口','API','函数','递归','排序','链表','栈','队列','二叉树','设计模式','编译','前端','后端','框架'] },
  { key: 'math', english: 'MATHEMATICS', label: '数学 · 公式', heroHint: '数学',
    words: ['数学','高数','线代','概率','统计','公式','微积分','矩阵','积分','导数','极限','离散','集合','向量','傅里叶','几何','方程'] },
  { key: 'language', english: 'LANGUAGE', label: '语言 · 人文', heroHint: '语言',
    words: ['英语','日语','外语','翻译','写作','文学','词汇','语法','听说','阅读'] },
  { key: 'science', english: 'SCIENCE', label: '理工 · 实验', heroHint: '理工',
    words: ['物理','化学','生物','实验','电路','机械','电子','材料','工程'] },
  { key: 'notes', english: 'NOTES', label: '学习笔记', heroHint: '学习笔记',
    words: ['笔记','复习','总结','课件','知识点','考研','期末','学习','课堂','讲义','重点','大纲','速记','背诵','整理','心得','教程'] }
]

const COVER_TOPICS = ['索引','事务','锁','范式','分库分表','查询优化','递归','排序','链表','二叉树','设计模式','数据结构','微积分','矩阵','概率','极限','傅里叶','线性代数','词汇','语法','翻译','写作','电路','机械','实验','材料','期末','考研','复习','大纲']

function detectCoverTopic (data) {
  const lower = data.toLowerCase()
  return COVER_TOPICS.find(t => lower.includes(t.toLowerCase())) || ''
}

function pickCoverHero (title, fallback) {
  let s = String(title == null ? '' : title).trim()
  if (!s) return fallback
  for (const p of ['学习笔记','笔记','总结','复习','整理','关于','第']) {
    if (s.startsWith(p)) s = s.slice(p.length).trim()
  }
  s = s.split(/[，。：:；;、,．.\s\[\]（）()《》]/).find(x => x && x.trim())?.trim() || ''
  if (!s) return fallback
  return s.length > 8 ? s.slice(0, 8) : s
}

/** 由课程名推断封面风格：词库、配色、序号、构图变体均对齐 Android coverStyleOf */
export function coverStyleOf (name) {
  const title = String(name == null ? '' : name)
  const data = title + ' '
  const lower = data.toLowerCase()
  const absHash = Math.abs(javaHashCode(title))
  const index = String((absHash % 24) + 1).padStart(2, '0')
  const variant = absHash % 4
  const specific = detectCoverTopic(data)
  const rule = COVER_RULES.find(r => r.words.some(w => lower.includes(w.toLowerCase())))
  const english = rule ? rule.english : 'COURSE'
  const label = rule ? rule.label : '通识课程'
  const palette = rule ? COVER_PALETTES[rule.key] : COVER_PALETTES.notes
  const heroHint = rule ? rule.heroHint : '通识课程'
  const hero = specific || pickCoverHero(title, heroHint)
  return { palette, english, label, hero, topic: specific, index, variant }
}
