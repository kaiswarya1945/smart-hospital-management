FROM node:22-alpine AS builder
WORKDIR /app

COPY package.json ./
COPY packages/config/package.json ./packages/config/
COPY packages/ui/package.json ./packages/ui/
COPY packages/api-client/package.json ./packages/api-client/
COPY frontend/patient/patient-web/package.json ./frontend/patient/patient-web/

RUN npm install --workspace=@shms/patient-web --include-workspace-root

COPY packages/config ./packages/config
COPY packages/ui ./packages/ui
COPY packages/api-client ./packages/api-client
COPY frontend/patient/patient-web ./frontend/patient/patient-web

ARG VITE_API_MODE=rest
ARG VITE_API_BASE_URL=http://localhost:8081/api/v1
ENV VITE_API_MODE=$VITE_API_MODE
ENV VITE_API_BASE_URL=$VITE_API_BASE_URL

RUN npm run build --workspace=@shms/patient-web

FROM nginx:1.27-alpine AS runtime
COPY frontend/patient/patient-web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/frontend/patient/patient-web/dist /usr/share/nginx/html
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
