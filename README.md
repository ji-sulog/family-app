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

## 폰에서 켜기

아직 실제 폰에서 확인하지 않은 방법이다. 폰과 컴퓨터가 같은 와이파이에 있어야 한다.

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

4. 폰에 Expo Go를 깔고 터미널에 나온 QR 코드를 찍는다.
