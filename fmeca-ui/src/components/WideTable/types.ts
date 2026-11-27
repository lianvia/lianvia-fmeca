/**
 * 宽表列定义与交互契约。
 *
 * 约定：
 * - `readonly` 列既不可编辑，也**不会**被 Excel 粘贴写入（RPN、风险等级等计算列）；
 * - 列宽与显隐按「用户 + 表」持久化（localStorage），刷新后保持；
 * - 单元格错误由后端 Violation 统一定位，前端只负责标红，不复制业务规则。
 */

export type WideColumnFixed = 'left' | 'right'

export type WideEditorType = 'text' | 'number'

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
  /** 单元格展示格式化，缺省直接显示原值 */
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
