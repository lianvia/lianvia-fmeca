<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import WideTable from '@/components/WideTable/WideTable.vue'
import type { WideCellError, WideColumn, WidePastePayload } from '@/components/WideTable/types'

/**
 * 宽表组件验收页（M2-04）。
 * 只用于手工/自动化验证组件的列配置持久化、粘贴、虚拟滚动与错误态；
 * 真正的 FMEA 31 列页在 M2-05。
 */

const tableRef = ref<InstanceType<typeof WideTable> | null>(null)
const rowTotal = ref(20)
const rows = ref<Record<string, any>[]>([])
const lastPaste = ref<WidePastePayload | null>(null)
const lastChange = ref('')

const columns: WideColumn[] = [
  { field: 'seq', title: '序号', width: 70, align: 'center', fixed: 'left' },
  { field: 'eqNo', title: '设备编号', width: 120, fixed: 'left' },
  { field: 'compName', title: '部件名称', width: 110 },
  { field: 'failureMode', title: '失效模式', width: 160 },
  { field: 'failureEffect', title: '失效影响', width: 200 },
  { field: 's', title: '严重度S', width: 90, align: 'center', editor: 'number' },
  { field: 'o', title: '频度O', width: 90, align: 'center', editor: 'number' },
  { field: 'd', title: '探测度D', width: 90, align: 'center', editor: 'number' },
  { field: 'rpn', title: 'RPN', width: 90, align: 'center', readonly: true },
  { field: 'riskLevel', title: '风险等级', width: 100, align: 'center', readonly: true },
  { field: 'measure', title: '建议措施', width: 220 },
  { field: 'owner', title: '责任人', width: 100 }
]

function buildRows(total: number) {
  rowTotal.value = total
  rows.value = Array.from({ length: total }, (_, index) => {
    const s = (index % 9) + 1
    const o = (index % 5) + 2
    const d = (index % 7) + 1
    const rpn = s * o * d
    return {
      id: index + 1,
      seq: index + 1,
      eqNo: `EQ-PK1-${String((index % 12) + 1).padStart(3, '0')}`,
      compName: `部件-${(index % 8) + 1}`,
      failureMode: `示例失效模式 ${index + 1}`,
      failureEffect: '设备停机 / 产品质量下降',
      s,
      o,
      d,
      rpn,
      riskLevel: rpn >= 100 ? '高' : rpn >= 50 ? '中' : '低',
      measure: '',
      owner: ''
    }
  })
  tableRef.value?.clearErrors()
}

function mockErrors() {
  if (rows.value.length === 0) {
    return
  }
  const errors: WideCellError[] = [
    { rowId: rows.value[0].id, field: 's', msg: '严重度需写明判定依据（≥20 字，含文件编号或日期）' },
    { rowId: rows.value[0].id, field: 'measure', msg: '探测措施为“无”时必须说明理由' },
    { rowId: rows.value[1]?.id ?? rows.value[0].id, field: 'failureEffect', msg: '失效影响需描述可判定的后果' }
  ]
  tableRef.value?.setErrors(errors)
  ElMessage.success(`已标记 ${errors.length} 个单元格错误`)
}

function clearErrors() {
  tableRef.value?.clearErrors()
}

function resetColumns() {
  tableRef.value?.resetColumnConfig()
}

function onPaste(payload: WidePastePayload) {
  lastPaste.value = payload
}

function onCellChange(payload: { row: Record<string, any>; field: string; value: unknown }) {
  lastChange.value = `行 ${payload.row.id} · ${payload.field} = ${payload.value ?? '(空)'}`
}

onMounted(() => {
  buildRows(rowTotal.value)
  if (import.meta.env.DEV) {
    // 供自动化验收读取组件内部状态，生产构建不会包含
    ;(window as any).__wtDemo = {
      getRows: () => rows.value,
      getPaste: () => lastPaste.value,
      setErrors: (errors: WideCellError[]) => tableRef.value?.setErrors(errors)
    }
  }
})
</script>

<template>
  <div class="demo">
    <div class="demo__table">
      <WideTable
        ref="tableRef"
        table-key="dev-wide-table"
        user-key="admin"
        :columns="columns"
        :data="rows"
        @paste="onPaste"
        @cell-change="onCellChange"
      >
        <template #toolbar>
          <el-button size="small" :type="rowTotal === 20 ? 'primary' : 'default'" @click="buildRows(20)">
            20 行
          </el-button>
          <el-button size="small" :type="rowTotal === 1000 ? 'primary' : 'default'" @click="buildRows(1000)">
            1000 行
          </el-button>
          <el-button size="small" @click="mockErrors">模拟校验错误</el-button>
          <el-button size="small" @click="clearErrors">清除错误</el-button>
          <el-button size="small" @click="resetColumns">恢复默认列</el-button>
        </template>
      </WideTable>
    </div>

    <div class="demo__log">
      <span>最近粘贴：</span>
      <span v-if="lastPaste">
        起始 {{ lastPaste.startField }} · {{ lastPaste.rowCount }} 行 × {{ lastPaste.colCount }} 列 ·
        跳过只读列 {{ lastPaste.skippedFields.length ? lastPaste.skippedFields.join('、') : '无' }} ·
        越界丢弃 {{ lastPaste.truncatedCells }}
      </span>
      <span v-else>—</span>
      <span class="demo__log-sep">|</span>
      <span>最近编辑：</span>
      <span>{{ lastChange || '—' }}</span>
    </div>
  </div>
</template>

<style scoped>
.demo {
  display: flex;
  flex-direction: column;
  gap: 8px;
  height: 100%;
  min-height: 0;
}

.demo__table {
  flex: 1;
  min-height: 0;
}

.demo__log {
  flex: none;
  padding: 6px 12px;
  font-size: 12px;
  color: #606266;
  background: #fff;
  border-radius: 4px;
}

.demo__log-sep {
  margin: 0 8px;
  color: #dcdfe6;
}
</style>
