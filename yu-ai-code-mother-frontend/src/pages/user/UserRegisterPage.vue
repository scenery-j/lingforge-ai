<template>
  <div id="userRegisterPage">
    <section class="auth-shell">
      <div class="auth-visual">
        <RouterLink to="/" class="brand-link">
          <BrandMark :size="34" />
          <span>灵构 AI</span>
        </RouterLink>
        <div class="visual-copy">
          <p class="eyebrow">开始构建</p>
          <h1>创建账号，开启你的 AI 应用生产线</h1>
          <p>用自然语言生成页面、查看源码、可视化修改，并把结果部署成可访问应用。</p>
        </div>
        <div class="feature-list" aria-label="平台能力">
          <div class="feature-item">
            <span>01</span>
            <strong>保存项目</strong>
            <p>注册后可以继续管理和修改你的生成应用。</p>
          </div>
          <div class="feature-item">
            <span>02</span>
            <strong>查看源码</strong>
            <p>生成过程中的文件结构、代码内容和预览状态都可追踪。</p>
          </div>
          <div class="feature-item">
            <span>03</span>
            <strong>快速发布</strong>
            <p>完成编辑后即可部署为线上可访问页面。</p>
          </div>
        </div>
      </div>

      <div class="auth-panel">
        <div class="panel-heading">
          <p>Create account</p>
          <h2>注册灵构 AI</h2>
          <span>创建账号后即可保存你的生成项目</span>
        </div>
        <a-form :model="formState" name="basic" autocomplete="off" layout="vertical" @finish="handleSubmit">
          <a-form-item label="账号" name="userAccount" :rules="[{ required: true, message: '请输入账号' }]">
            <a-input v-model:value="formState.userAccount" size="large" placeholder="请输入账号" />
          </a-form-item>
          <a-form-item
            label="密码"
            name="userPassword"
            :rules="[
              { required: true, message: '请输入密码' },
              { min: 8, message: '密码不能小于 8 位' },
            ]"
          >
            <a-input-password v-model:value="formState.userPassword" size="large" placeholder="至少 8 位密码" />
          </a-form-item>
          <a-form-item
            label="确认密码"
            name="checkPassword"
            :rules="[
              { required: true, message: '请确认密码' },
              { min: 8, message: '密码不能小于 8 位' },
              { validator: validateCheckPassword },
            ]"
          >
            <a-input-password v-model:value="formState.checkPassword" size="large" placeholder="请再次输入密码" />
          </a-form-item>
          <div class="tips">
            <span>已有账号？</span>
            <RouterLink to="/user/login">去登录</RouterLink>
          </div>
          <a-form-item>
            <a-button class="submit-button" type="primary" html-type="submit" size="large">注册</a-button>
          </a-form-item>
        </a-form>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { useRouter } from 'vue-router'
import { userRegister } from '@/api/userController.ts'
import { message } from 'ant-design-vue'
import { reactive } from 'vue'
import BrandMark from '@/components/BrandMark.vue'

const router = useRouter()

const formState = reactive<API.UserRegisterRequest>({
  userAccount: '',
  userPassword: '',
  checkPassword: '',
})

/**
 * 验证确认密码
 * @param rule
 * @param value
 * @param callback
 */
const validateCheckPassword = (rule: unknown, value: string, callback: (error?: Error) => void) => {
  if (value && value !== formState.userPassword) {
    callback(new Error('两次输入密码不一致'))
  } else {
    callback()
  }
}

/**
 * 提交表单
 * @param values
 */
const handleSubmit = async (values: API.UserRegisterRequest) => {
  const res = await userRegister(values)
  // 注册成功，跳转到登录页面
  if (res.data.code === 0) {
    message.success('注册成功')
    router.push({
      path: '/user/login',
      replace: true,
    })
  } else {
    message.error('注册失败，' + res.data.message)
  }
}
</script>

<style scoped>
#userRegisterPage {
  min-height: 100vh;
  padding: 36px;
  display: grid;
  place-items: center;
  background: #f4f6f8;
}

.auth-shell {
  width: min(1120px, 100%);
  min-height: 680px;
  display: grid;
  grid-template-columns: minmax(360px, 0.9fr) minmax(380px, 1fr);
  overflow: hidden;
  border: 1px solid #dfe3e8;
  border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.06);
}

.auth-visual {
  position: relative;
  padding: 40px;
  color: #101828;
  background: #f8fafc;
  border-right: 1px solid #e2e8f0;
}

.brand-link,
.visual-copy,
.feature-list {
  position: relative;
  z-index: 1;
}

.brand-link {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  font-size: 18px;
  font-weight: 800;
}

.visual-copy {
  max-width: 470px;
  margin-top: 112px;
}

.eyebrow {
  margin: 0 0 14px;
  color: #0d9488;
  font-size: 12px;
  font-weight: 800;
  text-transform: uppercase;
}

.visual-copy h1 {
  margin: 0;
  font-size: clamp(32px, 4vw, 48px);
  line-height: 1.14;
  letter-spacing: 0;
  font-weight: 760;
}

.visual-copy p:last-child {
  margin: 20px 0 0;
  color: #64748b;
  font-size: 16px;
  line-height: 1.8;
}

.feature-list {
  display: grid;
  gap: 12px;
  margin-top: 54px;
}

.feature-item {
  padding: 14px 0;
  border-top: 1px solid #e2e8f0;
}

.feature-item span {
  color: #0d9488;
  font-size: 12px;
  font-weight: 800;
}

.feature-item strong {
  display: block;
  margin: 6px 0 4px;
  color: #101828;
  font-size: 15px;
}

.feature-item p {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.65;
}

.auth-panel {
  padding: 52px clamp(34px, 6vw, 76px);
  display: flex;
  flex-direction: column;
  justify-content: center;
  background: rgba(255, 255, 255, 0.9);
}

.panel-heading {
  margin-bottom: 30px;
}

.panel-heading p {
  margin: 0 0 8px;
  color: #0d9488;
  font-size: 12px;
  font-weight: 800;
  text-transform: uppercase;
}

.panel-heading h2 {
  margin: 0;
  color: #0f172a;
  font-size: 32px;
  line-height: 1.2;
}

.panel-heading span {
  display: block;
  margin-top: 10px;
  color: #64748b;
}

.tips {
  display: flex;
  justify-content: flex-end;
  gap: 6px;
  color: #64748b;
  font-size: 13px;
  margin: -2px 0 18px;
}

.tips a {
  color: #0d9488;
  font-weight: 700;
}

.submit-button {
  width: 100%;
  height: 46px;
  border-radius: 12px;
}

@media (max-width: 860px) {
  #userRegisterPage {
    padding: 18px;
  }

  .auth-shell {
    min-height: auto;
    grid-template-columns: 1fr;
  }

  .auth-visual {
    min-height: 320px;
  }

  .visual-copy {
    margin-top: 64px;
  }

  .auth-panel {
    padding: 34px 22px;
  }
}
</style>
