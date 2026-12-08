<template>
  <div class="page-card">
    <div class="page-header">
      <div>
        <h3 class="page-title">景区管理</h3>
        <p class="page-subtitle">共 {{ total }} 个景区 · 当前排序：{{ sortText }}</p>
      </div>
      <el-button v-if="isAdmin" type="primary" @click="openCreate">新增景区</el-button>
    </div>

    <div class="toolbar">
      <el-autocomplete
        v-model="query.keyword"
        :fetch-suggestions="fetchKeywordSuggs"
        value-key="value"
        placeholder="搜索名称 / 城市 / 简介"
        clearable
        style="width: 220px"
        @keyup.enter="search"
        @select="onKeywordPick"
      >
        <template #default="{ item }">
          <div class="kw-sugg"><span class="kw-name">{{ item.value }}</span><span v-if="item.sub" class="kw-sub">{{ item.sub }}</span></div>
        </template>
      </el-autocomplete>
      <el-cascader
        v-model="regionPath"
        :options="regionOptions"
        :props="{ checkStrictly: true }"
        placeholder="选择省份 / 城市"
        clearable
        filterable
        style="width: 200px"
        @change="onRegionChange"
      />
      <el-select v-model="query.category" placeholder="分类" clearable style="width: 130px">
        <el-option label="自然" value="自然" />
        <el-option label="人文" value="人文" />
        <el-option label="主题乐园" value="主题乐园" />
        <el-option label="动物园" value="动物园" />
        <el-option label="演艺" value="演艺" />
        <el-option label="5A景区" value="5A景区" />
        <el-option label="4A景区" value="4A景区" />
        <el-option label="3A景区" value="3A景区" />
      </el-select>
      <div class="price-range">
        <el-input-number
          v-model="query.minPrice"
          :min="0"
          :precision="2"
          placeholder="最低价"
          style="width: 110px"
          controls-position="right"
        />
        <span class="separator">-</span>
        <el-input-number
          v-model="query.maxPrice"
          :min="0"
          :precision="2"
          placeholder="最高价"
          style="width: 110px"
          controls-position="right"
        />
      </div>
      <el-select v-model="query.level" placeholder="等级" clearable style="width: 130px">
        <el-option label="5A" value="5A" />
        <el-option label="4A" value="4A" />
        <el-option label="3A" value="3A" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

<el-table v-loading="loading" :data="records" stripe :default-sort="{ prop: 'heat', order: 'descending' }" @sort-change="onSortChange">
<el-table-column label="封面" width="90">
        <template #default="scope">
          <el-image
            v-if="scope.row.coverImageSigned || scope.row.coverImage"
            :src="scope.row.coverImageSigned || scope.row.coverImage"
            fit="cover"
            class="cover"
          >
            <template #error>
              <div class="cover-fallback">暂无封面</div>
            </template>
          </el-image>
          <span v-else class="muted">无图</span>
        </template>
      </el-table-column>
      <el-table-column prop="name" label="景区名称" min-width="180" sortable="custom" :sort-orders="['ascending', 'descending']" />
      <el-table-column prop="city" label="城市" width="100" sortable="custom" :sort-orders="['ascending', 'descending']" />
      <el-table-column prop="level" label="等级" width="85" sortable="custom" :sort-orders="['ascending', 'descending']" />
      <el-table-column prop="category" label="分类" width="110" />
      <el-table-column prop="ticketPrice" label="票价" width="95" sortable="custom" :sort-orders="['descending', 'ascending']">
        <template #default="scope">￥{{ Number(scope.row.ticketPrice || 0).toFixed(2) }}</template>
      </el-table-column>
      <el-table-column prop="rating" label="评分" width="85" sortable="custom" :sort-orders="['descending', 'ascending']" />
      <el-table-column prop="heat" label="热度" width="95" sortable="custom" :sort-orders="['descending', 'ascending']" />
      <el-table-column label="操作" width="160" fixed="right">
        <template #default="scope">
          <el-button link type="primary" @click="goDetail(scope.row.id)">详情</el-button>
          <el-button v-if="isAdmin" link type="primary" @click="openEdit(scope.row)">编辑</el-button>
          <el-button v-if="isAdmin" link type="danger" @click="remove(scope.row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.size"
        background
        layout="total, prev, pager, next, sizes"
        :page-sizes="[10, 20, 50]"
        :total="total"
        @current-change="load"
        @size-change="search"
      />
    </div>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑景区' : '新增景区'" width="580px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="景区名称" required>
          <el-input v-model="form.name" placeholder="请输入景区名称" />
        </el-form-item>
        <el-form-item label="所在城市" required>
          <el-input v-model="form.city" placeholder="例如：广州" />
        </el-form-item>
        <el-form-item label="等级">
          <el-select v-model="form.level" style="width: 100%">
            <el-option label="5A" value="5A" />
            <el-option label="4A" value="4A" />
            <el-option label="3A" value="3A" />
          </el-select>
        </el-form-item>
        <el-form-item label="分类">
          <el-input v-model="form.category" placeholder="自然 / 人文 / 主题乐园" />
        </el-form-item>
        <el-form-item label="票价">
          <el-input-number v-model="form.ticketPrice" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="开放时间">
          <el-input v-model="form.openTime" placeholder="例如：09:30-21:00" />
        </el-form-item>
        <el-form-item label="地址">
          <el-input v-model="form.address" placeholder="请输入地址" />
        </el-form-item>
        <el-form-item label="封面图">
          <div class="cover-row">
            <el-input v-model="form.coverImage" placeholder="图片 URL，或点击右侧上传" />
            <el-upload
              :show-file-list="false"
              accept="image/*"
              :http-request="handleUpload"
              style="margin-left: 8px"
            >
              <el-button>上传</el-button>
            </el-upload>
          </div>
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="3" placeholder="景区简介" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox, type UploadRequestOptions } from 'element-plus'
import {
  createAttraction,
  deleteAttraction,
  pageAttractions,
  updateAttraction,
  getRegions,
  type Attraction,
  type Region
} from '@/api/attraction'
import { uploadFile } from '@/api/upload'
import { FULL_REGIONS } from '@/utils/regions-full'

interface AttractionForm {
  id?: number
  name: string
  city: string
  level: string
  category: string
  ticketPrice: number
  openTime: string
  address: string
  coverImage: string
  description: string
}

const router = useRouter()
const auth = useAuthStore()
const isAdmin = computed(() => (auth.user?.roles || []).includes('ADMIN'))
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editing = ref(false)
const records = ref<Attraction[]>([])
const total = ref(0)
const regions = ref<Region[]>([])

/** 级联选中值：['广东'] = 全省；['广东','珠海'] = 城市；[] = 不筛选 */
const regionPath = ref<string[]>([])

/** 级联选项：与全国省-市静态数据集一致（省份一级可直接选全省） */
const regionOptions = FULL_REGIONS.map(g => ({
  value: g.province,
  label: g.province,
  children: g.cities.length ? g.cities.map(c => ({ value: c, label: c })) : undefined
}))

function onRegionChange(v: string[] | null) {
  const path = v || []
  query.province = path.length >= 1 ? path[0] : ''
  query.city = path.length >= 2 ? path[1] : ''
  query.page = 1
  search()
}

const query = reactive({
  page: 1,
  size: 10,
  keyword: '',
  city: '',
  province: '',
  level: '',
  category: '',
  minPrice: undefined as number | undefined,
  maxPrice: undefined as number | undefined,
  sortBy: 'heat',
  sortOrder: 'desc'
})

/** 点击表头排序（服务端排序，跨页生效） */
function onSortChange({ prop, order }: { prop: string; order: string | null }) {
  if (!order) { query.sortBy = 'heat'; query.sortOrder = 'desc' }
  else {
    query.sortBy = prop === 'ticketPrice' ? 'price' : prop
    query.sortOrder = order === 'ascending' ? 'asc' : 'desc'
  }
  search()
}

const SORT_LABELS: Record<string, string> = { name: '景区名称', city: '城市', level: '等级', price: '票价', rating: '评分', heat: '热度' }
const sortText = computed(() => {
  const label = SORT_LABELS[query.sortBy] || '热度'
  const asc = query.sortOrder === 'asc'
  if (query.sortBy === 'city' || query.sortBy === 'level') {
    return `${label}分组（同${label}排在一起），组内按热度从高到低`
  }
  return asc ? `${label}从低到高` : `${label}从高到低`
})

const cityOptions = computed(() => {
  const region = regions.value.find(r => r.province === query.province)
  return region ? region.cities : []
})

const form = reactive<AttractionForm>({
  name: '',
  city: '',
  level: '5A',
  category: '主题乐园',
  ticketPrice: 0,
  openTime: '',
  address: '',
  coverImage: '',
  description: ''
})

async function load() {
  loading.value = true
  try {
    const result = await pageAttractions(query)
    records.value = result.data.records
    total.value = result.data.total
  } finally {
    loading.value = false
  }
}

function search() {
  query.page = 1
  load()
}

// ---- 关键字下拉补齐：省份/城市 + 景点搜索 ----
interface KwSugg { value: string; sub?: string }
async function fetchKeywordSuggs(qs: string, cb: (arr: KwSugg[]) => void) {
  const k = (qs || '').trim()
  if (!k) { cb([]); return }
  const out: KwSugg[] = []
  for (const r of regions.value || []) {
    if (r.province && r.province.includes(k)) out.push({ value: r.province, sub: '省' })
    for (const c of r.cities || []) if (c && c.includes(k)) out.push({ value: c, sub: r.province })
  }
  try {
    const result = await pageAttractions({ page: 1, size: 6, keyword: k })
    for (const a of result.data?.records || []) out.push({ value: a.name, sub: a.city })
  } catch { /* 景点候选失败不影响城市候选 */ }
  cb(out.slice(0, 9))
}
function onKeywordPick(item: KwSugg) {
  query.keyword = item.value
  search()
}

function reset() {
  query.keyword = ''
  query.city = ''
  query.province = ''
  query.level = ''
  query.category = ''
  query.minPrice = undefined
  query.maxPrice = undefined
  query.sortBy = 'heat'
  query.sortOrder = 'desc'
  query.page = 1
  load()
}

async function loadRegions() {
  const result = await getRegions()
  regions.value = result.data
}

function openCreate() {
  editing.value = false
  Object.assign(form, {
    id: undefined,
    name: '',
    city: '',
    level: '5A',
    category: '主题乐园',
    ticketPrice: 0,
    openTime: '',
    address: '',
    coverImage: '',
    description: ''
  })
  dialogVisible.value = true
}

function openEdit(row: Attraction) {
  editing.value = true
  Object.assign(form, {
    id: row.id,
    name: row.name,
    city: row.city,
    level: row.level || '',
    category: row.category || '',
    ticketPrice: Number(row.ticketPrice || 0),
    openTime: row.openTime || '',
    address: row.address || '',
    coverImage: row.coverImage || '',
    description: row.description || ''
  })
  dialogVisible.value = true
}

async function save() {
  if (!form.name.trim() || !form.city.trim()) {
    ElMessage.warning('景区名称与城市不能为空')
    return
  }
  saving.value = true
  try {
    if (editing.value && form.id) {
      await updateAttraction(form.id, form)
      ElMessage.success('保存成功')
    } else {
      await createAttraction(form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    await load()
  } finally {
    saving.value = false
  }
}

async function remove(row: Attraction) {
  const confirmed = await ElMessageBox.confirm(
    `确定删除「${row.name}」吗？该操作为逻辑删除。`,
    '删除确认',
    { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
  ).catch(() => false)
  if (!confirmed) {
    return
  }
  await deleteAttraction(row.id)
  ElMessage.success('已删除')
  await load()
}

async function handleUpload(options: UploadRequestOptions) {
  const result = await uploadFile(options.file)
  form.coverImage = result.data.url
  ElMessage.success('上传成功')
}

function goDetail(id: number) {
  router.push(`/attractions/${id}`)
}

onMounted(() => {
  loadRegions()
  load()
})
</script>

<style scoped>
/* 关键字下拉补齐 */
.kw-sugg { display: flex; align-items: center; gap: 8px; }
.kw-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.kw-sub { flex-shrink: 0; font-size: 11px; color: var(--wenlv-muted); max-width: 140px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }

.cover {
  width: 56px;
  height: 40px;
  border-radius: 4px;
}

.cover-fallback {
  width: 56px;
  height: 40px;
  border-radius: 4px;
  background: var(--wenlv-soft-bg);
  color: var(--wenlv-muted);
  font-size: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.cover-row {
  display: flex;
  width: 100%;
  align-items: center;
}

.price-range {
  display: flex;
  align-items: center;
  gap: 6px;
}

.price-range .separator {
  color: var(--el-text-color-secondary);
  font-size: 14px;
}
</style>