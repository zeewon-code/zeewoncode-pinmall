FROM node:22-alpine AS build
WORKDIR /app

COPY package*.json ./
RUN npm ci

COPY . .
RUN npm run build

FROM nginx:1.27-alpine
COPY --from=build /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY rate-limit.conf /etc/nginx/conf.d/00-rate-limit.conf
COPY nginx-proxy.inc /etc/nginx/pinmall-proxy.inc

EXPOSE 80
