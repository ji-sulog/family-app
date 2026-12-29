# 우리 집 살림

가족의 부탁과 결정을 **작은 결재 엔진**으로 옮긴 앱. "엄마, 카드에 돈 넣어줘" 한마디를 요청, 이유, 승인이나 거절, 기록으로 바꾼다. 승인된 용돈은 내 용돈과 이번 달 가족 지출에 더해진다. 실제 돈은 옮기지 않고 기록만 한다.

살림지기는 용돈과 살림을 결정하는 사람이고, 구성원은 용돈을 부탁하는 사람이다. 의제(같이 정할 일)는 누구나 올린다.

| 내 차례인 요청 | 거절에는 이유가 필요하다 | 고른 사람이 모두 승인해야 끝난다 |
| --- | --- | --- |
| <img src="docs/images/home.png" width="240" alt="살림지기의 홈. 결정할 요청 두 건에 승인과 거절 버튼이 있다"> | <img src="docs/images/reject.png" width="240" alt="거절 창. 이유를 적거나 자주 쓰는 말을 고른다"> | <img src="docs/images/agenda.png" width="240" alt="의제의 결재란. 엄마는 승인 도장을 찍었고 아빠는 대기 중이다"> |

## 눈여겨볼 것

| 문제 | 푼 방법 | 코드 | 확인하는 테스트 |
| --- | --- | --- | --- |
| 용돈 요청에 엄마의 승인과 아빠의 거절이 동시에 오면? | 요청 행을 비관적 락으로 먼저 잠그고 상태를 확인한다. 먼저 잡은 쪽만 반영된다 | [`DecisionService`](backend/src/main/java/com/family/app/request/DecisionService.java) | [`AllowanceConcurrencyTest`](backend/src/test/java/com/family/app/request/AllowanceConcurrencyTest.java) |
| 답을 못 받아 다시 보내거나 두 번 눌러 같은 요청이 겹치면? | 요청마다 붙는 고유 번호(멱등성 키)의 유니크 제약으로 막고, 늦은 쪽에도 먼저 저장된 요청을 돌려준다 | [`RequestService`](backend/src/main/java/com/family/app/request/RequestService.java) | [`AllowanceConcurrencyTest`](backend/src/test/java/com/family/app/request/AllowanceConcurrencyTest.java) |
| 끝난 결정을 다시 바꾸려 하면? | 상태 전이 규칙을 enum과 엔티티 안에 두어, 대기에서만 바뀐다 | [`RequestStatus`](backend/src/main/java/com/family/app/request/RequestStatus.java), [`FamilyRequest`](backend/src/main/java/com/family/app/request/FamilyRequest.java) | [`FamilyRequestTest`](backend/src/test/java/com/family/app/request/FamilyRequestTest.java), [`WithdrawTest`](backend/src/test/java/com/family/app/request/WithdrawTest.java) |
| 볼 수 없는 살림이 새어 나가면? | 화면이 아니라 서버가 가린다. 공동 지출만 보는 사람에게는 빼서 알아낼 수 없게 전체 합계도 주지 않는다 | [`SpendingService`](backend/src/main/java/com/family/app/spending/SpendingService.java) | [`VisibilityTest`](backend/src/test/java/com/family/app/spending/VisibilityTest.java) |
| 도우미 챗봇의 AI가 안 되는 일을 된다고 답하면? | 뜻이 가까운 항목을 임베딩으로 찾아 사용 설명서의 원문을 보여주고, AI가 쓴 답(RAG)은 [실험실]로 나눴다. 모델은 우리 서버에서 돌고 질문은 남기지 않는다 | [`ManualSearch`](backend/src/main/java/com/family/app/helper/ManualSearch.java), [`HelperService`](backend/src/main/java/com/family/app/helper/HelperService.java) | [`HelperQualityTest`](backend/src/test/java/com/family/app/helper/HelperQualityTest.java), [`HelperTest`](backend/src/test/java/com/family/app/helper/HelperTest.java) |

도우미는 만들면서 계속 쟀다. 방식과 다른 모델의 값은 [notes.md](docs/notes.md)의 21단계에 있다.

| 무엇을 | 잰 값 |
| --- | --- |
| 맞는 항목이 보여주는 세 개 안에 있음 | 방식을 정할 때 쓴 새 질문 30개 중 29개, 다 만든 뒤에 처음 물은 어려운 질문 15개 중 11개 |
| 앱과 상관없는 말에 "찾지 못했어요"라고 함 | 26개 중 23개 |
| [실험실]의 AI가 맞게 답함 (`gemma4:e2b-it-qat`) | 37개 중 약 30개. 하나씩 읽고 채점한 어림값이다 |

공개 범위는 이렇게 다르다. 같은 가족의 같은 달이다.

| 전체 공개 | 공동 지출만 |
| --- | --- |
| <img src="docs/images/full.png" width="240" alt="전체 공개인 구성원의 살림. 합계와 생활비, 교육비까지 보인다"> | <img src="docs/images/shared.png" width="240" alt="공동 지출만 보는 구성원의 살림. 합계가 없고 외식과 여행만 보인다"> |

## 결재 흐름

용돈, 의제, 살림 보기(지출을 모두 보게 해달라는 요청), 가구 탈퇴 요청이 모두 이 흐름을 탄다. 종류마다 올릴 수 있는 사람과 적는 내용, 결정할 사람, 승인 조건, 승인된 뒤 할 일이 다르다. 살림지기가 한 명뿐인 집의 탈퇴만 승인할 사람이 없어 요청 없이 정한다.

```mermaid
stateDiagram-v2
    direction LR
    [*] --> PENDING: 올리기
    PENDING --> APPROVED: 승인 조건을 채움
    PENDING --> REJECTED: 한 명이라도 거절
    PENDING --> WITHDRAWN: 결정이 없을 때 올린 사람이 거둠
    APPROVED --> [*]
    REJECTED --> [*]
    WITHDRAWN --> [*]
```

끝난 요청은 고치지 않는다. 거절됐거나 거둔 요청을 다시 올리면 앞 요청과 연결된 새 요청이 된다. 승인과 그 뒤에 할 일(용돈 기록 등)은 한 트랜잭션이라 함께 성공하거나 함께 취소된다.

## 구조

```mermaid
flowchart TB
    APP["앱: 웹, 안드로이드, 아이폰<br/>React Native (Expo)"] -->|HTTPS| API
    subgraph API["백엔드 (Spring Boot)"]
        direction TB
        ADMIN["관리자<br/>admin"]
        CORE["결정과 살림<br/>request, allowance, spending"]
        TALK["소통<br/>letter, photo, memo, bulletin"]
        HELP["도우미<br/>helper"]
        COMMON["공통<br/>member, auth, push, common"]
        ADMIN --> CORE & TALK & COMMON
        CORE --> COMMON
        TALK --> COMMON
        HELP --> COMMON
    end
    API --> DB[("PostgreSQL")]
    HELP -.->|글의 뜻 견주기| OLLAMA["Ollama (같은 서버)"]
    COMMON -.->|웹 푸시| PUSH["브라우저의 푸시 서비스"]
```

- 소통과 결정은 서로를 모른다. 편지, 사진, 메모, 공지는 결재 코드를 고치지 않고 더했다. [`ModuleBoundaryTest`](backend/src/test/java/com/family/app/letter/ModuleBoundaryTest.java)가 서로 가져다 쓰지 않는지 소스에서 검사한다.
- 아무도 관리자 모듈을 가져다 쓰지 않는다. 그래서 통째로 뺄 수 있다. ([`ModuleTest`](backend/src/test/java/com/family/app/ModuleTest.java))

| | |
| --- | --- |
| 백엔드 | Java 21, Spring Boot, Spring Security, JPA, Flyway, PostgreSQL |
| 앱 | React Native(Expo, Expo Router), TypeScript |
| 도우미 | Ollama(`bge-m3`, `gemma4`), RAG |
| 테스트 | JUnit, Testcontainers / Jest, React Native Testing Library |

## 더 읽을 것

- [왜 이렇게 짰나](docs/notes.md): 단계별 핵심 코드, 다르게 짜면 생기는 문제, 예상 질문과 답
- [설계서](docs/design.md): 무엇을 넣고 뺐는지와 그 까닭
- [작업일지](docs/worklog.md): 최근에 한 일과 찾아서 고친 결함
- [사용 설명서](backend/src/main/resources/manual.md): 앱을 쓰는 가족을 위한 글. 도우미 챗봇도 이 설명서로 답한다

아직 배포하지 않았다. 실제 폰에서도 아직 확인하지 않았다. 남은 일은 [notes.md](docs/notes.md)의 "아직 없는 것"에 있다.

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

## 도우미 챗봇 켜기

오른쪽 아래의 도장이를 누르면 사용 설명서에서 맞는 항목을 찾아준다. AI 모델은 이 PC에서 돌리므로 [Ollama](https://ollama.com)가 필요하다. 주소를 넣지 않으면 꺼져 있고 도장이도 보이지 않는다.

작은 모델은 안 되는 일을 된다고 답할 때가 있어서, 설명서 원문을 기본으로 보여주고 AI가 쓴 답(RAG)은 [실험실]로 나눴다. 측정 결과는 [docs/notes.md](docs/notes.md)에 있다.

```powershell
ollama pull bge-m3            # 항목 찾기 (메모리 약 1.2GB)
ollama pull gemma4:e2b-it-qat # [실험실] AI가 답 쓰기 (약 3.7GB). 안 받으면 아래 두 번째 줄을 뺀다

# 백엔드를 켤 터미널에서
$env:APP_HELPER_OLLAMAURL = "http://127.0.0.1:11434"
$env:APP_HELPER_WRITEMODEL = "gemma4:e2b-it-qat"
```

백엔드가 켜지고 설명서를 읽는 30초쯤 뒤부터 도장이가 보인다.

## 테스트

Docker가 켜져 있어야 한다. 테스트용 PostgreSQL은 알아서 뜨고 사라진다.

```powershell
cd backend
.\gradlew.bat test
```

도우미가 항목을 잘 찾는지는 진짜 모델이 있어야 잴 수 있어서, Ollama의 주소를 줄 때만 돈다.

```powershell
$env:HELPER_OLLAMA_URL = "http://127.0.0.1:11434"
.\gradlew.bat test --tests '*HelperQualityTest' -i
```

앱은 타입 검사와 화면 테스트를 돌린다. 이쪽은 Docker가 필요 없다.

```powershell
cd app
npx tsc --noEmit
npm test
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
- 비밀번호 없이 들어가는 개발용 기능은 `local` 프로필과 개발용 화면에만 있어서 배포판에는 없다. 아래의 데모만 예외다.
- 서버에 IPv6 주소(AAAA)를 연결했다면 Docker에서도 IPv6를 켠다. 켜지 않으면 IPv6로 온 사람이 모두 한 주소로 보여, 로그인 시도 제한을 함께 쓰게 된다. (확인해보지는 않았다)
- DB 비밀번호는 처음 켤 때 정해진다. 나중에 `.env`만 바꾸면 백엔드가 DB에 들어가지 못한다.
- 도우미의 모델도 이 서버에서 돈다. 처음 켤 때 Ollama 이미지(3.5GB)와 찾는 모델(1.2GB)을 받고, 다 받으면 도장이가 저절로 나타난다. 메모리는 모두 합쳐 4GB, [실험실]까지 켜면 8GB를 어림한다. [실험실]은 `.env`에 `HELPER_WRITE_MODEL`을 적어야 켜진다.
- 새 버전은 `git pull` 뒤에 같은 명령을 다시 실행한다. 테이블 변경은 켜질 때 저절로 된다.

### 둘러보는 데모로 올리기

누구나 가입하지 않고 "예시 가족으로 둘러보기"를 눌러 써보는 서버다. 누를 때마다 그 사람만 보는 예시 가족이 새로 생기고, 맨 위의 줄에서 엄마, 아빠, 민준, 서연으로 바꿔볼 수 있다. 하루가 지난 가족은 저절로 지운다.

```sh
docker compose -f compose.prod.yaml -f compose.demo.yaml up -d --build --wait
```

진짜 가족이 쓰는 서버와는 따로 둔다. DB 볼륨이 따로 생기므로 섞이지 않고, `compose.demo.yaml` 없이 켜면 이 기능은 서버에도 화면에도 없다.

### 도우미가 잘 답하는지 보기

도우미가 잘 답하는지는 날마다 모아 본다. 응답 시간, 실패율, 맞는 항목을 찾지 못한 비율이고, 누가 무엇을 물었는지는 적지 않는다.

```sh
docker compose -f compose.prod.yaml exec -T db psql -U family -c "SELECT * FROM helper_report ORDER BY day DESC, kind LIMIT 14"
```

### 백업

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
