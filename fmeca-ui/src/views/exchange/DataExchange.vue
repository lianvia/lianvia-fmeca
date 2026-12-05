<template>
  <div class="data-page">
    <header class="page-head">
      <div>
        <h2>数据交换</h2>
        <p class="sub">Excel 两阶段导入（预检→提交）/ 列表与模板导出 / 种子差异包（新厂初始化）。</p>
      </div>
    </header>

    <el-tabs v-model="tab">
      <!-- ============ Tab 1：导入向导 ============ -->
      <el-tab-pane label="导入" name="import">
        <el-alert type="info" :closable="false" show-icon class="usage-tip"
          title="批量导入：下载模板 → 填写 → 选表上传 → 预检 → 提交。"
          description="共 5 张标准表（设备 / 部件 / 功能与 FMEA / RCM 决策 / 策略与周期），按业务编号幂等，可重复导入。预检只校验不落库，逐行列出错误；提交策略：CREATE=编号已存在则报错（默认，最安全）、UPDATE=已存在则更新、SKIP=已存在则跳过。勾选「错误行跳过」只提交通过行；不勾选时整批有错误则全部不落库。" />
        <el-steps :active="step" align-center class="wiz-steps">
          <el-step title="1 选择导入表" :description="sheet ? SHEET_LABELS[sheet] : '未选择'" />
          <el-step title="2 上传预检" :description="preview ? `${preview.totalRows} 行 / 可通过 ${preview.validRows}` : '待上传'" />
          <el-step title="3 策略与提交" :description="result ? `新增 ${result.inserted} 更新 ${result.updated}` : '待提交'" />
        </el-steps>

        <div class="wiz-bar">
          <el-select v-model="sheet" placeholder="选择导入表" style="width: 220px" @change="onSheetChange">
            <el-option v-for="o in SHEET_OPTIONS" :key="o.code" :label="o.label" :value="o.code" />
          </el-select>
          <el-upload
            :key="uploadKey"
            :auto-upload="false"
            :limit="1"
            accept=".xlsx"
            :on-change="onFileChange"
            :on-remove="onFileRemove"
          >
            <el-button :disabled="!sheet">选择 Excel 文件</el-button>
          </el-upload>
          <el-button type="primary" :disabled="!sheet || !file" :loading="previewing" @click="doPreview">
            预检
          </el-button>
          <el-button link type="primary" :disabled="!sheet" @click="downloadTpl">
            下载该表导入模板
          </el-button>
        </div>

        <!-- 预检报告 -->
        <template v-if="preview">
          <el-alert
            :type="preview.errors.length === 0 ? 'success' : 'warning'"
            :closable="false"
            class="wiz-alert"
            :title="`预检完成：共 ${preview.totalRows} 行，可通过 ${preview.validRows} 行，行级错误 ${preview.errors.length} 条`"
          />
          <el-table v-if="preview.errors.length" :data="preview.errors" size="small" border stripe class="wiz-table">
            <el-table-column prop="row" label="行号" width="80" align="center" />
            <el-table-column prop="column" label="列" width="160" />
            <el-table-column prop="reason" label="错误原因" min-width="420" show-overflow-tooltip />
          </el-table>
          <div v-else class="wiz-table muted">预检全部通过。</div>

          <div class="wiz-bar">
            <el-select v-model="strategy" style="width: 260px">
              <el-option label="CREATE：已存在编号则报错（默认）" value="CREATE" />
              <el-option label="UPDATE：已存在编号则更新" value="UPDATE" />
              <el-option label="SKIP：已存在编号则跳过" value="SKIP" />
            </el-select>
            <el-checkbox v-model="onlyPassed">错误行跳过，仅提交通过行（否则有错误时整批不落库）</el-checkbox>
            <el-button
              type="primary"
              :disabled="!preview || preview.validRows === 0"
              :loading="committing"
              @click="doCommit"
            >
              提交导入
            </el-button>
          </div>
        </template>

        <!-- 提交结果 -->
        <template v-if="result">
          <el-alert
            :type="result.rolledBack ? 'error' : result.failed ? 'warning' : 'success'"
            :closable="false"
            class="wiz-alert"
            :title="result.rolledBack
              ? '整批回滚：写入阶段发生数据库异常，未落库'
              : `提交完成：新增 ${result.inserted} / 更新 ${result.updated} / 跳过 ${result.skipped} / 失败 ${result.failed}`"
          />
          <el-table v-if="result.errors.length" :data="result.errors" size="small" border stripe class="wiz-table">
            <el-table-column prop="row" label="行号" width="80" align="center" />
            <el-table-column prop="column" label="列" width="160" />
            <el-table-column prop="reason" label="原因" min-width="420" show-overflow-tooltip />
          </el-table>
        </template>
      </el-tab-pane>

      <!-- ============ Tab 2：导出区 ============ -->
      <el-tab-pane label="导出" name="export">
        <el-alert type="info" :closable="false" show-icon class="usage-tip"
          title="导出用途：导入模板 / 业务数据列表 / 标准卡，均为 xlsx 附件下载。"
          description="导入模板是空表+填表说明，下载后按列填写，再回到「导入」页上传；业务数据列表是系统当前已有数据，用于盘点、备份或线下核对；标准卡按设备+类型导出受控发布的当前版本，供现场使用。" />
        <div class="exp-grid">
          <section class="exp-card">
            <h3>导入模板（空表 + 填表说明）</h3>
            <div class="exp-actions">
              <el-button v-for="t in TEMPLATE_SHEETS" :key="t.code" size="small" @click="doDownloadTpl(t)">
                {{ t.label }}
              </el-button>
            </div>
          </section>

          <section class="exp-card">
            <h3>业务数据列表（按当前筛选导出）</h3>
            <div class="exp-actions">
              <el-button v-for="t in LIST_EXPORTS" :key="t.entity" size="small" @click="doDownloadList(t)">
                {{ t.label }}
              </el-button>
            </div>
          </section>

          <section class="exp-card">
            <h3>标准卡（受控发布的当前版）</h3>
            <div class="exp-bar">
              <el-select v-model="cardEquipmentId" filterable placeholder="选择设备" style="width: 280px">
                <el-option v-for="eq in equipments" :key="eq.id" :label="`${eq.eqNo} ${eq.eqName}`" :value="eq.id" />
              </el-select>
              <el-select v-model="cardTypes" multiple collapse-tags style="width: 240px" placeholder="标准类型">
                <el-option label="点检" value="INSPECTION" />
                <el-option label="巡检" value="PATROL" />
                <el-option label="润滑" value="LUBE" />
                <el-option label="保养" value="PM" />
                <el-option label="SOP" value="SOP" />
              </el-select>
              <el-button type="primary" size="small" :disabled="!cardEquipmentId || cardTypes.length === 0" @click="doStdCard">
                导出标准卡
              </el-button>
            </div>
          </section>

        </div>
      </el-tab-pane>

      <!-- ============ Tab 3：种子差异包 ============ -->
      <el-tab-pane label="种子包" name="seedpack">
        <el-alert type="info" :closable="false" show-icon class="usage-tip"
          title="种子差异包：把本厂方法基线搬到新厂，或做环境同步。"
          description="使用场景：新厂初始化（先建好全局字典/SOD 判据/系统参数/15 项检查/模板库，再录入本厂设备数据），或把一套环境的配置同步到另一套。流程：①源厂「导出种子包」得 zip → ②目标厂「选择种子包」→ ③「预检差异」查看每张表新增/修改/未变 → ④选模式提交。包内为 10 张全局表 JSON，不含设备/FMEA 等业务数据。" />
        <el-alert type="warning" :closable="false" show-icon class="usage-tip usage-tip--tight"
          title="ADD_ONLY vs MERGE 怎么选：新厂初始化用 ADD_ONLY，环境同步用 MERGE。"
          description="ADD_ONLY 只插入目标厂没有的行，不覆盖界面上已有的人工编辑（最安全）；MERGE 按自然键新增并更新，会用源厂内容覆盖目标厂同名配置——若目标厂已改过字典/判据/模板，请先核对预检里的「修改」明细再提交。" />
        <div class="wiz-bar">
          <el-button type="primary" :loading="spExporting" @click="doSeedExport">导出种子包（zip）</el-button>
          <el-upload
            :key="spUploadKey"
            :auto-upload="false"
            :limit="1"
            accept=".zip"
            :on-change="onSeedFileChange"
            :on-remove="() => (seedFile = null)"
          >
            <el-button>选择种子包</el-button>
          </el-upload>
          <el-button :disabled="!seedFile" :loading="spPreviewing" @click="doSeedPreview">预检差异</el-button>
        </div>

        <template v-if="spPreview">
          <el-table :data="spPreview.tables" size="small" border stripe class="wiz-table">
            <el-table-column prop="table" label="表" width="180" />
            <el-table-column prop="added" label="新增" width="80" align="center" />
            <el-table-column prop="updated" label="修改" width="80" align="center" />
            <el-table-column prop="unchanged" label="未变" width="80" align="center" />
            <el-table-column label="明细" min-width="360">
              <template #default="{ row }">
                <span class="muted">{{ row.actions.length ? row.actions.join('；') : '—' }}</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="wiz-bar">
            <el-button type="warning" :disabled="spPreview.totalRows === 0" :loading="spCommitting" @click="doSeedCommit('ADD_ONLY')">
              ADD_ONLY 提交（仅新增）
            </el-button>
            <el-button type="primary" :disabled="spPreview.totalRows === 0" :loading="spCommitting" @click="doSeedCommit('MERGE')">
              MERGE 提交（新增+更新）
            </el-button>
          </div>
        </template>
        <template v-if="spResult">
          <el-alert
            :type="spResult.inserted + spResult.updated === 0 ? 'info' : 'success'"
            :closable="false"
            class="wiz-alert"
            :title="`${spResult.mode} 提交完成：新增 ${spResult.inserted} / 更新 ${spResult.updated}`"
          />
        </template>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  SHEET_OPTIONS,
  SHEET_LABELS,
  TEMPLATE_SHEETS,
  LIST_EXPORTS,
  importPreview,
  importCommit,
  downloadTemplate,
  downloadList,
  downloadStdCard,
  seedPackExport,
  seedPackPreview,
  seedPackCommit,
  type SheetCode,
  type ImportStrategy,
  type ImportPreview,
  type ImportCommitResult,
  type SeedPackPreview,
  type SeedPackResult
} from '@/api/exchange'
import { pageEquipment, type Equipment } from '@/api/md'

const tab = ref('import')

// ---------- 导入向导 ----------
const step = ref(0)
const sheet = ref<SheetCode | ''>('')
const file = ref<File | null>(null)
const uploadKey = ref(0)
const previewing = ref(false)
const committing = ref(false)
const preview = ref<ImportPreview | null>(null)
const result = ref<ImportCommitResult | null>(null)
const strategy = ref<ImportStrategy>('CREATE')
const onlyPassed = ref(true)

function onSheetChange() {
  preview.value = null
  result.value = null
  file.value = null
  uploadKey.value++
  step.value = 1
}

function onFileChange(_: unknown, __: unknown, uploadFile: { raw?: File }) {
  if (uploadFile?.raw) {
    file.value = uploadFile.raw
    preview.value = null
    result.value = null
    step.value = 2
  }
}

function onFileRemove() {
  file.value = null
  preview.value = null
  result.value = null
  step.value = 1
}

async function doPreview() {
  if (!sheet.value || !file.value) return
  previewing.value = true
  result.value = null
  try {
    preview.value = await importPreview(sheet.value, file.value)
    ElMessage.success(`预检完成：${preview.value.totalRows} 行，可通过 ${preview.value.validRows} 行`)
  } catch (e) {
    preview.value = null
    ElMessage.error((e as Error).message)
  } finally {
    previewing.value = false
  }
}

async function doCommit() {
  if (!sheet.value || !file.value || !preview.value) return
  committing.value = true
  try {
    result.value = await importCommit(sheet.value, file.value, strategy.value, onlyPassed.value)
    step.value = 3
    ElMessage.success(
      result.value.rolledBack ? '整批回滚' : `提交完成：新增 ${result.value.inserted}，更新 ${result.value.updated}`
    )
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    committing.value = false
  }
}

async function downloadTpl() {
  if (!sheet.value) return
  const t = TEMPLATE_SHEETS.find((x) => x.code === sheet.value)
  if (!t) return
  await doDownloadTpl(t)
}

async function doDownloadTpl(t: (typeof TEMPLATE_SHEETS)[number]) {
  try {
    await downloadTemplate(t.code, t.filename)
    ElMessage.success(`已下载：${t.filename}`)
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

async function doDownloadList(t: (typeof LIST_EXPORTS)[number]) {
  try {
    await downloadList(t.entity, t.filename)
    ElMessage.success(`已下载：${t.filename}`)
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}

// ---------- 导出区 ----------
const equipments = ref<Equipment[]>([])
const cardEquipmentId = ref<number | null>(null)
const cardTypes = ref<string[]>([])

onMounted(async () => {
  try {
    const page = await pageEquipment({ current: 1, size: 200 })
    equipments.value = page.records ?? []
  } catch {
    equipments.value = []
  }
})

async function doStdCard() {
  if (!cardEquipmentId.value || cardTypes.value.length === 0) return
  try {
    await downloadStdCard(cardEquipmentId.value, cardTypes.value.join(','), `标准卡-${cardEquipmentId.value}.xlsx`)
    ElMessage.success('标准卡已下载')
  } catch (e) {
    ElMessage.error((e as Error).message)
  }
}


// ---------- 种子差异包 ----------
const spExporting = ref(false)
const spPreviewing = ref(false)
const spCommitting = ref(false)
const seedFile = ref<File | null>(null)
const spUploadKey = ref(0)
const spPreview = ref<SeedPackPreview | null>(null)
const spResult = ref<SeedPackResult | null>(null)

async function doSeedExport() {
  spExporting.value = true
  try {
    await seedPackExport()
    ElMessage.success('种子包已下载（zip，10 张全局表）')
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    spExporting.value = false
  }
}

function onSeedFileChange(_: unknown, __: unknown, uploadFile: { raw?: File }) {
  if (uploadFile?.raw) {
    seedFile.value = uploadFile.raw
    spPreview.value = null
    spResult.value = null
  }
}

async function doSeedPreview() {
  if (!seedFile.value) return
  spPreviewing.value = true
  spResult.value = null
  try {
    spPreview.value = await seedPackPreview(seedFile.value)
    ElMessage.success(`预检完成：共 ${spPreview.value.totalRows} 行`)
  } catch (e) {
    spPreview.value = null
    ElMessage.error((e as Error).message)
  } finally {
    spPreviewing.value = false
  }
}

async function doSeedCommit(mode: 'ADD_ONLY' | 'MERGE') {
  if (!seedFile.value || !spPreview.value) return
  spCommitting.value = true
  try {
    spResult.value = await seedPackCommit(seedFile.value, mode)
    ElMessage.success(`${mode} 提交完成：新增 ${spResult.value.inserted}，更新 ${spResult.value.updated}`)
  } catch (e) {
    ElMessage.error((e as Error).message)
  } finally {
    spCommitting.value = false
  }
}
</script>

<style scoped>
.data-page {
  padding: 18px 22px;
}
.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  margin-bottom: 14px;
}
.page-head h2 {
  margin: 0 0 4px;
}
.sub {
  color: var(--el-text-color-secondary);
  font-size: 13px;
  margin: 0;
}
.wiz-steps {
  margin: 6px 0 18px;
}
.wiz-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 14px 0;
  flex-wrap: wrap;
}
.wiz-alert {
  margin: 12px 0;
}
.usage-tip {
  margin: 6px 0 14px;
}
.usage-tip :deep(.el-alert__title) {
  font-size: 13px;
  line-height: 1.5;
  white-space: normal;
}
.usage-tip :deep(.el-alert__description) {
  font-size: 12px;
  line-height: 1.7;
  margin: 6px 0 0;
}
.usage-tip--tight {
  margin-top: -6px;
}
.wiz-table {
  margin-bottom: 10px;
}
.muted {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}
.exp-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
}
.exp-card {
  border: 1px solid var(--el-border-color-light);
  border-radius: 8px;
  padding: 14px 16px;
}
.exp-card h3 {
  margin: 0 0 10px;
  font-size: 14px;
}
.exp-actions {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}
.exp-bar {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}
</style>
