/**
 * 宽表列定义与交互契约。
 *
 * 约定：
 * - `readonly` 列既不可编辑，也**不会**被 Excel 粘贴写入（RPN、风险等级等计算列）；
 * - 列宽与显隐按「用户 + 表」持久化（localStorage），刷新后保持；
 * - 单元格错误由后端 Violation 统一定位，前端只负责标红，不复制业务规则。
 */

export type WideColumnFixed = 'left' | 'right'

export type WideEditorType = 'text' | 'number' | 'select' | 'date'

/** 选择列的可选值（value 保持原始类型，后端直接收码值） */
export interface WideOption {
  label: string
  value: string | number
}

export interface WideColumn {
  field: string
  title: string
  width?: number
  minWidth?: number
  fixed?: WideColumnFixed
  align?: 'left' | 'center' | 'right'
  /** 只读列：不可编辑、粘贴跳过（如生成列 rpn / 应用层计算的等级列） */
  readonly?: boolean
  editor?: WideEditorType
  /** editor=select 时的可选值；也用于单元格按码值显示中文 */
  options?: WideOption[]
  /** 数字列的取值范围（s/o/d 为 1~10） */
  min?: number
  max?: number
  /** 行级可编辑判定：返回 false 时该行此列不可编辑（如已保存行的部件不可改挂） */
  editable?: (row: Record<string, any>) => boolean
  /** 粘贴是否允许写入；选择列/引用列设为 false，避免粘进不存在的码值 */
  pasteable?: boolean
  /** 单元格展示格式化，缺省直接显示原值（选择列按 options 显示中文） */
  formatter?: (value: unknown, row: Record<string, any>) => string
}

export interface WideColumnState {
  field: string
  visible: boolean
  width: number
}

/** 后端 Violation 定位：rowId 对应 rowKey 字段值，field 对应列 field */
export interface WideCellError {
  rowId: string | number
  field: string
  msg: string
}

export interface WidePastePayload {
  startRowId: string | number
  startField: string
  rowCount: number
  colCount: number
  /** 被跳过的只读列（粘贴内容里含有这些列的值，但未写入） */
  skippedFields: string[]
  /** 越界被丢弃的单元格数（行或列超出表格范围） */
  truncatedCells: number
}

export interface WideCellChange {
  row: Record<string, any>
  field: string
  value: unknown
}
