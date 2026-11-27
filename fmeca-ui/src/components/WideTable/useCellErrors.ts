import { ref } from 'vue'
import type { WideCellError } from './types'

/**
 * 单元格错误态：key = rowId + field，供 cell-class 与悬浮提示定位。
 * 由页面把后端返回的 Violation 列表整体置换进来，一次标红全部违规项。
 */
export function useCellErrors(rowKey: string) {
  const errorMap = ref<Map<string, string>>(new Map())

  function setErrors(errors: WideCellError[]) {
    const next = new Map<string, string>()
    for (const item of errors) {
      next.set(`${item.rowId}::${item.field}`, item.msg)
    }
    errorMap.value = next
  }

  function clearErrors() {
    errorMap.value = new Map()
  }

  function errorOf(row: Record<string, any> | null | undefined, field: string): string {
    if (!row) {
      return ''
    }
    return errorMap.value.get(`${row[rowKey]}::${field}`) ?? ''
  }

  return { setErrors, clearErrors, errorOf }
}
