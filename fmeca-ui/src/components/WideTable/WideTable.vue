<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type {
  WideCellChange,
  WideCellError,
  WideColumn,
  WidePastePayload
} from './types'
import { useColumnState } from './useColumnState'
import { useCellErrors } from './useCellErrors'

const props = withDefaults(
  defineProps<{
    /** 表标识：列宽/显隐按「用户 + 表」持久化，如 fmea、std-inspection */
    tableKey: string
    columns: WideColumn[]
    data: Record<string, any>[]
    /** 行主键字段，错误定位与 vxe 虚拟滚动都用它 */
    rowKey?: string
    /** 当前用户标识；缺省读 localStorage 的 fmeca:userKey，再退回 anonymous */
    userKey?: string
    height?: number | string
    emptyText?: string
    /** 是否显示行操作列（内容由 #actions 插槽提供） */
    showActions?: boolean
    actionWidth?: number
    actionTitle?: string
    /** 是否显示首列勾选框（供批量操作使用，默认关闭） */
    selectable?: boolean
    /**
     * 树形模式：数据为父节点数组，子节点放在 children 字段。
     * 约定父节点带 `__group: true` 与 `__groupLabel`，父节点不可编辑/勾选/粘贴。
     */
    tree?: boolean
  }>(),
  {
    rowKey: 'id',
    userKey: '',
    height: '100%',
    emptyText: '暂无数据',
    showActions: false,
    actionWidth: 92,
    actionTitle: '操作',
    selectable: false,
    tree: false
  }
)

const emit = defineEmits<{
  (e: 'update:data', data: Record<string, any>[]): void
  (e: 'cell-change', payload: WideCellChange): void
  (e: 'paste', payload: WidePastePayload): void
  (e: 'cell-click', payload: { row: Record<string, any>; field: string }): void
  (e: 'selection-change', rows: Record<string, any>[]): void
}>()

const tableRef = ref<any>(null)
const wrapperRef = ref<HTMLDivElement>()

function onSelectionChange() {
  emit('selection-change', (tableRef.value?.getCheckboxRecords?.() ?? []) as Record<string, any>[])
}

function clearSelection() {
  tableRef.value?.clearCheckboxRow?.()
  emit('selection-change', [])
}

const effectiveUser = computed(
  () => props.userKey || localStorage.getItem('fmeca:userKey') || 'anonymous'
)
const storageKey = computed(() => `fmeca:wide-table:${effectiveUser.value}:${props.tableKey}`)

const { states, load, reset, stateOf, setVisible, setWidth } = useColumnState(
  () => props.columns,
  () => storageKey.value
)
const { setErrors, clearErrors, errorOf } = useCellErrors(props.rowKey)

load()
watch(storageKey, load)

/** 当前可见列（列宽取持久化值） */
const visibleColumns = computed(() => {
  const defs = new Map(props.columns.map((col) => [col.field, col]))
  return states.value
    .filter((s) => s.visible)
    .map((s) => {
      const def = defs.get(s.field)
      return def ? { ...def, width: s.width } : null
    })
    .filter((col): col is WideColumn & { width: number } => col !== null)
})

const readonlyFields = computed(() =>
  props.columns.filter((col) => col.readonly).map((col) => col.field)
)

function isReadonly(field: string): boolean {
  return readonlyFields.value.includes(field)
}

function display(row: Record<string, any>, col: WideColumn): string {
  if (props.tree && row.__group) {
    // 分组行只在部件列显示标题，其余列留空，避免把汇总行误读成业务数据
    return col.field === 'componentId' ? String(row.__groupLabel ?? '') : ''
  }
  const value = row[col.field]
  if (col.formatter) {
    return col.formatter(value, row)
  }
  if (value === null || value === undefined) {
    return ''
  }
  if (col.options) {
    const hit = col.options.find((opt) => String(opt.value) === String(value))
    if (hit) {
      return hit.label
    }
  }
  return String(value)
}

function cellClassName({ row, column }: any): string {
  return errorOf(row, column.field) ? 'wt-cell-error' : ''
}

function rowClassName({ row }: any): string {
  return props.tree && row.__group ? 'wt-group-row' : ''
}

function canCheck({ row }: { row: Record<string, any> }): boolean {
  return !row.__group
}

function beforeEdit({ row, column }: any): boolean {
  if (props.tree && row.__group) {
    return false
  }
  if (isReadonly(column.field)) {
    return false
  }
  const col = props.columns.find((item) => item.field === column.field)
  return col?.editable ? col.editable(row) : true
}

function closeEdit() {
  tableRef.value?.clearEdit?.()
}

/** 数字列在退出编辑时归一为 number，避免后端拿到 "3" 这种字符串 */
function onEditClosed({ row, column }: any) {
  const col = props.columns.find((item) => item.field === column.field)
  if (col?.editor === 'number') {
    const raw = row[col.field]
    if (raw === '' || raw === null || raw === undefined) {
      row[col.field] = null
    } else if (typeof raw === 'string' && Number.isFinite(Number(raw))) {
      row[col.field] = Number(raw)
    }
  }
  emit('cell-change', { row, field: column.field, value: row[column.field] })
}

/** 记住起始单元格；若未进入编辑态（如点到只读列），把焦点移到容器以接收粘贴 */
const activeCell = ref<{ rowIndex: number; field: string } | null>(null)

function onCellClick({ row, rowIndex, column }: any) {
  if (props.tree && row.__group) {
    activeCell.value = null
    return
  }
  activeCell.value = { rowIndex, field: column.field }
  emit('cell-click', { row, field: column.field })
  window.setTimeout(() => {
    const active = document.activeElement as HTMLElement | null
    if (!active || !wrapperRef.value?.contains(active) || active.tagName !== 'INPUT') {
      wrapperRef.value?.focus({ preventScroll: true })
    }
  }, 0)
}

function normalizeValue(raw: string, col: WideColumn): unknown {
  const text = raw.trim()
  if (col.editor === 'number') {
    if (text === '') {
      return null
    }
    const num = Number(text)
    return Number.isFinite(num) ? num : text
  }
  return text
}

/**
 * Excel 粘贴：按列位置映射，从当前单元格起向右、向下写。
 * - 只读列（RPN / 风险等级等）跳过，原值不变；
 * - 超出表格行列范围的部分直接丢弃并提示。
 */
function handlePaste(event: ClipboardEvent) {
  const text = event.clipboardData?.getData('text/plain') ?? ''
  if (!text) {
    return
  }
  if (props.tree) {
    // 树形视图的行索引包含分组行与折叠状态，整块粘贴会错位；逐格编辑不受影响
    ElMessage.warning('树形视图不支持整块粘贴，请逐格编辑或切换为平铺视图')
    return
  }
  const target = event.target as HTMLElement | null
  const inEditor = target?.tagName === 'INPUT' || target?.tagName === 'TEXTAREA'
  const isBlock = /[\t\n\r]/.test(text)
  // 编辑态下的单值粘贴交给输入框原生行为；块粘贴（含 Tab/换行）按 Excel 习惯从当前单元格铺开
  if (inEditor && !isBlock) {
    return
  }
  const start = activeCell.value
  if (!start) {
    ElMessage.warning('请先点选起始单元格再粘贴')
    return
  }
  event.preventDefault()
  if (inEditor) {
    closeEdit()
  }

  const cols = visibleColumns.value
  const startColIndex = cols.findIndex((col) => col.field === start.field)
  if (startColIndex < 0) {
    return
  }

  const lines = text.replace(/\r\n/g, '\n').replace(/\r/g, '\n').split('\n')
  while (lines.length > 0 && lines[lines.length - 1] === '') {
    lines.pop()
  }

  const skippedFields = new Set<string>()
  let rowCount = 0
  let colCount = 0
  let truncatedCells = 0

  lines.forEach((line, rowOffset) => {
    const targetRow = props.data[start.rowIndex + rowOffset]
    const cells = line.split('\t')
    colCount = Math.max(colCount, cells.length)
    if (!targetRow) {
      truncatedCells += cells.length
      return
    }
    rowCount += 1
    cells.forEach((raw, colOffset) => {
      const targetCol = cols[startColIndex + colOffset]
      if (!targetCol) {
        truncatedCells += 1
        return
      }
      if (targetCol.readonly || targetCol.pasteable === false) {
        if (raw.trim() !== '') {
          skippedFields.add(targetCol.field)
        }
        return
      }
      targetRow[targetCol.field] = normalizeValue(raw, targetCol)
    })
  })

  const payload: WidePastePayload = {
    startRowId: props.data[start.rowIndex]?.[props.rowKey],
    startField: start.field,
    rowCount,
    colCount,
    skippedFields: [...skippedFields],
    truncatedCells
  }

  if (skippedFields.size > 0) {
    const titles = [...skippedFields]
      .map((field) => props.columns.find((col) => col.field === field)?.title ?? field)
      .join('、')
    ElMessage.warning(`已跳过只读/选择列：${titles}（原值保持不变）`)
  }
  if (truncatedCells > 0) {
    ElMessage.warning(`粘贴超出表格范围，${truncatedCells} 个单元格已丢弃`)
  }
  ElMessage.success(`已粘贴 ${rowCount} 行 × ${colCount} 列`)

  emit('update:data', props.data)
  emit('paste', payload)
}

function onResizableChange({ column }: any) {
  const width = column?.resizeWidth ?? column?.width
  if (width) {
    setWidth(column.field, width)
  }
}

function refreshColumns() {
  nextTick(() => {
    tableRef.value?.refreshColumn?.()
  })
}

function onVisibleChange(field: string, visible: unknown) {
  const nextVisible = Boolean(visible)
  if (!nextVisible && states.value.filter((s) => s.visible).length <= 1) {
    ElMessage.warning('至少保留一列')
    return
  }
  setVisible(field, nextVisible)
  refreshColumns()
}

function onWidthChange(field: string, width: unknown) {
  if (typeof width === 'number' && width > 0) {
    setWidth(field, width)
    refreshColumns()
  }
}

function resetColumnConfig() {
  reset()
  refreshColumns()
  ElMessage.success('列配置已恢复默认')
}

defineExpose({
  setErrors: (errors: WideCellError[]) => setErrors(errors),
  clearErrors,
  clearSelection,
  closeEdit,
  resetColumnConfig,
  getColumnStates: () => states.value.map((s) => ({ ...s }))
})
</script>

<template>
  <div class="wt">
    <div class="wt-toolbar">
      <div class="wt-toolbar__left">
        <slot name="toolbar" />
      </div>
      <div class="wt-toolbar__right">
        <span class="wt-toolbar__tip">只读/选择列不参与粘贴</span>
        <el-popover placement="bottom-end" :width="340" trigger="click">
          <template #reference>
            <el-button size="small">列设置</el-button>
          </template>
          <div class="wt-col-panel">
            <div class="wt-col-panel__head">
              <span>列宽 / 显隐</span>
              <el-button link type="primary" size="small" @click="resetColumnConfig">恢复默认</el-button>
            </div>
            <div class="wt-col-panel__list">
              <div v-for="col in props.columns" :key="col.field" class="wt-col-panel__row">
                <el-checkbox
                  :model-value="stateOf(col.field)?.visible ?? true"
                  @change="onVisibleChange(col.field, $event)"
                >
                  <span :class="{ 'wt-col-panel__readonly': col.readonly }">{{ col.title }}</span>
                </el-checkbox>
                <el-input-number
                  :model-value="stateOf(col.field)?.width"
                  :min="40"
                  :max="800"
                  :step="10"
                  size="small"
                  controls-position="right"
                  @change="onWidthChange(col.field, $event)"
                />
              </div>
            </div>
          </div>
        </el-popover>
      </div>
    </div>

    <div ref="wrapperRef" class="wt-body" tabindex="0" @paste="handlePaste">
      <vxe-table
        ref="tableRef"
        border
        :height="props.height"
        :data="props.data"
        :row-config="props.tree ? { keyField: props.rowKey, useKey: true, height: 36, isHover: true } : { keyField: props.rowKey, height: 36, isHover: true }"
        :tree-config="props.tree ? { children: 'children', expandAll: true, indent: 18, line: true } : undefined"
        :checkbox-config="props.tree ? { checkMethod: canCheck } : undefined"
        :column-config="{ resizable: true, isHover: true }"
        :edit-config="{ trigger: 'click', mode: 'cell', showIcon: false, beforeEditMethod: beforeEdit }"
        :scroll-y="props.tree ? { enabled: false } : { enabled: true, gt: 50 }"
        :scroll-x="{ enabled: true }"
        :cell-class-name="cellClassName"
        :row-class-name="rowClassName"
        :empty-text="props.emptyText"
        @cell-click="onCellClick"
        @edit-closed="onEditClosed"
        @resizable-change="onResizableChange"
        @checkbox-change="onSelectionChange"
        @checkbox-all="onSelectionChange"
      >
        <vxe-column v-if="props.selectable" type="checkbox" width="44" fixed="left" />
        <vxe-column
          v-for="col in visibleColumns"
          :key="col.field"
          :field="col.field"
          :title="col.title"
          :width="col.width"
          :min-width="col.minWidth"
          :fixed="col.fixed"
          :align="col.align || 'left'"
          :class-name="col.readonly ? 'wt-col-readonly' : ''"
          :edit-render="col.readonly ? undefined : {}"
        >
          <template #default="{ row }">
            <span
              class="wt-cell"
              :class="{ 'wt-cell--error': !!errorOf(row, col.field) }"
              :title="errorOf(row, col.field) || undefined"
            >
              {{ display(row, col) }}
              <i v-if="errorOf(row, col.field)" class="wt-cell__flag">!</i>
            </span>
          </template>
          <template #edit="{ row }">
            <select
              v-if="col.editor === 'select'"
              v-model="row[col.field]"
              class="wt-editor wt-editor--select"
              @change="closeEdit"
              @keydown.esc.prevent="closeEdit"
              @blur="closeEdit"
            >
              <option :value="null">（空）</option>
              <option v-for="opt in col.options" :key="opt.value" :value="opt.value">
                {{ opt.label }}
              </option>
            </select>
            <input
              v-else-if="!col.readonly"
              v-model="row[col.field]"
              class="wt-editor"
              :type="col.editor === 'number' ? 'number' : col.editor === 'date' ? 'date' : 'text'"
              :min="col.min"
              :max="col.max"
              @keydown.enter.prevent="closeEdit"
              @keydown.esc.prevent="closeEdit"
              @blur="closeEdit"
            />
          </template>
        </vxe-column>
        <vxe-column
          v-if="props.showActions"
          field="__actions"
          :title="props.actionTitle"
          :width="props.actionWidth"
          fixed="right"
          align="center"
        >
          <template #default="{ row }">
            <slot name="actions" :row="row" />
          </template>
        </vxe-column>
      </vxe-table>
    </div>
  </div>
</template>

<style scoped>
.wt {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
  background: #fff;
  border-radius: 4px;
}

.wt-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 12px;
  border-bottom: 1px solid #e4e7ed;
  flex: none;
}

.wt-toolbar__left,
.wt-toolbar__right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.wt-toolbar__tip {
  font-size: 12px;
  color: #909399;
}

.wt-body {
  flex: 1;
  min-height: 0;
  outline: none;
}

.wt-col-panel__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
  font-weight: 600;
}

.wt-col-panel__list {
  max-height: 360px;
  overflow: auto;
}

.wt-col-panel__row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 2px 0;
}

.wt-col-panel__readonly {
  color: #909399;
}

.wt-cell {
  display: inline-block;
  width: 100%;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
  vertical-align: middle;
}

.wt-cell--error {
  color: #f56c6c;
}

.wt-cell__flag {
  display: inline-block;
  width: 14px;
  height: 14px;
  margin-left: 2px;
  line-height: 14px;
  text-align: center;
  font-size: 10px;
  font-style: normal;
  color: #fff;
  background: #f56c6c;
  border-radius: 50%;
  vertical-align: middle;
}

.wt-editor {
  width: 100%;
  height: 26px;
  padding: 0 4px;
  border: 1px solid #409eff;
  border-radius: 2px;
  outline: none;
  font-size: 13px;
  background: #fff;
}

.wt-editor--select {
  padding: 0 2px;
}

:deep(.wt-group-row) {
  background: #f0f5ff;
  font-weight: 600;
}

:deep(.wt-col-readonly) {
  background: #fafafa;
}

:deep(.wt-cell-error) {
  background: #fef0f0;
}

:deep(.vxe-body--column) {
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
</style>
