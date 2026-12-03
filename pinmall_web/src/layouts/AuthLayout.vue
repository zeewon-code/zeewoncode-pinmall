<script setup>
defineProps({
  title: { type: String, default: '' },
  subtitle: { type: String, default: '' }
})
</script>

<template>
  <div class="auth-page">
    <div class="auth-shell">
      <aside class="brand-panel">
        <div class="glow glow-1" />
        <div class="glow glow-2" />

        <router-link to="/login" class="brand">
          <span class="brand-mark">拼</span>
          <span class="brand-name">拼汇商城</span>
        </router-link>

        <div class="brand-copy">
          <p class="eyebrow">PINMALL</p>
          <h1>拼着买<br />更便宜</h1>
          <p class="desc">精选好物 · 拼团优惠 · 极速发货</p>
        </div>

        <ul class="features">
          <li><span class="dot" />买家 / 商家 / 管理员统一入口</li>
          <li><span class="dot" />登录后按角色自动进入对应工作台</li>
          <li><span class="dot" />支持手机验证码注册与找回密码</li>
        </ul>
      </aside>

      <section class="form-panel">
        <div class="mobile-brand">
          <span class="brand-mark">拼</span>
          <span class="brand-name">拼汇商城</span>
        </div>

        <div class="form-head">
          <h2>{{ title }}</h2>
          <p v-if="subtitle">{{ subtitle }}</p>
        </div>

        <slot />
      </section>
    </div>
  </div>
</template>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 24px;
  background:
    radial-gradient(circle at 12% 18%, rgba(255, 122, 69, 0.16), transparent 42%),
    radial-gradient(circle at 88% 82%, rgba(224, 46, 36, 0.12), transparent 46%),
    #f5f7fa;
}

.auth-shell {
  width: 100%;
  max-width: 960px;
  min-height: 580px;
  display: flex;
  background: #fff;
  border-radius: 24px;
  overflow: hidden;
  box-shadow: 0 30px 80px rgba(224, 46, 36, 0.12), 0 10px 30px rgba(17, 24, 39, 0.06);
}

/* 左侧品牌区 */
.brand-panel {
  position: relative;
  width: 420px;
  flex-shrink: 0;
  padding: 40px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 32px;
  color: #fff;
  overflow: hidden;
  background: linear-gradient(160deg, #ff7a45 0%, #e02e24 58%, #b81810 100%);
}

.glow {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
  background: rgba(255, 255, 255, 0.14);
  filter: blur(2px);
}

.glow-1 {
  width: 260px;
  height: 260px;
  top: -110px;
  right: -70px;
}

.glow-2 {
  width: 180px;
  height: 180px;
  bottom: -80px;
  left: -50px;
  background: rgba(255, 255, 255, 0.1);
}

.brand {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 10px;
}

.brand-mark {
  width: 36px;
  height: 36px;
  flex-shrink: 0;
  border-radius: 11px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  font-weight: 700;
  color: #fff;
  background: rgba(255, 255, 255, 0.18);
  border: 1px solid rgba(255, 255, 255, 0.3);
  backdrop-filter: blur(6px);
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.3px;
}

.brand-copy {
  position: relative;
  z-index: 1;
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 12px;
  letter-spacing: 3px;
  opacity: 0.75;
}

.brand-copy h1 {
  margin: 0;
  font-size: 40px;
  line-height: 1.18;
  letter-spacing: 2px;
}

.desc {
  margin: 16px 0 0;
  font-size: 13px;
  opacity: 0.85;
}

.features {
  position: relative;
  z-index: 1;
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
  font-size: 13px;
  opacity: 0.92;
}

.features li {
  display: flex;
  align-items: center;
  gap: 9px;
}

.dot {
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.85);
}

/* 右侧表单区 */
.form-panel {
  flex: 1;
  min-width: 0;
  padding: 48px 56px;
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
}

.mobile-brand .brand-mark {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  border: none;
  color: #fff;
  font-size: 17px;
}

.mobile-brand .brand-name {
  color: #222;
  font-weight: 700;
}

.form-head {
  margin-bottom: 26px;
}

.form-head h2 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  color: #222;
}

.form-head p {
  margin: 10px 0 0;
  font-size: 13px;
  color: #999;
}

/* 表单控件统一风格（作用于插槽内容） */
.form-panel :deep(.el-form-item) {
  margin-bottom: 20px;
}

.form-panel :deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 13px;
  font-weight: 500;
  color: #666;
  line-height: 1.4;
}

.form-panel :deep(.el-input__wrapper) {
  height: 46px;
  padding: 0 14px;
  border-radius: 10px;
  box-shadow: 0 0 0 1px #e6e8eb inset;
  transition: box-shadow 0.2s;
}

.form-panel :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px #ffb3ab inset;
}

.form-panel :deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1.5px #e02e24 inset;
}

.form-panel :deep(.auth-submit.el-button) {
  width: 100%;
  height: 46px;
  margin-top: 4px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, #ff6a3d, #e02e24);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  letter-spacing: 1px;
  box-shadow: 0 10px 22px rgba(224, 46, 36, 0.24);
  transition: transform 0.2s, box-shadow 0.2s, opacity 0.2s;
}

.form-panel :deep(.auth-submit.el-button:hover) {
  background: linear-gradient(135deg, #ff7a4d, #ec3b31);
  transform: translateY(-1px);
  box-shadow: 0 14px 26px rgba(224, 46, 36, 0.3);
}

.form-panel :deep(.auth-submit.el-button.is-loading) {
  opacity: 0.85;
}

.form-panel :deep(.auth-hint) {
  margin: 16px 0 0;
  text-align: center;
  font-size: 12px;
  color: #bbb;
}

.form-panel :deep(.auth-footer) {
  margin-top: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 13px;
  color: #999;
}

.form-panel :deep(.auth-footer a) {
  color: #e02e24;
  font-weight: 500;
}

.form-panel :deep(.auth-footer a:hover) {
  text-decoration: underline;
}

.form-panel :deep(.auth-divider) {
  color: #e0e0e0;
}

@media (max-width: 860px) {
  .auth-page {
    padding: 20px 16px;
  }

  .auth-shell {
    max-width: 460px;
    min-height: auto;
  }

  .brand-panel {
    display: none;
  }

  .mobile-brand {
    display: flex;
  }

  .form-panel {
    padding: 36px 28px;
  }
}
</style>
