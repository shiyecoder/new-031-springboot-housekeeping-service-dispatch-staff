<template>
  <div class="page">
    <div class="card">
      <div class="filters">
        <el-input v-model="query.keyword" placeholder="公告标题" clearable style="width:240px" @keyup.enter="search" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width:200px" @change="search">
          <el-option label="草稿" :value="0" />
          <el-option label="已发布" :value="1" />
          <el-option label="已下线" :value="2" />
        </el-select>
        <el-button type="primary" @click="search">查询</el-button>
        <div class="spacer" />
        <el-button type="primary" plain @click="openCreate">+ 新建公告</el-button>
      </div>

      <el-table :data="rows" v-loading="loading">
        <el-table-column label="封面" width="120">
          <template #default="{ row }">
            <img v-if="row.cover" :src="row.cover" style="width:88px;height:56px;border-radius:8px;object-fit:cover" alt="公告封面" />
            <span v-else class="hint">无</span>
          </template>
        </el-table-column>
        <el-table-column prop="title" label="标题" min-width="240" />
        <el-table-column label="目标角色" min-width="110">
          <template #default="{ row }">{{ roleName(row.targetRole) }}</template>
        </el-table-column>
        <el-table-column label="状态" min-width="100">
          <template #default="{ row }"><StatusTag :value="row.publishStatus" :map="NOTICE_STATUS" /></template>
        </el-table-column>
        <el-table-column label="发布时间" min-width="150">
          <template #default="{ row }">{{ row.publishAt ? fmtDateTime(row.publishAt) : '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" min-width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="row.publishStatus !== 1" link type="success" @click="publish(row, 1)">发布</el-button>
            <el-button v-if="row.publishStatus === 1" link type="warning" @click="publish(row, 2)">下线</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="query.page" v-model:page-size="query.size" :total="total"
                       :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next"
                       @size-change="onSizeChange" @current-change="onPageChange" />
      </div>
    </div>

    <el-dialog v-model="dlg" :title="form.id ? '编辑公告' : '新建公告'" width="620px">
      <el-form label-width="96px">
        <el-form-item label="标题" required><el-input v-model="form.title" maxlength="60" show-word-limit /></el-form-item>
        <el-form-item label="目标角色">
          <el-select v-model="form.targetRole" clearable placeholder="空表示全体" style="width:200px">
            <el-option label="全体" value="" />
            <el-option label="阿姨" value="housekeeper" />
            <el-option label="客户" value="customer" />
            <el-option label="派单员" value="dispatcher" />
          </el-select>
        </el-form-item>
        <el-form-item label="正文" required>
          <el-input v-model="form.content" type="textarea" :rows="5" placeholder="公告正文，至少 10 个字" />
        </el-form-item>
        <el-form-item label="封面图">
          <el-upload :show-file-list="false" :http-request="uploadCover" accept="image/*">
            <img v-if="form.cover" :src="form.cover" style="width:150px;height:96px;border-radius:8px;object-fit:cover" alt="封面" />
            <el-button v-else>上传封面</el-button>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dlg = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import StatusTag from '../components/StatusTag.vue'
import { useTable } from '../composables/useTable'
import { noticeApi, fileApi } from '../api'
import { NOTICE_STATUS, fmtDateTime } from '../utils/format'

const { rows, total, loading, query, load, search, onSizeChange, onPageChange } =
  useTable(noticeApi.list, { keyword: '', status: '' })

const dlg = ref(false)
const form = reactive({ id: null, title: '', content: '', cover: '', targetRole: '' })

function roleName(code) {
  return { housekeeper: '阿姨', customer: '客户', dispatcher: '派单员', admin: '管理员' }[code] || '全体'
}

function openCreate() {
  Object.assign(form, { id: null, title: '', content: '', cover: '', targetRole: '' })
  dlg.value = true
}

function openEdit(row) {
  Object.assign(form, { id: row.id, title: row.title, content: row.content, cover: row.cover, targetRole: row.targetRole })
  dlg.value = true
}

async function uploadCover({ file }) {
  const res = await fileApi.upload(file, 'notice')
  form.cover = res.data.url
  ElMessage.success('封面上传成功')
}

async function save() {
  if (!form.title || (form.content || '').length < 10) {
    ElMessage.warning('请填写标题与至少 10 个字的正文')
    return
  }
  await noticeApi.save(form)
  ElMessage.success('已保存')
  dlg.value = false
  load()
}

async function publish(row, status) {
  await noticeApi.publish(row.id, status)
  ElMessage.success(status === 1 ? '已发布' : '已下线')
  load()
}

onMounted(load)
</script>
