<template>
  <div class="att-editor">
    <div class="att-toolbar">
      <el-button size="small" :loading="uploading" @click="pick('image')"><el-icon style="margin-right:4px"><Picture /></el-icon>添加图片</el-button>
      <el-button v-if="!imagesOnly && !hideFileButton" size="small" :loading="uploading" @click="pick('file')"><el-icon style="margin-right:4px"><Paperclip /></el-icon>添加文件</el-button>
      <span class="muted" style="font-size:12px">{{ items.length ? '已添加 ' + items.length + ' 个附件' : (imagesOnly ? '支持上传图片' : '支持图片与任意文件') }}</span>
      <input ref="imageInput" type="file" accept="image/*" multiple hidden @change="onFiles" />
      <input v-if="!imagesOnly && !hideFileButton" ref="fileInput" type="file" multiple hidden @change="onFiles" />
    </div>
    <div v-if="items.length" class="att-grid">
      <div v-for="(a,i) in items" :key="i" class="att-item">
        <div v-if="a.isImage" class="att-thumb">
          <img :src="a.url" :alt="a.name" />
        </div>
        <div v-else class="att-file"><el-icon :size="26"><Document /></el-icon></div>
        <el-button class="att-remove" circle size="small" @click="removeAt(i)"><el-icon><Close /></el-icon></el-button>
        <div class="att-name" :title="a.name">{{ a.name }}</div>
        <div class="att-meta">{{ a.fileSize ? formatSize(a.fileSize) : (a.isImage ? '图片' : '文件') }}</div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { api } from '../api'

const props = defineProps({
  modelValue: { type: Array, default: () => [] },
  imagesOnly: { type: Boolean, default: false },
  hideFileButton: { type: Boolean, default: false }
})
const emit = defineEmits(['update:modelValue'])
const imageInput = ref(null)
const fileInput = ref(null)
const uploading = ref(false)
const items = ref([...(props.modelValue || [])])
watch(() => props.modelValue, v => {
  const incoming = v || []
  if (JSON.stringify(incoming) !== JSON.stringify(items.value)) items.value = [...incoming]
})

function pick (kind) {
  (kind === 'image' ? imageInput.value : fileInput.value)?.click()
}

function isImageFile (file) {
  return (file.type || '').startsWith('image/')
}

async function onFiles (e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  uploading.value = true
  const added = []
  try {
    for (const file of files) {
      try {
        if ((props.imagesOnly || props.hideFileButton) && !isImageFile(file)) {
          ElMessage.warning((file.name || '文件') + ' 不是图片，仅支持上传图片'); continue
        }
        const r = await api.uploadAttachment(file)
        const d = (r && r.data) || r
        added.push({
          url: d.url || '',
          objectKey: d.objectKey || '',
          name: d.originalName || file.name,
          isImage: isImageFile(file) || (d.contentType || '').startsWith('image/'),
          contentType: d.contentType || file.type || '',
          fileSize: d.fileSize || file.size || 0
        })
      } catch (err) {
        ElMessage.warning((file.name || '文件') + ' 上传失败')
      }
    }
    if (added.length) {
      items.value.push(...added)
      emit('update:modelValue', [...items.value])
      ElMessage.success('已上传 ' + added.length + ' 个附件')
    }
  } finally {
    uploading.value = false
  }
}

function removeAt (i) {
  items.value.splice(i, 1)
  emit('update:modelValue', [...items.value])
}

function formatSize (n) {
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  return (n / 1024 / 1024).toFixed(1) + ' MB'
}
</script>

<style scoped>
.att-toolbar { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 10px; }
.att-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(96px, 1fr)); gap: 10px; }
.att-item { position: relative; border: 1px solid var(--line); border-radius: var(--r-md); overflow: hidden; background: var(--card); }
.att-thumb { width: 100%; height: 84px; overflow: hidden; }
.att-thumb img { width: 100%; height: 100%; object-fit: cover; }
.att-file { width: 100%; height: 84px; display: flex; align-items: center; justify-content: center; color: var(--brand); background: var(--bg); }
.att-remove { position: absolute; top: 4px; right: 4px; }
.att-name { padding: 4px 6px 0; font-size: 12px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.att-meta { padding: 0 6px 5px; font-size: 11px; color: var(--muted); }
</style>
