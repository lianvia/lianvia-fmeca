<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listFactories, type Factory } from '@/api/md'
import { logout } from '@/api/auth'
import { clearLogin, isLoggedIn, session, switchFactory } from '@/session'

/**
 * 应用外壳（评审 v3.0 UI 设计）：左侧 58px 图标导航（5+1）+ 顶栏工厂切换。
 *
 * 导航定位（频率从高到低）：
 *   设备与 BOM 拆解（主流程起点）/ FMEA 分析（主界面）/ RCM 决策 /
 *   维护标准 / 发布（受控归档，可选）/ 设置（收纳）。
 * 页面通过 watch(session.factoryId) 自行重载数据。
 */
const route = useRoute()
const router = useRouter()

const factories = ref<Factory[]>([])
const logged = ref(isLoggedIn())

const NAV = [
  { path: '/bom', title: '设备与 BOM 拆解', tip: '设备与 BOM 拆解' },
  { path: '/analysis/fmea', title: 'FMEA 分析', tip: 'FMEA 分析' },
  { path: '/analysis/rcm', title: 'RCM 决策', tip: 'RCM 决策' },
  { path: '/standard', title: '维护标准', tip: '维护标准' },
  { path: '/release', title: '发布', tip: '发布（次要）' },
  { path: '/data', title: '数据交换', tip: '导入/导出/种子包' }
]

const visibleFactories = computed(() =>
  factories.value.filter((item) => session.factoryIds.includes(item.id))
)

async function loadFactories() {
  if (!isLoggedIn()) {
    factories.value = []
    return
  }
  try {
    factories.value = await listFactories()
  } catch {
    // 工厂列表失败不阻断业务页，页头工厂下拉留空即可
    factories.value = []
  }
}

function onFactoryChange(factoryId: number) {
  switchFactory(factoryId)
  const hit = visibleFactories.value.find((item) => item.id === factoryId)
  ElMessage.success(`已切换到 ${hit ? hit.factoryName : factoryId} 号工厂`)
}

async function doLogout() {
  try {
    await logout()
  } catch {
    // 登出接口异常不阻断本地清理
  }
  clearLogin()
  logged.value = false
  await router.replace('/login')
}

onMounted(async () => {
  logged.value = isLoggedIn()
  if (!logged.value) {
    return
  }
  // token 在但档案丢失/工厂未选：无法附加 X-Factory-Id，先自愈，否则所有业务查询都会 500
  if (session.factoryIds.length === 0) {
    clearLogin()
    logged.value = false
    await router.replace('/login')
    return
  }
  if (session.factoryId === null) {
    switchFactory(session.factoryIds[0])
  }
  await loadFactories()
})

watch(
  () => route.fullPath,
  () => {
    logged.value = isLoggedIn()
    if (logged.value && factories.value.length === 0) {
      void loadFactories()
    }
  }
)
</script>

<template>
  <!-- 未登录：只渲染登录页本身，不带导航外壳 -->
  <router-view v-if="!logged" />
  <div v-else class="app-shell">
    <aside class="app-rail">
      <div class="app-rail__logo">FR</div>
      <router-link
        v-for="item in NAV"
        :key="item.path"
        :to="item.path"
        class="app-rail__item"
        active-class="app-rail__item--on"
      >
        <!-- 线性图标：按模块语义区分 -->
        <svg v-if="item.path === '/bom'" width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <rect x="2" y="2.5" width="6" height="5.5" rx="1" />
          <rect x="10" y="10" width="6" height="5.5" rx="1" />
          <path d="M5 8v4a2 2 0 002 2h3" />
        </svg>
        <svg v-else-if="item.path === '/analysis/fmea'" width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <rect x="2" y="2" width="14" height="14" rx="2" />
          <path d="M5.5 6.5h7M5.5 9.5h7M5.5 12.5h4" />
        </svg>
        <svg v-else-if="item.path === '/analysis/rcm'" width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <circle cx="9" cy="9" r="6.5" />
          <path d="M9 2.5v13M2.5 9h13" />
        </svg>
        <svg v-else-if="item.path === '/standard'" width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <path d="M4 15.5V3.5A1.5 1.5 0 015.5 2H14v11.5H5.5A1.5 1.5 0 004 15z" />
          <path d="M4 15a1.5 1.5 0 001.5 1.5H14" />
        </svg>
        <svg v-else-if="item.path === '/data'" width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <path d="M3 5.5h9M12 5.5L9.5 3M12 5.5L9.5 8" />
          <path d="M15 12.5H6M6 12.5L8.5 10M6 12.5L8.5 15" />
        </svg>
        <svg v-else width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <path d="M9 2l6 2.2v4.3c0 3.8-2.7 6.5-6 7.5-3.3-1-6-3.7-6-7.5V4.2z" />
        </svg>
        <span class="app-rail__tip">{{ item.tip }}</span>
      </router-link>
      <div class="app-rail__gap" />
      <router-link to="/settings" class="app-rail__item" active-class="app-rail__item--on">
        <svg width="18" height="18" viewBox="0 0 18 18" fill="none" stroke="currentColor" stroke-width="1.5">
          <circle cx="9" cy="9" r="2.5" />
          <path d="M9 1.8v2M9 14.2v2M1.8 9h2M14.2 9h2M3.9 3.9l1.4 1.4M12.7 12.7l1.4 1.4M14.1 3.9l-1.4 1.4M5.3 12.7l-1.4 1.4" />
        </svg>
        <span class="app-rail__tip">设置（收纳）</span>
      </router-link>
    </aside>

    <div class="app-main">
      <header class="app-topbar">
        <span class="app-topbar__title">{{ route.meta.title ?? '' }}</span>
        <div class="app-topbar__sp" />
        <template v-if="logged">
          <el-select
            :model-value="session.factoryId ?? undefined"
            size="small"
            class="app-topbar__factory"
            placeholder="选择工厂"
            @change="onFactoryChange"
          >
            <el-option
              v-for="item in visibleFactories"
              :key="item.id"
              :label="`${item.factoryCode} · ${item.factoryName}`"
              :value="item.id"
            />
          </el-select>
          <span class="app-topbar__user">{{ session.nickName || '已登录' }}</span>
          <el-button link size="small" class="app-topbar__logout" @click="doLogout">退出</el-button>
        </template>
      </header>
      <main class="app-main__content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  height: 100%;
}

/* 左侧 58px 图标导航 */
.app-rail {
  width: 58px;
  flex: none;
  background: #0e2a47;
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 10px 0;
}

.app-rail__logo {
  width: 34px;
  height: 34px;
  border-radius: 8px;
  background: #185fa5;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 600;
  margin-bottom: 14px;
}

.app-rail__item {
  width: 40px;
  height: 40px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 6px;
  color: #7f95ad;
  position: relative;
}

.app-rail__item:hover {
  background: rgba(255, 255, 255, 0.08);
  color: #fff;
}

.app-rail__item--on {
  background: #185fa5;
  color: #fff;
}

.app-rail__tip {
  position: absolute;
  left: 46px;
  background: #1f2733;
  color: #fff;
  font-size: 11px;
  padding: 3px 8px;
  border-radius: 4px;
  white-space: nowrap;
  display: none;
  z-index: 9;
}

.app-rail__item:hover .app-rail__tip {
  display: block;
}

.app-rail__gap {
  flex: 1;
}

/* 主区 */
.app-main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.app-topbar {
  height: 44px;
  flex: none;
  background: #fff;
  border-bottom: 1px solid #e4e7ec;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 14px;
}

.app-topbar__title {
  font-size: 14px;
  font-weight: 500;
  color: #1f2733;
}

.app-topbar__sp {
  flex: 1;
}

.app-topbar__factory {
  width: 200px;
}

.app-topbar__user {
  font-size: 12px;
  color: #5f6b7a;
}

.app-topbar__logout {
  color: #8b95a5;
}

.app-main__content {
  flex: 1;
  min-height: 0;
  padding: 12px;
  overflow: auto;
  display: flex;
  flex-direction: column;
}
</style>
