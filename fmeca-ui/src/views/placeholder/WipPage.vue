<script setup lang="ts">
import { useRoute } from 'vue-router'

/**
 * 建设中占位页：RCM 决策 / 维护标准 / 发布 / 设置。
 * 对应里程碑：RCM=M3、标准+发布=M4/M6、设置随主数据卡逐步开放。
 */
const route = useRoute()
</script>

<template>
  <div class="wip">
    <div class="wip__card">
      <b>{{ route.meta.title }}</b>
      <div class="wip__text">
        该模块尚未开放——按评审 v3.0 UI 设计的落地顺序，RCM 决策对应 M3（RCM 接口），
        维护标准与发布对应 M4（标准文档）。当前请先使用「设备与 BOM 拆解」和「FMEA 分析」。
      </div>
    </div>
  </div>
</template>

<style scoped>
.wip {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.wip__card {
  max-width: 480px;
  background: #fff;
  border: 1px solid #e4e7ec;
  border-radius: 8px;
  padding: 28px 32px;
  text-align: center;
}

.wip__card b {
  font-size: 15px;
  font-weight: 500;
}

.wip__text {
  margin-top: 10px;
  font-size: 12px;
  color: #5f6b7a;
  line-height: 1.7;
  text-align: left;
}
</style>
