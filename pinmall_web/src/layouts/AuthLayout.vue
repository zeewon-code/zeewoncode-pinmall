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
        <router-link to="/login" class="brand">
          <span class="brand-mark">拼</span>
          <span class="brand-name">拼汇商城</span>
        </router-link>

        <div class="brand-copy">
          <p class="eyebrow">PINMALL</p>
          <h1>拼着买，更便宜</h1>
          <p class="desc">精选好物 · 拼团优惠 · 极速发货</p>
        </div>

        <ul class="features">
          <li>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
            买家 / 商家 / 管理员统一入口
          </li>
          <li>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
            登录后按角色自动进入对应工作台
          </li>
          <li>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5 13 4 4L19 7" /></svg>
            支持手机验证码注册与找回密码
          </li>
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
  background: var(--color-bg);
}

.auth-shell {
  width: 100%;
  max-width: 920px;
  min-height: 600px;
  display: flex;
  background: var(--color-surface);
  border-radius: 24px;
  overflow: hidden;
  box-shadow: 0 24px 60px rgba(0, 0, 0, 0.08);
}

/* 左侧品牌区 */
.brand-panel {
  position: relative;
  width: 400px;
  flex-shrink: 0;
  padding: 40px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 32px;
  background: linear-gradient(180deg, rgba(255, 59, 48, 0.08), rgba(255, 149, 0, 0.06));
}

.brand {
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
  background: var(--color-brand);
}

.brand-name {
  font-size: 17px;
  font-weight: 600;
  letter-spacing: 0.3px;
  color: var(--color-label);
}

.eyebrow {
  margin: 0 0 10px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 3px;
  color: var(--color-brand);
}

.brand-copy h1 {
  margin: 0;
  font-size: 34px;
  line-height: 1.2;
  letter-spacing: -0.6px;
  font-weight: 700;
  color: var(--color-label);
}

.desc {
  margin: 14px 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

.features {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 12px;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.features li {
  display: flex;
  align-items: center;
  gap: 8px;
}

.features svg {
  width: 16px;
  height: 16px;
  flex-shrink: 0;
  fill: none;
  stroke: #34c759;
  stroke-width: 2.4;
  stroke-linecap: round;
  stroke-linejoin: round;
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
  font-size: 17px;
}

.mobile-brand .brand-name {
  font-weight: 700;
}

.form-head {
  margin-bottom: 26px;
}

.form-head h2 {
  margin: 0;
  font-size: 28px;
  font-weight: 700;
  letter-spacing: -0.4px;
  color: var(--color-label);
}

.form-head p {
  margin: 8px 0 0;
  font-size: 14px;
  color: var(--color-label-secondary);
}

/* 表单控件统一风格（作用于插槽内容） */
.form-panel :deep(.el-form-item) {
  margin-bottom: 18px;
}

.form-panel :deep(.el-form-item__label) {
  padding-bottom: 6px;
  font-size: 13px;
  font-weight: 500;
  color: var(--color-label-secondary);
  line-height: 1.4;
}

.form-panel :deep(.el-input__wrapper) {
  height: 48px;
  padding: 0 14px;
  border-radius: 12px;
  background: var(--color-bg);
  box-shadow: none;
  transition: box-shadow var(--motion-fast) var(--ease-out),
    background-color var(--motion-fast) var(--ease-out);
}

.form-panel :deep(.el-input__wrapper:hover) {
  box-shadow: 0 0 0 1px rgba(255, 59, 48, 0.35) inset;
}

.form-panel :deep(.el-input__wrapper.is-focus) {
  background: var(--color-surface);
  box-shadow: 0 0 0 2px var(--color-brand) inset;
}

.form-panel :deep(.auth-submit.el-button) {
  width: 100%;
  height: 48px;
  margin-top: 6px;
  border: none;
  border-radius: 12px;
  background: var(--color-brand);
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
  transition: opacity var(--motion-fast) var(--ease-out);
}

.form-panel :deep(.auth-submit.el-button:hover) {
  background: var(--color-brand);
  opacity: 0.9;
}

.form-panel :deep(.auth-submit.el-button.is-loading) {
  opacity: 0.8;
}

.form-panel :deep(.auth-hint) {
  margin: 16px 0 0;
  text-align: center;
  font-size: 12px;
  color: var(--color-label-tertiary);
}

.form-panel :deep(.auth-footer) {
  margin-top: 18px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 10px;
  font-size: 13px;
  color: var(--color-label-secondary);
}

.form-panel :deep(.auth-footer a) {
  color: var(--color-brand);
  font-weight: 500;
}

.form-panel :deep(.auth-footer a:hover) {
  text-decoration: underline;
}

.form-panel :deep(.auth-divider) {
  color: var(--color-label-tertiary);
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
    padding: 32px 24px;
  }

  .form-head h2 {
    font-size: 24px;
  }
}
</style>
