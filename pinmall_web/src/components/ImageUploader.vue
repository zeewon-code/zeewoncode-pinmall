<script setup>
import { computed, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadImage } from '@/api/upload'

const props = defineProps({
  modelValue: { type: [String, Array], default: '' },
  scene: { type: String, default: 'review' },
  limit: { type: Number, default: 1 },
  multiple: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false }
})

const emit = defineEmits(['update:modelValue'])

const uploading = ref(false)

const images = computed(() => {
  if (Array.isArray(props.modelValue)) return props.modelValue
  return props.modelValue ? [props.modelValue] : []
})

async function handleUpload({ file }) {
  if (!file.type || !file.type.startsWith('image/')) {
    ElMessage.warning('只能上传图片文件')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片不能超过5MB')
    return
  }
  uploading.value = true
  try {
    const url = await uploadImage(file, props.scene)
    if (props.multiple) {
      const next = [...images.value, url].slice(0, props.limit)
      emit('update:modelValue', next)
    } else {
      emit('update:modelValue', url)
    }
  } catch (e) {
    // 错误提示由请求拦截器统一处理
  } finally {
    uploading.value = false
  }
}

function removeImage(index) {
  if (props.multiple) {
    emit(
      'update:modelValue',
      images.value.filter((_, i) => i !== index)
    )
  } else {
    emit('update:modelValue', '')
  }
}
</script>

<template>
  <div class="image-uploader">
    <div v-for="(url, index) in images" :key="`${url}-${index}`" class="upload-item">
      <img :src="url" alt="已上传图片" />
      <button type="button" class="remove-btn" @click="removeImage(index)">×</button>
    </div>

    <el-upload
      v-if="(images.length < limit || !multiple) && !disabled"
      class="upload-trigger"
      :show-file-list="false"
      :http-request="handleUpload"
      accept="image/jpeg,image/png,image/webp,image/gif"
      :disabled="uploading"
    >
      <div class="upload-box">
        <span class="plus">{{ images.length > 0 && !multiple ? '↻' : '+' }}</span>
        <span class="tip">
          {{ uploading ? '上传中…' : (images.length > 0 && !multiple ? '替换图片' : '上传图片') }}
        </span>
      </div>
    </el-upload>
  </div>
</template>

<style scoped>
.image-uploader {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.upload-item {
  position: relative;
  width: 92px;
  height: 92px;
  border-radius: 10px;
  overflow: hidden;
  border: 1px solid #eee;
  background: #fafbfc;
}

.upload-item img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.remove-btn {
  position: absolute;
  top: 2px;
  right: 2px;
  width: 20px;
  height: 20px;
  border: none;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.55);
  color: #fff;
  font-size: 14px;
  line-height: 20px;
  cursor: pointer;
}

.upload-box {
  width: 92px;
  height: 92px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  border: 1px dashed #d9dde3;
  border-radius: 10px;
  background: #fafbfc;
  color: #999;
  cursor: pointer;
  transition: all 0.2s;
}

.upload-box:hover {
  border-color: #ff6a3d;
  color: #e02e24;
}

.plus {
  font-size: 24px;
  line-height: 1;
}

.tip {
  font-size: 12px;
}
</style>
