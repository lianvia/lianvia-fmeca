<script setup lang="ts">
import { computed } from 'vue'
import type { SodCriteria } from '@/api/sod'
import type { FmScore } from '@/api/fm'

/**
 * 评分侧栏（M2-06）：点击 S/O/D 单元格浮出对应判据，
 * 展示判定标准 / 典型场景 / 取证要求，可直接点分值回填单元格，
 * 底部列出该行的评分记录（评分人、时间、依据、判据版本）。
 */
type Kind = 'S' | 'O' | 'D'

const props = defineProps<{
  visible: boolean
  kind: Kind
  currentScore: number | null
  criteria: SodCriteria[]
  version: string
  history: FmScore[]
  historyLoading: boolean
  rowLabel: string
}>()

const emit = defineEmits<{
  (e: 'update:visible', value: boolean): void
  (e: 'update:kind', value: Kind): void
  (e: 'pick', score: number): void
}>()

const KIND_LABELS: Record<Kind, string> = { S: '严重度', O: '频度', D: '探测度' }
const KINDS: Kind[] = ['S', 'O', 'D']
const KIND_HINTS: Record<Kind, string> = {
  S: '只看后果严重程度，不看发生概率与可探测性',
  O: '必须按台账/同类/厂家/专家逐级取证',
  D: '只评价现有已执行手段，不以计划代替现状'
}

const visibleValue = computed({
  get: () => props.visible,
  set: (value: boolean) => emit('update:visible', value)
})

const kindValue = computed({
  get: () => props.kind,
  set: (value: string | number) => emit('update:kind', value as Kind)
})

const items = computed(() =>
  props.criteria
    .filter((item) => item.kind === props.kind)
    .sort((a, b) => a.score - b.score)
)

function isActive(score: number): boolean {
  return Number(props.currentScore) === score
}
</script>

<template>
  <el-drawer v-model="visibleValue" direction="rtl" size="460px" :with-header="true">
    <template #header>
      <div class="sp__header">
        <span class="sp__title">{{ rowLabel }} · S/O/D 判据</span>
        <el-tag v-if="version" size="small" type="info">判据版本 {{ version }}</el-tag>
      </div>
    </template>

    <div class="sp">
      <el-tabs v-model="kindValue" class="sp__tabs">
        <el-tab-pane v-for="kind in KINDS" :key="kind" :name="kind" :label="KIND_LABELS[kind]">
          <div class="sp__hint">{{ KIND_HINTS[kind] }} · 当前分值 {{ currentScore ?? '—' }}</div>
          <div class="sp__list">
            <div
              v-for="item in items"
              :key="item.id"
              class="sp__item"
              :class="{ 'sp__item--active': isActive(item.score) }"
              @click="emit('pick', item.score)"
            >
              <div class="sp__item-head">
                <span class="sp__score">{{ item.score }}</span>
                <span class="sp__level">{{ item.levelName }}</span>
                <el-tag v-if="item.actionReq" size="small" effect="plain" class="sp__action">{{ item.actionReq }}</el-tag>
                <el-tag v-if="isActive(item.score)" size="small" type="success">当前</el-tag>
              </div>
              <div class="sp__row"><span class="sp__label">判定标准</span>{{ item.criteria }}</div>
              <div v-if="item.example" class="sp__row"><span class="sp__label">典型场景</span>{{ item.example }}</div>
              <div v-if="item.evidenceReq" class="sp__row"><span class="sp__label">取证要求</span>{{ item.evidenceReq }}</div>
            </div>
            <el-empty v-if="items.length === 0" description="判据库未加载（检查后端 /sod/criteria）" :image-size="60" />
          </div>
        </el-tab-pane>
      </el-tabs>

      <el-divider content-position="left">评分记录</el-divider>
      <div v-loading="historyLoading" class="sp__history">
        <div v-for="score in history" :key="score.id" class="sp__history-item">
          <div class="sp__history-head">
            <span>第 {{ score.scoreRound }} 轮 · S{{ score.s }} / O{{ score.o }} / D{{ score.d }}</span>
            <span class="sp__history-meta">评分人 {{ score.scorerId }} · {{ score.scoredAt }}</span>
          </div>
          <div class="sp__history-basis">{{ score.basis }}</div>
          <div class="sp__history-meta">判据版本 {{ score.criteriaVersion }}</div>
        </div>
        <el-empty v-if="!historyLoading && history.length === 0" description="尚无评分记录：保存打分后生成" :image-size="50" />
      </div>
    </div>
  </el-drawer>
</template>

<style scoped>
.sp {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.sp__header {
  display: flex;
  align-items: center;
  gap: 8px;
}

.sp__title {
  font-size: 15px;
  font-weight: 600;
}

.sp__tabs {
  flex: 1;
  min-height: 0;
}

.sp__hint {
  margin-bottom: 8px;
  font-size: 12px;
  color: #909399;
}

.sp__list {
  max-height: calc(100vh - 380px);
  overflow-y: auto;
}

.sp__item {
  padding: 8px 10px;
  margin-bottom: 8px;
  border: 1px solid #ebeef5;
  border-radius: 4px;
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}

.sp__item:hover {
  border-color: #409eff;
}

.sp__item--active {
  border-color: #67c23a;
  background: #f0f9eb;
}

.sp__item-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}

.sp__score {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  font-size: 13px;
  font-weight: 600;
  color: #fff;
  background: #409eff;
  border-radius: 4px;
}

.sp__level {
  font-size: 13px;
  font-weight: 600;
}

.sp__action {
  margin-left: auto;
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.sp__row {
  margin-top: 4px;
  font-size: 12px;
  line-height: 1.6;
  color: #303133;
}

.sp__label {
  display: inline-block;
  width: 56px;
  color: #909399;
}

.sp__history {
  flex: none;
  max-height: 220px;
  overflow-y: auto;
}

.sp__history-item {
  padding: 6px 8px;
  margin-bottom: 6px;
  font-size: 12px;
  background: #f7f8fa;
  border-radius: 4px;
}

.sp__history-head {
  display: flex;
  justify-content: space-between;
  gap: 8px;
  font-weight: 600;
}

.sp__history-basis {
  margin: 4px 0;
  line-height: 1.6;
  color: #303133;
}

.sp__history-meta {
  color: #909399;
  font-weight: 400;
}
</style>
