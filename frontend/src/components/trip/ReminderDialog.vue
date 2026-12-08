<template>
  <el-dialog
    v-model="visible"
    :title="reminder ? '编辑行程提醒' : '设置行程提醒'"
    width="560px"
    append-to-body
    class="reminder-dialog"
    @closed="reset"
  >
    <el-alert
      v-if="reminder?.status === 'cancelled'"
      type="info"
      :closable="false"
      show-icon
      title="该提醒已取消，保存后将重新加入待提醒"
      class="reopen-tip"
    />

    <el-form label-width="96px" class="reminder-form">
      <el-form-item label="提醒类型">
        <el-radio-group v-model="form.type">
          <el-radio-button value="TRIP_START">出发提醒</el-radio-button>
          <el-radio-button value="ITINERARY">每日行程</el-radio-button>
          <el-radio-button value="CUSTOM">自定义</el-radio-button>
        </el-radio-group>
      </el-form-item>

      <el-form-item label="关联行程">
        <el-select
          v-model="form.tripId"
          placeholder="请选择我的线路（自定义提醒可不选）"
          clearable
          filterable
          style="width: 100%"
        >
          <el-option v-for="t in trips" :key="t.id" :label="tripOptionLabel(t)" :value="t.id" />
        </el-select>
      </el-form-item>

      <template v-if="form.type === 'TRIP_START'">
        <el-form-item label="提前时间">
          <el-select v-model="form.advanceMinutes" style="width: 100%">
            <el-option v-for="a in advanceOptions" :key="a.value" :label="a.label" :value="a.value" />
          </el-select>
        </el-form-item>
        <el-form-item label=" ">
          <div class="form-tip">{{ startHint }}</div>
        </el-form-item>
      </template>

      <template v-else-if="form.type === 'ITINERARY'">
        <el-form-item label="行程第几天">
          <el-input-number v-model="form.tripDay" :min="1" :max="30" controls-position="right" />
          <span class="inline-tip">天</span>
        </el-form-item>
        <el-form-item label="当天时间">
          <el-time-picker
            v-model="form.time"
            value-format="HH:mm:ss"
            placeholder="选择提醒时间"
            format="HH:mm"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label=" ">
          <div class="form-tip">{{ itineraryHint }}</div>
        </el-form-item>
      </template>

      <template v-else>
        <el-form-item label="提醒时间">
          <el-date-picker
            v-model="form.remindAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="选择提醒日期和时间"
            style="width: 100%"
          />
        </el-form-item>
      </template>

      <el-form-item label="提醒标题">
        <el-input v-model="form.title" maxlength="100" placeholder="如：记得带身份证 / 前往西湖景区" />
      </el-form-item>
      <el-form-item label="提醒内容">
        <el-input
          v-model="form.content"
          type="textarea"
          :rows="3"
          maxlength="300"
          show-word-limit
          placeholder="补充说明（可选）"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { myTrips, type Trip } from '@/api/trip'
import {
  createReminder,
  updateReminder,
  type ReminderType,
  type TripReminder
} from '@/api/reminder'

const props = defineProps<{
  modelValue: boolean
  trip?: Trip | null
  reminder?: TripReminder | null
}>()

const emit = defineEmits<{
  (e: 'update:modelValue', value: boolean): void
  (e: 'saved'): void
}>()

const visible = computed({
  get: () => props.modelValue,
  set: (value: boolean) => emit('update:modelValue', value)
})

const userName = (() => {
  try {
    const stored = JSON.parse(localStorage.getItem('wenlv_user') || 'null')
    return stored?.nickname || stored?.username || '匿名用户'
  } catch {
    return '匿名用户'
  }
})()

const trips = ref<Trip[]>([])
const saving = ref(false)

const advanceOptions = [
  { value: 30, label: '提前 30 分钟' },
  { value: 60, label: '提前 1 小时' },
  { value: 120, label: '提前 2 小时' },
  { value: 1440, label: '提前 1 天' },
  { value: 4320, label: '提前 3 天' }
]

const form = reactive({
  type: 'TRIP_START' as ReminderType,
  tripId: undefined as number | undefined,
  advanceMinutes: 1440,
  tripDay: 1,
  time: '09:00:00',
  remindAt: '',
  title: '',
  content: ''
})

const selectedTrip = computed(() => trips.value.find((t) => t.id === form.tripId))

const startHint = computed(() => {
  if (!form.tripId) return '请选择关联行程，出发提醒将按行程出发日期自动计算'
  if (!selectedTrip.value?.startDate) return '该行程还没有出发日期，请先在协作行程中补填'
  const advance = advanceOptions.find((a) => a.value === form.advanceMinutes)?.label || ''
  return `将在出发日 ${selectedTrip.value.startDate} 08:00 ${advance.replace('提前 ', '前 ')}提醒`
})

const itineraryHint = computed(() => {
  if (!form.tripId) return '请选择关联行程，每日行程提醒将按第几天计算日期'
  if (!selectedTrip.value?.startDate) return '该行程还没有出发日期，请先在协作行程中补填'
  const day = form.tripDay || 1
  const base = new Date(`${selectedTrip.value.startDate}T00:00:00`)
  base.setDate(base.getDate() + day - 1)
  const date = formatDate(base)
  return `将在 ${date} ${form.time.slice(0, 5)} 提醒`
})

function formatDate(date: Date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function tripOptionLabel(trip: Trip) {
  return `${trip.title}${trip.startDate ? ' · ' + trip.startDate : ' · 未设日期'}`
}

async function loadTrips() {
  try {
    // 身份由后端从 JWT 解析
    const res = await myTrips()
    trips.value = res.data || []
  } catch {
    trips.value = []
  }
}

function initForm() {
  const r = props.reminder
  if (r) {
    form.type = r.type
    form.tripId = r.tripId || undefined
    form.advanceMinutes = r.advanceMinutes || 1440
    form.tripDay = r.tripDay || 1
    form.title = r.title
    form.content = r.content || ''
    if (r.remindTime) {
      form.remindAt = r.remindTime.slice(0, 19)
      form.time = r.remindTime.slice(11, 19) || '09:00:00'
    }
  } else {
    form.type = 'TRIP_START'
    form.tripId = props.trip?.id
    form.advanceMinutes = 1440
    form.tripDay = 1
    form.time = '09:00:00'
    form.remindAt = ''
    form.title = props.trip ? `出发提醒：${props.trip.title}` : ''
    form.content = ''
  }
}

function reset() {
  form.title = ''
  form.content = ''
  form.remindAt = ''
}

function buildPayload(): Partial<TripReminder> | null {
  if (!form.title.trim()) {
    ElMessage.warning('请输入提醒标题')
    return null
  }
  if (form.type !== 'CUSTOM' && !form.tripId) {
    ElMessage.warning('请选择关联行程')
    return null
  }
  if (form.type === 'ITINERARY' && !form.time) {
    ElMessage.warning('请选择当天提醒时间')
    return null
  }
  if (form.type === 'CUSTOM' && !form.remindAt) {
    ElMessage.warning('请选择提醒时间')
    return null
  }
  return {
    type: form.type,
    tripId: form.tripId || null,
    title: form.title.trim(),
    content: form.content.trim() || undefined,
    advanceMinutes: form.type === 'TRIP_START' ? form.advanceMinutes : undefined,
    tripDay: form.type === 'ITINERARY' ? form.tripDay : undefined,
    remindTime: form.type === 'ITINERARY' ? `2000-01-01T${form.time}` : form.remindAt || undefined
  }
}

async function submit() {
  const payload = buildPayload()
  if (!payload) return
  saving.value = true
  try {
    if (props.reminder?.id) {
      await updateReminder(props.reminder.id, payload)
      ElMessage.success('提醒已更新')
    } else {
      await createReminder(payload)
      ElMessage.success('提醒已设置')
    }
    visible.value = false
    emit('saved')
  } catch {
    // 请求拦截器已提示错误
  } finally {
    saving.value = false
  }
}

watch(
  () => props.modelValue,
  (open) => {
    if (open) {
      loadTrips()
      initForm()
    }
  }
)
</script>

<style scoped>
.reminder-form :deep(.el-form-item__label) {
  color: var(--wenlv-muted);
}

.reopen-tip {
  margin-bottom: 16px;
}

.form-tip {
  font-size: 12px;
  color: var(--wenlv-muted);
  line-height: 1.5;
}

.inline-tip {
  margin-left: 8px;
  color: var(--wenlv-muted);
  font-size: 13px;
}
</style>