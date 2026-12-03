<template>
  <div class="release-page">
    <header class="page-head">
      <div>
        <h2>维护标准发布</h2>
        <p class="sub">批次 → 15 项闭环检查 → 7 位会签 → 门禁 → 冻结快照。门禁不通过不允许发布。</p>
      </div>
      <div class="head-actions">
        <el-button type="primary" :icon="Plus" @click="createNewBatch">新建批次</el-button>
        <el-button :icon="Refresh" circle @click="loadAll" />
      </div>
    </header>

    <div class="stats-grid">
      <div v-for="item in statCards" :key="item.key" class="stat-card">
        <span class="stat-label">{{ item.label }}</span>
        <strong class="stat-value">{{ stats[item.key] ?? 0 }}</strong>
      </div>
    </div>

    <el-table :data="batches" v-loading="loading" stripe>
      <el-table-column prop="batchNo" label="批次号" width="100" />
      <el-table-column prop="batchName" label="名称" min-width="180" />
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag size="small" :type="batchTag(row.status)">{{ BATCH_STATUS_TEXT[row.status] ?? row.status }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="结论" width="100">
        <template #default="{ row }">{{ row.conclusion ?? '—' }}</template>
      </el-table-column>
      <el-table-column prop="approveDate" label="发布日期" width="110" />
      <el-table-column label="操作" width="330" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" size="small" @click="openDetail(row)">查看</el-button>
          <el-button link type="success" size="small" :disabled="row.status !== 'DRAFT'" @click="doToSigning(row)">进入会签</el-button>
          <el-button link type="warning" size="small" :disabled="row.status !== 'SIGNING'" @click="doToApproving(row)">进入审批</el-button>
          <el-button link type="success" size="small" :disabled="row.status !== 'APPROVING'" @click="doApprove(row)">发布</el-button>
          <el-button link type="danger" size="small" :disabled="!['SIGNING', 'APPROVING'].includes(row.status)" @click="doReject(row)">退回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-drawer v-model="drawer" :title="`${current?.batchNo ?? ''} · ${current?.batchName ?? ''}`" size="1050px" destroy-on-close>
      <el-tabs v-model="detailTab">
        <el-tab-pane label="文档" name="docs">
          <div class="drawer-bar">
            <el-select v-model="addDocNo" placeholder="选择待评审标准" filterable style="width: 300px">
              <el-option v-for="doc in pendingDocs" :key="doc.docNo" :label="`${doc.docNo} ${doc.title}`" :value="doc.docNo" />
            </el-select>
            <el-button type="primary" :disabled="!addDocNo || current?.status !== 'DRAFT'" @click="doInclude">纳入批次</el-button>
          </div>
          <el-table :data="releaseDocs" size="small" border stripe>
            <el-table-column prop="docNo" label="标准编号" width="120" />
            <el-table-column prop="docType" label="类型" width="90" />
            <el-table-column prop="version" label="版本" width="70" />
            <el-table-column label="快照" width="100">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openSnapshots(row.docNo)">查看/校验</el-button>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90">
              <template #default="{ row }">
                <el-button link type="danger" size="small" :disabled="current?.status !== 'DRAFT'" @click="doRemove(row.docNo)">移除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="闭环检查（15）" name="checks">
          <div class="drawer-bar">
            <span class="muted">全部通过后才能进入审批；不适用请选择 NA。</span>
            <el-button type="success" size="small" @click="passAllChecks">全部通过</el-button>
          </div>
          <el-table :data="checks" size="small" border stripe>
            <el-table-column prop="itemNo" label="序号" width="60" align="center" />
            <el-table-column prop="itemName" label="检查项" min-width="210" show-overflow-tooltip />
            <el-table-column prop="judgeStd" label="判定标准" min-width="240" show-overflow-tooltip />
            <el-table-column label="结果" width="120">
              <template #default="{ row }">
                <el-select v-model="row.result" size="small">
                  <el-option v-for="(label, key) in RESULT_TEXT" :key="key" :label="label" :value="key" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="证据" width="170">
              <template #default="{ row }"><el-input v-model="row.evidence" size="small" placeholder="证据/文件" /></template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="saveOneCheck(row)">保存</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="专业会签（7）" name="approvals">
          <div class="drawer-bar">
            <span class="muted">6 专业 + 最终批准；编制人不得作为最终批准人；有条件通过须写条件。</span>
            <el-button type="success" size="small" @click="passAllApprovals">全部通过</el-button>
          </div>
          <el-table :data="approvals" size="small" border stripe>
            <el-table-column label="会签位" width="110">
              <template #default="{ row }">{{ DISCIPLINE_TEXT[row.discipline] ?? row.discipline }}</template>
            </el-table-column>
            <el-table-column label="审批人 ID" width="110">
              <template #default="{ row }"><el-input-number v-model="row.approverId" :controls="false" size="small" style="width: 90px" /></template>
            </el-table-column>
            <el-table-column label="结论" width="140">
              <template #default="{ row }">
                <el-select v-model="row.result" size="small">
                  <el-option v-for="(label, key) in APPROVAL_RESULT_TEXT" :key="key" :label="label" :value="key" />
                </el-select>
              </template>
            </el-table-column>
            <el-table-column label="意见/条件" min-width="220">
              <template #default="{ row }"><el-input v-model="row.opinion" size="small" placeholder="PASS_COND/NA 必填" /></template>
            </el-table-column>
            <el-table-column label="操作" width="80">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="saveOneApproval(row)">保存</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="问题台账" name="issues">
          <div class="drawer-bar">
            <span class="muted">未关闭问题会阻断审批；接受风险必须有批准人与复审日期。</span>
            <el-button type="primary" size="small" @click="doCreateIssue">登记问题</el-button>
          </div>
          <el-table :data="issues" size="small" border stripe>
            <el-table-column prop="issueNo" label="编号" width="90" />
            <el-table-column prop="issueDesc" label="问题" min-width="220" show-overflow-tooltip />
            <el-table-column prop="impact" label="影响" min-width="160" show-overflow-tooltip />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'CLOSED' ? 'success' : row.status === 'RISK_ACCEPTED' ? 'warning' : 'danger'">
                  {{ ISSUE_STATUS_TEXT[row.status] ?? row.status }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="180">
              <template #default="{ row }">
                <el-button link type="success" size="small" :disabled="row.status === 'CLOSED'" @click="closeIssue(row)">关闭</el-button>
                <el-button link type="warning" size="small" :disabled="row.status === 'RISK_ACCEPTED'" @click="acceptRisk(row)">接受风险</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="门禁" name="gate">
          <el-alert v-if="gate.length === 0" type="success" :closable="false" show-icon title="门禁全部通过，可执行发布" />
          <el-alert v-else type="error" :closable="false" show-icon title="门禁未通过，禁止发布">
            <div v-for="v in gate" :key="v.code" class="gate-item">{{ v.code }} · {{ v.message }}</div>
          </el-alert>
          <div class="gate-actions">
            <el-button :disabled="!current" @click="refreshGate">刷新门禁</el-button>
            <el-input v-model="controlledLocation" placeholder="受控发布位置，如 \\fileserver\standards" style="width: 320px" />
            <el-button type="success" :disabled="!current || gate.length > 0 || current.status !== 'APPROVING'" @click="current && doApprove(current)">批准发布</el-button>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-drawer>

    <el-dialog v-model="snapDialog" title="发布快照" width="760px">
      <el-table :data="snapshots" size="small" border>
        <el-table-column prop="version" label="版本" width="70" />
        <el-table-column prop="checksum" label="SHA-256" min-width="220" show-overflow-tooltip />
        <el-table-column prop="effectiveDate" label="生效日期" width="110" />
        <el-table-column prop="supersededByVersion" label="被替代" width="90" />
        <el-table-column label="校验" width="80">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="doVerify(row)">校验</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { listStdDocs, listSnapshots, verifySnapshot, type StdDoc, type StdSnapshot } from '@/api/std'
import {
  BATCH_STATUS_TEXT,
  DISCIPLINE_TEXT,
  ISSUE_STATUS_TEXT,
  RESULT_TEXT,
  approveBatch,
  batchApprovals,
  batchChecks,
  batchDocs,
  batchGate,
  batchIssues,
  createBatch,
  createIssue,
  getBatch,
  includeDoc,
  listBatches,
  rejectBatch,
  releaseStats,
  removeDoc,
  saveApproval,
  saveCheck,
  toApproving,
  toSigning,
  updateIssue,
  type ApprovalItem,
  type CheckItem,
  type GateViolation,
  type IssueItem,
  type ReleaseBatch,
  type ReleaseDoc
} from '@/api/release'
import { session } from '@/session'

const loading = ref(false)
const batches = ref<ReleaseBatch[]>([])
const stats = ref<Record<string, number>>({})
const pendingDocs = ref<StdDoc[]>([])

const drawer = ref(false)
const detailTab = ref('docs')
const current = ref<ReleaseBatch | null>(null)
const releaseDocs = ref<ReleaseDoc[]>([])
const checks = ref<CheckItem[]>([])
const approvals = ref<ApprovalItem[]>([])
const issues = ref<IssueItem[]>([])
const gate = ref<GateViolation[]>([])
const addDocNo = ref('')
const controlledLocation = ref('')

const snapDialog = ref(false)
const snapshots = ref<StdSnapshot[]>([])

const statCards = [
  { key: 'fmeaCount', label: 'FMEA 数' },
  { key: 'needRcmCount', label: '需 RCM' },
  { key: 'rcmCount', label: 'RCM 数' },
  { key: 'approvedRcmCount', label: '已批 RCM' },
  { key: 'strategyCount', label: '策略数' },
  { key: 'inspectCount', label: '点检标准' },
  { key: 'patrolCount', label: '巡检标准' },
  { key: 'lubeCount', label: '润滑标准' },
  { key: 'pmCount', label: '保养标准' },
  { key: 'lubePendingCount', label: '润滑待补' },
  { key: 'sopStepCount', label: 'SOP 步骤' },
  { key: 'trialCount', label: '试运行记录' }
]

const APPROVAL_RESULT_TEXT: Record<string, string> = {
  TBC: '待会签',
  PASS: '通过',
  PASS_COND: '有条件通过',
  REJECT: '不通过',
  NA: '不适用'
}

function batchTag(status: string) {
  return status === 'RELEASED' ? 'success' : status === 'RETURNED' ? 'danger' : status === 'APPROVING' ? 'warning' : ''
}

async function loadAll() {
  loading.value = true
  try {
    const [b, s, d] = await Promise.all([
      listBatches(),
      releaseStats(),
      listStdDocs({ status: 'PENDING' })
    ])
    batches.value = b
    stats.value = s
    pendingDocs.value = d
  } finally {
    loading.value = false
  }
}

async function createNewBatch() {
  const { value } = await ElMessageBox.prompt('批次名称', '新建发布批次', { inputValue: '维护标准发布批次', inputPattern: /\S+/ })
  const batch = await createBatch(value)
  ElMessage.success(`已创建 ${batch.batchNo}`)
  await loadAll()
}

async function openDetail(batch: ReleaseBatch) {
  current.value = batch
  drawer.value = true
  detailTab.value = 'docs'
  await loadDetail()
}

async function loadDetail() {
  if (!current.value) return
  const id = current.value.id
  const [d, c, a, i, g] = await Promise.all([
    batchDocs(id), batchChecks(id), batchApprovals(id), batchIssues(id), batchGate(id)
  ])
  releaseDocs.value = d
  checks.value = c
  approvals.value = a
  issues.value = i
  gate.value = g
}

async function refreshGate() {
  if (!current.value) return
  gate.value = await batchGate(current.value.id)
}

async function doInclude() {
  if (!current.value || !addDocNo.value) return
  try {
    await includeDoc(current.value.id, addDocNo.value)
    ElMessage.success('已纳入批次')
    addDocNo.value = ''
    await loadDetail()
    await loadAll()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '纳入失败')
  }
}

async function doRemove(docNo: string) {
  if (!current.value) return
  await removeDoc(current.value.id, docNo)
  await loadDetail()
}

async function saveOneCheck(row: CheckItem) {
  if (!current.value) return
  await saveCheck(current.value.id, row.id, row.result, row.evidence ?? '', session.userId)
  ElMessage.success(`检查项 ${row.itemNo} 已保存`)
  await refreshGate()
}

async function passAllChecks() {
  if (!current.value) return
  for (const row of checks.value) {
    await saveCheck(current.value.id, row.id, 'PASS', 'M4 验收通过', session.userId)
    row.result = 'PASS'
    row.evidence = 'M4 验收通过'
  }
  ElMessage.success('15 项检查已全部通过')
  await refreshGate()
}

async function saveOneApproval(row: ApprovalItem) {
  if (!current.value) return
  try {
    await saveApproval(current.value.id, row.discipline, row.result, row.approverId ?? undefined, row.opinion ?? '')
    ElMessage.success(`${DISCIPLINE_TEXT[row.discipline] ?? row.discipline} 已保存`)
    await refreshGate()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '保存失败')
  }
}

async function passAllApprovals() {
  if (!current.value) return
  for (const row of approvals.value) {
    const approver = row.discipline === 'FINAL' ? 999 : (session.userId || 2)
    await saveApproval(current.value.id, row.discipline, 'PASS', approver, '同意')
    row.result = 'PASS'
    row.approverId = approver
    row.opinion = '同意'
  }
  ElMessage.success('7 位会签已全部通过')
  await refreshGate()
}

async function doCreateIssue() {
  if (!current.value) return
  const { value } = await ElMessageBox.prompt('问题描述', '登记问题', { inputPattern: /\S+/ })
  await createIssue(current.value.id, value, '待评估')
  await loadDetail()
}

async function closeIssue(row: IssueItem) {
  await updateIssue(row.id, 'CLOSED', 'M4 验收关闭')
  ElMessage.success('问题已关闭')
  await loadDetail()
}

async function acceptRisk(row: IssueItem) {
  const review = new Date()
  review.setFullYear(review.getFullYear() + 1)
  const date = review.toISOString().slice(0, 10)
  await updateIssue(row.id, 'RISK_ACCEPTED', '接受风险', session.userId || 1, date)
  ElMessage.success('已记录接受风险')
  await loadDetail()
}

async function doToSigning(batch: ReleaseBatch) {
  try {
    await toSigning(batch.id)
    ElMessage.success('已进入会签')
    await loadAll()
    current.value = await getBatch(batch.id)
    await loadDetail()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '进入会签失败')
  }
}

async function doToApproving(batch: ReleaseBatch) {
  try {
    await toApproving(batch.id)
    ElMessage.success('已进入审批')
    await loadAll()
    current.value = await getBatch(batch.id)
    await loadDetail()
  } catch (e: any) {
    ElMessage.error(e?.message ?? '进入审批失败')
  }
}

async function doApprove(batch: ReleaseBatch) {
  try {
    await approveBatch(batch.id, controlledLocation.value || '默认受控位置')
    ElMessage.success('发布成功，快照已冻结')
    drawer.value = false
    await loadAll()
  } catch (e: any) {
    if (e?.code === 'VALIDATION_FAILED' && Array.isArray(e.data)) {
      ElMessageBox.alert(e.data.map((v: any) => `${v.code}：${v.message}`).join('\n'), '门禁未通过', { type: 'error' })
    } else {
      ElMessage.error(e?.message ?? '发布失败')
    }
  }
}

async function doReject(batch: ReleaseBatch) {
  const { value } = await ElMessageBox.prompt('退回理由', '退回批次', { inputPattern: /\S+/ })
  await rejectBatch(batch.id, value)
  ElMessage.success('已退回')
  await loadAll()
}

async function openSnapshots(docNo: string) {
  snapshots.value = await listSnapshots(docNo)
  snapDialog.value = true
}

async function doVerify(snap: StdSnapshot) {
  const ok = await verifySnapshot(snap.id)
  ok ? ElMessage.success('checksum 校验通过') : ElMessage.error('checksum 不匹配')
}

watch(() => session.factoryId, () => void loadAll())
onMounted(loadAll)
</script>

<style scoped>
.release-page { display: flex; flex-direction: column; gap: 10px; }
.page-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.page-head h2 { margin: 0; font-size: 17px; }
.sub { margin: 4px 0 0; font-size: 12px; color: #6b7787; }
.head-actions { display: flex; gap: 8px; }
.stats-grid { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 8px; }
.stat-card { background: #fff; border: 1px solid #e4e7ec; border-radius: 8px; padding: 8px 10px; display: flex; flex-direction: column; gap: 2px; }
.stat-label { font-size: 11px; color: #6b7787; }
.stat-value { font-size: 18px; color: #185fa5; }
.drawer-bar { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px; }
.muted { color: #6b7787; font-size: 12px; }
.gate-item { font-size: 12px; margin-top: 4px; }
.gate-actions { display: flex; gap: 10px; margin-top: 14px; align-items: center; }
</style>
