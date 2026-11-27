import { ref, watch } from 'vue'
import type { WideColumn, WideColumnState } from './types'

const DEFAULT_WIDTH = 120
const MIN_WIDTH = 40
const MAX_WIDTH = 800

function clampWidth(width: number): number {
  return Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, Math.round(width)))
}

/**
 * 列宽 / 显隐状态：按「用户 + 表」落 localStorage，刷新页面后恢复。
 * 列定义变了（新增列）时以列定义为默认值，历史配置按 field 对齐。
 */
export function useColumnState(columns: () => WideColumn[], storageKey: () => string) {
  const states = ref<WideColumnState[]>([])

  function build(saved: WideColumnState[] | null): WideColumnState[] {
    const savedMap = new Map((saved ?? []).map((s) => [s.field, s]))
    return columns().map<WideColumnState>((col) => {
      const s = savedMap.get(col.field)
      return {
        field: col.field,
        visible: s ? Boolean(s.visible) : true,
        width: clampWidth(s?.width || col.width || DEFAULT_WIDTH)
      }
    })
  }

  function load() {
    let saved: WideColumnState[] | null = null
    try {
      const raw = localStorage.getItem(storageKey())
      const parsed = raw ? JSON.parse(raw) : null
      if (Array.isArray(parsed)) {
        saved = parsed as WideColumnState[]
      }
    } catch {
      saved = null
    }
    states.value = build(saved)
  }

  watch(
    states,
    () => {
      try {
        localStorage.setItem(storageKey(), JSON.stringify(states.value))
      } catch {
        // 隐私模式或配额满：忽略，不影响编辑
      }
    },
    { deep: true }
  )

  function reset() {
    try {
      localStorage.removeItem(storageKey())
    } catch {
      // ignore
    }
    states.value = build(null)
  }

  function stateOf(field: string): WideColumnState | undefined {
    return states.value.find((s) => s.field === field)
  }

  function setVisible(field: string, visible: boolean) {
    const s = stateOf(field)
    if (s) {
      s.visible = visible
    }
  }

  function setWidth(field: string, width: number) {
    const s = stateOf(field)
    if (s) {
      s.width = clampWidth(width)
    }
  }

  return { states, load, reset, stateOf, setVisible, setWidth }
}
