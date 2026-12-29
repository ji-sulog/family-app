FROM node:22-slim AS build
WORKDIR /src
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
# 데모(compose.demo.yaml)에서만 넣는다
ARG EXPO_PUBLIC_DEMO=
# 화면과 API의 주소가 같으므로 API 주소를 비운다
RUN EXPO_PUBLIC_API_URL= npx expo export -p web

FROM caddy:2-alpine
COPY --from=build /src/dist /srv
COPY Caddyfile /etc/caddy/Caddyfile
