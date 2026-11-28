<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '@/api/auth'
import { saveLogin } from '@/session'

/**
 * 最简登录页（M2-05 引入）。
 * 单机单人系统，只做账号密码登录；登录后由后端返回可访问工厂，默认选第一个。
 */
const router = useRouter()
const route = useRoute()

const form = reactive({ username: '', password: '' })
const loading = ref(false)

async function submit() {
  if (!form.username.trim() || !form.password) {
    ElMessage.warning('请输入用户名与密码')
    return
  }
  loading.value = true
  try {
    const result = await login(form.username.trim(), form.password)
    saveLogin(result)
    ElMessage.success(`欢迎，${result.nickName || form.username}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } catch (error) {
    ElMessage.error((error as Error).message || '登录失败')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
    <el-card class="login__card" shadow="never">
      <div class="login__title">FMEA-RCM 设备维护标准管理系统</div>
      <div class="login__sub">请使用系统分配的账号登录</div>
      <el-form label-position="top" @submit.prevent>
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="用户名" autocomplete="username" @keyup.enter="submit" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            show-password
            autocomplete="current-password"
            @keyup.enter="submit"
          />
        </el-form-item>
        <el-button class="login__submit" type="primary" :loading="loading" @click="submit">登录</el-button>
      </el-form>
    </el-card>
  </div>
</template>

<style scoped>
.login {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 100%;
  min-height: 420px;
}

.login__card {
  width: 360px;
}

.login__title {
  font-size: 17px;
  font-weight: 600;
  text-align: center;
}

.login__sub {
  margin: 6px 0 18px;
  font-size: 12px;
  color: #909399;
  text-align: center;
}

.login__submit {
  width: 100%;
  margin-top: 4px;
}
</style>
