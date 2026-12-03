# pinmall_web

拼汇商城（PinMall）前端工程，基于 Vue 3 + Vite + Element Plus。

## 技术栈

- Vue 3（`<script setup>`）
- Vite
- Vue Router / Pinia
- Element Plus
- Axios

## 本地开发

```bash
npm install
npm run dev
```

默认访问 `http://localhost:5173`，开发服务器已将 `/api` 与 `/uploads` 代理到 `http://localhost:8080`。

## 构建

```bash
npm run build
npm run preview
```

## 目录结构

- `src/api`：接口封装，按 admin（管理端）/ merchant（商家端）/ buyer（买家端）划分
- `src/views`：页面组件，按三端划分
- `src/layouts`：三端布局
- `src/router`：路由配置
- `src/stores`：Pinia 状态
- `src/utils`：请求封装与工具函数
- `src/components`：通用组件
