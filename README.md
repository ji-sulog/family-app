# 우리 집 살림

우리 집 일을 같이 정하고, 살림을 같이 보는 가족 앱. 용돈·의제·공개 범위 요청을 올리고 결정하는 작은 결재 엔진 위에 월별 가족 지출을 얹었다. 편지와 사진은 결재 코드를 고치지 않고 더한 모듈이다.

- 설계: [docs/design.md](docs/design.md)
- 사용 설명서: [backend/src/main/resources/manual.md](backend/src/main/resources/manual.md). 만들 예정인 도우미 챗봇도 이 설명서로 답한다
- 핵심 코드와 그렇게 짠 이유: [docs/notes.md](docs/notes.md)
- 최근에 한 일과 정해야 할 것: [docs/worklog.md](docs/worklog.md)

| | |
| --- | --- |
| 백엔드 | Java 21, Spring Boot, Spring Security, JPA, Flyway, PostgreSQL |
| 앱 | React Native(Expo, Expo Router), TypeScript |
| 테스트 | JUnit, Testcontainers |

> 아직 배포하지 않았다. 남은 일은 [docs/notes.md](docs/notes.md)의 "아직 없는 것"에 있다.

## 실행

JDK 21, Node.js, 실행 중인 Docker가 필요하다. 터미널 두 개를 쓴다. (PowerShell 기준)

```powershell
# 1. DB와 백엔드 (http://localhost:8080)
docker compose up -d --wait
cd backend
.\gradlew.bat bootRun --args=--spring.profiles.active=local
```

```powershell
# 2. 앱 (http://localhost:8081)
cd app
npm install
npm run web
```

맨 위의 검은 줄에서 엄마, 아빠, 민준, 서연을 누르면 비밀번호 없이 예시 가족으로 바꿔가며 써볼 수 있다. 이 줄은 개발할 때만 보인다.

직접 가입해보려면 가족 탭에서 로그아웃하고 "우리 가족을 새로 만들래요"를 누른다. 가족 탭에서 다른 가족을 등록하고 초대 링크를 만든 뒤, 시크릿 창에서 열면 그 사람으로 시작할 수 있다.

## 테스트

Docker가 켜져 있어야 한다. 테스트용 PostgreSQL은 알아서 뜨고 사라진다.

```powershell
cd backend
.\gradlew.bat test
```

```powershell
cd app
npx tsc --noEmit
```

## 관리자 모드 켜기

서비스 운영자 한 명이 웹의 `/admin`에서 쓴다. 가입 화면은 없고, 아이디와 비밀번호 해시를 환경 변수로 넣지 않으면 꺼져 있다. 비밀번호와 해시는 저장소에 적지 않는다.

```powershell
# 1. 해시 만들기. 비밀번호를 물어보고(16자 이상) 해시 한 줄을 보여준다
cd backend
.\gradlew.bat bootJar
java "-Dloader.main=com.family.app.admin.AdminPasswordHash" -cp build\libs\backend-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher

# 2. 환경 변수를 넣고 백엔드를 켠다. 해시에는 $가 있어서 작은따옴표로 감싼다
$env:APP_ADMIN_LOGIN_ID = '아이디'
$env:APP_ADMIN_PASSWORD_HASH = '1번에서 나온 해시'
.\gradlew.bat bootRun --args=--spring.profiles.active=local
```

세션 쿠키가 하나라서, 관리자로 로그인하면 그 브라우저의 가족 로그인은 끊긴다. 시크릿 창에서 여는 것이 편하다.

## 배포하기

서버 한 대에 웹, 백엔드, DB를 함께 올린다. 도메인 하나와 Docker가 필요하고, 도메인이 그 서버를 가리키고 80, 443 포트가 열려 있으면 HTTPS 인증서는 알아서 받는다.

```sh
cp .env.example .env      # 도메인과 DB 비밀번호를 채운다
docker compose -f compose.prod.yaml up -d --build --wait
```

- 바깥에는 `web`(Caddy)만 열린다. 화면과 API가 한 주소라서 CORS가 필요 없고, 백엔드와 DB에는 바깥에서 닿지 않는다.
- 비밀번호 없이 들어가는 개발용 기능은 `local` 프로필과 개발용 화면에만 있어서 배포판에는 없다.
- 서버에 IPv6 주소(AAAA)를 연결했다면 Docker에서도 IPv6를 켠다. 켜지 않으면 IPv6로 온 사람이 모두 한 주소로 보여, 로그인 시도 제한을 함께 쓰게 된다. (확인해보지는 않았다)
- DB 비밀번호는 처음 켤 때 정해진다. 나중에 `.env`만 바꾸면 백엔드가 DB에 들어가지 못한다.
- 새 버전은 `git pull` 뒤에 같은 명령을 다시 실행한다. 테이블 변경은 켜질 때 저절로 된다.

백업은 하루에 한 번 돌리고, 파일은 다른 곳에 둔다. 편지와 사진까지 모두 들어 있으므로 아무나 열 수 없는 곳이어야 한다.

```sh
docker compose -f compose.prod.yaml exec -T db pg_dump -U family -Fc family > family-$(date +%F).dump
# 되돌리기. 지금 있는 내용을 덮어쓴다
docker compose -f compose.prod.yaml stop backend
docker compose -f compose.prod.yaml exec -T db pg_restore -U family -d family --clean --if-exists < family-2026-12-25.dump
docker compose -f compose.prod.yaml start backend
```

## 폰에서 켜기

안드로이드 에뮬레이터의 Expo Go에서는 확인했고, 실제 폰과 아이폰에서는 아직 확인하지 않았다. 폰과 컴퓨터가 같은 와이파이에 있어야 한다.

> 비밀번호 없이 들어가는 개발용 기능까지 같은 와이파이의 다른 기기에 열리게 된다. 집처럼 믿을 수 있는 와이파이에서만 하고, 다 쓰면 끈다.

1. `ipconfig`로 컴퓨터의 IPv4 주소를 확인한다. 아래에서는 `192.168.0.10`이라고 한다.
2. 백엔드를 다른 기기에서도 접속할 수 있게 켠다. Windows 방화벽이 물으면 개인 네트워크만 허용한다.

   ```powershell
   cd backend
   $env:SERVER_ADDRESS = "0.0.0.0"
   .\gradlew.bat bootRun --args=--spring.profiles.active=local
   ```

3. 앱에 백엔드 주소를 알려주고 켠다.

   ```powershell
   cd app
   $env:EXPO_PUBLIC_API_URL = "http://192.168.0.10:8080"
   npx expo start
   ```

4. 폰에 Expo Go를 깔고 터미널에 나온 QR 코드를 찍는다. 안드로이드는 Expo Go 안에서, 아이폰은 기본 카메라로 찍는다.

   아이폰은 컴퓨터와 폰이 같은 Expo 계정으로 로그인되어 있어야 한다. 컴퓨터에서는 `npx expo login`, 폰에서는 Expo Go 홈의 오른쪽 위 아이콘을 누른다.

- 실행 방법대로 이미 켜둔 백엔드와 앱이 있으면 먼저 끈다. 같은 포트를 쓴다.
- 스토어의 Expo Go는 SDK 버전을 하나만 지원한다. 이 앱은 SDK 58이고, 스토어는 2027년 1월 초에 59로 바뀔 예정이다. "incompatible"이라고 나오면 버전이 맞지 않는 것이다.
- 폰에서 만든 초대 링크는 `localhost` 주소라서 다른 기기에서 열리지 않는다. 사람을 바꿔보려면 맨 위의 개발용 줄을 쓴다.
