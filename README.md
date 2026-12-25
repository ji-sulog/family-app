# 우리 집 살림

우리 집 일을 같이 정하고, 살림을 같이 보는 가족 앱. 용돈·의제·공개 범위 요청을 올리고 결정하는 작은 결재 엔진 위에 월별 가족 지출을 얹었다.

- 설계: [docs/design.md](docs/design.md)
- 핵심 코드와 그렇게 짠 이유: [docs/notes.md](docs/notes.md)

| | |
| --- | --- |
| 백엔드 | Java 21, Spring Boot, Spring Security, JPA, Flyway, PostgreSQL |
| 앱 | React Native(Expo, Expo Router), TypeScript |
| 테스트 | JUnit, Testcontainers |

> 아직 배포하지 않았다. 배포 전에 필요한 것은 [docs/notes.md](docs/notes.md)의 "아직 없는 것"에 있다.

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

직접 가입해보려면 가족 탭에서 로그아웃하고 "부모예요, 가족을 만들래요"를 누른다. 가족 탭에서 다른 가족을 등록하고 초대 링크를 만든 뒤, 시크릿 창에서 열면 그 사람으로 시작할 수 있다.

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
