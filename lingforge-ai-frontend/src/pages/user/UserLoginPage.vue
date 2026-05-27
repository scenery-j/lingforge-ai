<template>
  <div id="userLoginPage">
    <section class="auth-shell">
      <div class="auth-visual">
        <RouterLink to="/" class="brand-link">
          <BrandMark :size="34" />
          <span>灵构 AI</span>
        </RouterLink>
        <div class="visual-copy">
          <p class="eyebrow">AI 应用生成平台</p>
          <h1>从一句需求，到一个可运行的应用工作台</h1>
          <p>登录后继续生成、编辑、预览和部署你的 AI 应用项目。</p>
        </div>
        <div class="feature-list" aria-label="平台能力">
          <div class="feature-item">
            <span>01</span>
            <strong>需求到源码</strong>
            <p>自然语言生成可运行项目，保留代码查看与下载能力。</p>
          </div>
          <div class="feature-item">
            <span>02</span>
            <strong>可视化修改</strong>
            <p>在预览中选中元素，结合源码位置做更准确的增量修改。</p>
          </div>
          <div class="feature-item">
            <span>03</span>
            <strong>预览与部署</strong>
            <p>生成后立即预览，确认后发布成可访问的应用页面。</p>
          </div>
        </div>
      </div>

      <div class="auth-panel">
        <div class="panel-heading">
          <p>Welcome back</p>
          <h2>登录灵构 AI</h2>
          <span>进入你的应用生成工作区</span>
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
              { min: 8, message: '密码长度不能小于 8 位' },
            ]"
          >
            <a-input-password v-model:value="formState.userPassword" size="large" placeholder="请输入密码" />
          </a-form-item>
          <div class="tips">
            <span>还没有账号？</span>
            <RouterLink to="/user/register">立即注册</RouterLink>
          </div>
          <a-form-item>
            <a-button class="submit-button" type="primary" html-type="submit" size="large">登录</a-button>
          </a-form-item>
        </a-form>
      </div>
    </section>
  </div>
</template>
<script lang="ts" setup>
import { reactive } from 'vue'
import { userLogin } from '@/api/userController.ts'
import { useLoginUserStore } from '@/stores/loginUser.ts'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import BrandMark from '@/components/BrandMark.vue'

const formState = reactive<API.UserLoginRequest>({
  userAccount: '',
  userPassword: '',
})

const router = useRouter()
const loginUserStore = useLoginUserStore()

/**
 * 提交表单
 * @param values
 */
const handleSubmit = async (values: any) => {
  const res = await userLogin(values)
  // 登录成功，把登录态保存到全局状态中
  if (res.data.code === 0 && res.data.data) {
    await loginUserStore.fetchLoginUser()
    message.success('登录成功')
    router.push({
      path: '/',
      replace: true,
    })
  } else {
    message.error('登录失败，' + res.data.message)
  }
}
</script>

<style scoped>
#userLoginPage {
  min-height: 100vh;
  padding: 36px;
  display: grid;
  place-items: center;
  background: #f4f6f8;
}

.auth-shell {
  width: min(1120px, 100%);
  min-height: 640px;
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
  padding: 60px clamp(34px, 6vw, 76px);
  display: flex;
  flex-direction: column;
  justify-content: center;
  background: rgba(255, 255, 255, 0.9);
}

.panel-heading {
  margin-bottom: 34px;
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
  #userLoginPage {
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
