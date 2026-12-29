FROM node:22-alpine AS builder
WORKDIR /app

COPY package.json ./
COPY packages/config/package.json ./packages/config/
COPY packages/ui/package.json ./packages/ui/
COPY packages/api-client/package.json ./packages/api-client/
COPY frontend/admin/admin-web/package.json ./frontend/admin/admin-web/

RUN npm install --workspace=@shms/admin-web --include-workspace-root

COPY packages/config ./packages/config
COPY packages/ui ./packages/ui
COPY packages/api-client ./packages/api-client
COPY frontend/admin/admin-web ./frontend/admin/admin-web

ARG VITE_API_MODE=rest
ARG VITE_API_BASE_URL=http://localhost:8081/api/v1
ENV VITE_API_MODE=$VITE_API_MODE
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

RUN npm run build --workspace=@shms/admin-web

FROM nginx:1.27-alpine AS runtime
COPY frontend/admin/admin-web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/frontend/admin/admin-web/dist /usr/share/nginx/html
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
