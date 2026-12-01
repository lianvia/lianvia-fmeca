<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listFactories, type Factory } from '@/api/md'
import { logout } from '@/api/auth'
import { clearLogin, isLoggedIn, session, switchFactory } from '@/session'

/**
 * 应用外壳：标题栏 + 工厂切换 + 登录态。
 * 工厂切换只改 localStorage 与 session，页面通过 watch(session.factoryId) 自行重载数据。
 */
const route = useRoute()
const router = useRouter()

const factories = ref<Factory[]>([])
const logged = ref(isLoggedIn())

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
  <div class="app-shell">
    <header class="app-shell__bar">
      <span class="app-shell__brand">FMEA-RCM 设备维护标准管理系统</span>
      <span class="app-shell__crumb">{{ route.meta.title }}</span>
      <div class="app-shell__right">
        <template v-if="logged">
          <router-link class="app-shell__nav" to="/analysis/fmea">FMEA录入</router-link>
          <router-link class="app-shell__nav" to="/analysis/fmea/list">FMEA列表</router-link>
          <el-select
            :model-value="session.factoryId ?? undefined"
            class="app-shell__factory"
            size="small"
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
          <span class="app-shell__user">{{ session.nickName || '已登录' }}</span>
          <el-button link size="small" class="app-shell__logout" @click="doLogout">退出</el-button>
        </template>
      </div>
    </header>
    <main class="app-shell__main">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.app-shell__bar {
  display: flex;
  align-items: center;
  gap: 16px;
  height: 48px;
  padding: 0 16px;
  background: #1f2d3d;
  color: #fff;
  flex: none;
}

.app-shell__brand {
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 0.5px;
}

.app-shell__crumb {
  font-size: 12px;
  color: #a9b4c2;
}

.app-shell__right {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-left: auto;
}

.app-shell__nav {
  font-size: 13px;
  color: #d6dde7;
  text-decoration: none;
}

.app-shell__nav.router-link-active {
  color: #fff;
  font-weight: 600;
}

.app-shell__factory {
  width: 200px;
}

.app-shell__user {
  font-size: 12px;
  color: #d6dde7;
}

.app-shell__logout {
  color: #a9b4c2;
}

.app-shell__main {
  flex: 1;
  min-height: 0;
  padding: 12px;
}
</style>
