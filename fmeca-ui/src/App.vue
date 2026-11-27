<script setup lang="ts">
import { useRoute } from 'vue-router'

const route = useRoute()
</script>

<template>
  <div class="app-shell">
    <header class="app-shell__bar">
      <span class="app-shell__brand">FMEA-RCM 设备维护标准管理系统</span>
      <span class="app-shell__crumb">{{ route.meta.title }}</span>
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

.app-shell__main {
  flex: 1;
  min-height: 0;
  padding: 12px;
}
</style>
