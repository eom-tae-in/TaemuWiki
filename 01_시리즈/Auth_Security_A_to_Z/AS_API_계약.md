---
tags: [java, spring, security]
---
# 돌멩이 서비스 API 계약 ^api-top

[[AS_학습_로드맵|학습 로드맵]] · 누가 무엇을: [[AS_권한_행렬|권한 행렬]] · 계약과 코드를 견주는 법: [[AS-17부_검증과_설계_검토#^as-67|67장]] · 필드를 가리는 까닭: [[AS-15부_애플리케이션과_데이터_보호#^as-56|56장]]

**계약에는 주소만 적지 않아요. 누가 청할 수 있고, 거절은 어떤 번호이고, 그 번호를 받은 앱이 무엇을 해야 하는지까지 적어요.**

![[as-a5_답마다_앱이_할_일.svg]]

- 여기의 요청과 응답은 통합 프로젝트에서 **진짜로 주고받은 것**이에요. 토큰과 번호만 `(이름표)`로 바꿨어요.
- 기계가 읽는 원본은 `_실습/capstone/openapi/rental-api.yaml`이에요. 문 13개가 코드와 같은지 시험이 견줘요.
- 액세스 토큰의 기한이 19초로 보이는 것은 시험이라 20초로 줄였기 때문이에요. 처음 값은 5분이에요.

## 등록한 앱 ^api-clients

| 앱 | 종류 | 로그인 | 청할 수 있는 범위 | 돌아올 주소 |
|---|---|---|---|---|
| `ride-mobile`<br>시민과 기사의 전화 앱 | 공개(비밀값 없음) | 전화의 브라우저에서 코드와 PKCE | rental.read rental.return rental.rent work.move | https://app.example.test/callback |
| `ride-web`<br>시민과 직원의 웹 화면을 맡은 화면 서버 | 비밀(서버가 비밀값을 가짐) | 브라우저에서 코드와 PKCE | rental.read rental.return region.manage rental.inspect | https://web.example.test/login/oauth2/code/ride |
| `ride-rental-api`<br>로그인이 살아 있는지 묻는 대여 서비스 | 비밀(서버가 비밀값을 가짐) | 사람의 로그인 없음 | 없음 | 없음 |

**청할 수 있는 범위와 받는 범위는 달라요.** 기사가 `ride-mobile`로 네 가지를 청해도, 기사라는 역할에 맞는 것만 받아요. 받은 것은 답의 `scope`에 적혀 있어요.

| 앱을 새로 등록하려면 정할 것 | 까닭 |
|---|---|
| 비밀값을 숨길 수 있나 | 전화 앱과 브라우저는 못 숨겨요. 공개 앱으로 등록해요 |
| 돌아올 주소 전체 | 한 글자도 다르면 안 돼요. `*`는 안 받아요 |
| 꼭 필요한 범위 | 더 달라고 하기는 쉽고, 뺏기는 어려워요 |
| 잃어버렸을 때 끊는 법과 연락할 사람 | 사고 난 날 찾으면 늦어요 |

## 토큰 받기 ^api-token

### 코드를 토큰으로 ^api-code

```text out=cap/api part=2
# 코드를 토큰으로
POST /oauth2/token
grant_type=authorization_code&client_id=ride-mobile
&code=(코드)&code_verifier=(검증값)&redirect_uri=(등록한 주소)
→ 200
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
{
  "access_token": "(액세스 토큰)",
  "refresh_token": "(갱신 토큰)",
  "scope": "rental.rent rental.read openid rental.return",
  "id_token": "(ID 토큰)",
  "token_type": "Bearer",
  "expires_in": 19
}
```

| 받은 것 | 쓰는 곳 | 쓰면 안 되는 곳 |
|---|---|---|
| `access_token` | 대여 API의 `Authorization` 머리글 | 앱이 열어서 사람을 알아내기 |
| `refresh_token` | 이 주소로 다시 받을 때만 | API에 보내기 |
| `id_token` | 앱이 "누가 로그인했나"를 한 번 확인 | **API에 보내기. 401이에요** |
| `scope` | 단추를 보일지 정하기 | 허락의 근거로 삼기. 판단은 서버가 해요 |

**`scope`는 토큰에 진짜로 들어간 범위와 같아야 해요.** 앱이 청한 것과 다르면 서버가 알려 줘야 한다는 것이 표준의 요구예요(RFC 6749 3.3절, MUST).

### 갱신 ^api-refresh

```text out=cap/api part=3
# 갱신
POST /oauth2/token
grant_type=refresh_token&client_id=ride-mobile
&refresh_token=(갱신 토큰)
→ 200
{
  "access_token": "(액세스 토큰)",
  "refresh_token": "(갱신 토큰)",
  "scope": "rental.rent rental.read openid rental.return",
  "id_token": "(ID 토큰)",
  "token_type": "Bearer",
  "expires_in": 19
}
```

- **받자마자 옛것을 버리고 새것을 저장해요.** 옛것을 다시 보내면 도둑으로 봐요.
- 한 번에 하나만 갱신해요. 화면 둘이 동시에 부르면 로그인이 끝나요([[AS-12부_갱신_회수_로그아웃#^as-45|45장]]).
- 답을 못 받았으면 다시 로그인해요. 옛것을 한 번 더 보내지 않아요.

```text out=cap/api part=21-22
# 이미 쓴 갱신 토큰을 한 번 더
POST /oauth2/token
grant_type=refresh_token&client_id=ride-mobile
&refresh_token=(이미 쓴 갱신 토큰)
→ 400
{"error": "invalid_grant"}

# 그 뒤에는 새 갱신 토큰도
POST /oauth2/token
grant_type=refresh_token&client_id=ride-mobile
&refresh_token=(새 갱신 토큰)
→ 400
{"error": "invalid_grant"}
```

옛 갱신 토큰을 한 번 더 보내자 **새 갱신 토큰까지** 막혔어요. 도둑과 주인 가운데 누가 새것을 가졌는지 서버는 몰라서, 둘 다 다시 로그인하게 해요.

### 로그아웃 ^api-logout

| 앱 | 부르는 곳 | 끝나는 것 |
|---|---|---|
| 전화 앱 | `POST /oauth2/revoke`에 갱신 토큰 | 이 전화의 로그인 전부. 다른 기기는 그대로예요 |
| 웹 화면 | 화면 서버의 `POST /logout` | 화면 서버의 세션과 인가 서버의 로그인 |

갱신 토큰 하나를 거둘 때 그 로그인 전체를 끝내는 것은 **이 프로젝트의 선택**이에요. 표준은 같은 허락에서 나온 액세스 토큰도 함께 막는 것을 권해요(RFC 7009 2.1절, SHOULD).

## 읽기 ^api-read

### 같은 대여, 다른 칸 ^api-same

```text out=cap/api part=4
# 빌린 사람이 보는 대여
GET /regions/A/rentals/RT2
Authorization: Bearer (액세스 토큰)
→ 200
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
{
  "region": "A",
  "id": "RT2",
  "bike": "T2",
  "state": "ACTIVE",
  "fee": null
}
```

```text out=cap/api part=5
# 지역 관리자가 보는 같은 대여
GET /regions/A/rentals/RT2
Authorization: Bearer (액세스 토큰)
→ 200
{
  "region": "A",
  "id": "RT2",
  "bike": "T2",
  "state": "ACTIVE",
  "rider": "r**"
}
```

관리자의 답에는 `fee`가 없고 `rider`가 가려져 있어요. **없는 칸을 `null`로 보내지도 않아요.** 있다는 사실도 알릴 필요가 없어요.

| 칸 | 뜻 | 약속 |
|---|---|---|
| `region` + `id` | 대여의 이름 | **둘을 함께** 저장해요. `id`만으로는 하나가 아니에요 |
| `state` | `ACTIVE`, `RETURNING`, `UNKNOWN`, `REVIEW`, `CLOSED` | 모르는 값이 오면 "확인 중"으로 보여 줘요 |
| `fee` | 끝난 요금 | `CLOSED`가 되기 전에는 `null`이에요. 0이 아니에요 |

### 없는 것과 남의 것 ^api-hidden

```text out=cap/api part=14-15
# 남의 대여
GET /regions/A/rentals/RT6
Authorization: Bearer (액세스 토큰)
→ 404
{
  "timestamp": "(시각)",
  "status": 404,
  "error": "Not Found",
  "path": "/regions/A/rentals/RT6"
}

# 없는 대여
GET /regions/A/rentals/R-none
Authorization: Bearer (액세스 토큰)
→ 404
{
  "timestamp": "(시각)",
  "status": 404,
  "error": "Not Found",
  "path": "/regions/A/rentals/R-none"
}
```

**두 답이 똑같아요.** 다르면 번호를 하나씩 넣어 보며 남의 대여가 있는지 알 수 있어요. 본문에도 까닭을 적지 않아요.

## 바꾸기 ^api-write

### 새로 빌리기 ^api-rent

```text out=cap/api part=6-7
# 새로 빌리기
POST /regions/A/rentals
Authorization: Bearer (액세스 토큰)
Idempotency-Key: (요청 번호)
{"bike":"T3"}
→ 201
{
  "region": "A",
  "id": "(새 번호)",
  "bike": "T3",
  "state": "ACTIVE",
  "fee": null
}

# 같은 번호로 한 번 더
POST /regions/A/rentals
Authorization: Bearer (액세스 토큰)
Idempotency-Key: (요청 번호)
{"bike":"T3"}
→ 200
{
  "region": "A",
  "id": "(새 번호)",
  "bike": "T3",
  "state": "ACTIVE",
  "fee": null
}
```

`Idempotency-Key`는 "이것은 같은 요청이에요"라는 표시예요. 한 번 누를 때마다 새로 만들고, 답을 못 받아 다시 보낼 때는 **같은 값**을 써요. 처음은 201, 다시는 200이고 대여는 하나예요.

```text out=cap/api part=8
# 그사이 나간 자전거
POST /regions/A/rentals
Authorization: Bearer (액세스 토큰)
Idempotency-Key: (요청 번호)
{"bike":"T3"}
→ 409
{
  "timestamp": "(시각)",
  "status": 409,
  "error": "Conflict",
  "path": "/regions/A/rentals"
}
```

409에는 까닭이 없어요. 자전거가 나갔든 지역이 멈췄든 앱이 할 일은 같아요. 지도를 새로 읽어요.

### 반납 ^api-return

```text out=cap/api part=9-10
# 반납
POST /regions/A/rentals/RT2/return-requests
Authorization: Bearer (액세스 토큰)
→ 202
{"state": "RETURNING"}

# 끝난 뒤 한 번 더 반납
POST /regions/A/rentals/RT2/return-requests
Authorization: Bearer (액세스 토큰)
→ 200
{"state": "CLOSED"}
```

**202는 끝났다는 뜻이 아니에요.** 받았다는 뜻이에요. 자물쇠가 닫힌 것을 확인해야 `CLOSED`가 돼요. 앱은 "반납을 확인하고 있어요"라고 말해요.

### 위임 ^api-delegate

| 차례 | 부르는 문 | 답 |
|---|---|---|
| 청하기 | `POST /delegations`에 지역, 까닭, 몇 분 | 201과 번호 |
| 승인 | `POST /delegations/{id}/approve`. **다른 운영자가** | 200 |
| 보기 | 보통의 조회 문 | 200. 기한이 지나면 404 |

```text out=cap/api part=16-17
# 까닭 없는 위임
POST /delegations
Authorization: Bearer (액세스 토큰)
{"region":"A","purpose":"","minutes":10}
→ 400
{
  "timestamp": "(시각)",
  "status": 400,
  "error": "Bad Request",
  "path": "/delegations"
}

# 오래된 로그인으로 승인
POST /delegations/(번호)/approve
Authorization: Bearer (액세스 토큰)
→ 401
WWW-Authenticate: Bearer error="insufficient_user_authentication", max_age="300"
```

두 번째 답의 `insufficient_user_authentication`은 "토큰은 맞지만 **로그인한 지 오래됐다**"는 뜻이에요(RFC 9470). 앱은 `max_age=300`을 붙여 로그인 화면으로 다시 보내요. 갱신으로는 풀리지 않아요. 갱신은 로그인한 때를 새로 만들지 않아요([[AS-2부_신뢰_경계와_개인정보_최소화#^as-06|06장]]).

## 거절 ^api-deny

```text out=cap/api part=11
# 토큰 없이
GET /regions/A/rentals
→ 401
WWW-Authenticate: Bearer
  resource_metadata="/.well-known/oauth-protected-resource"
```

```text out=cap/api part=12
# 못 받는 토큰(ID 토큰)
GET /regions/A/rentals
Authorization: Bearer (ID 토큰)
→ 401
WWW-Authenticate: Bearer error="invalid_token",
  error_description="(영어 설명)",
  error_uri="https://tools.ietf.org/html/rfc6750#section-3.1",
  resource_metadata="/.well-known/oauth-protected-resource"
```

```text out=cap/api part=13
# 범위가 없음(관리자의 반납)
POST /regions/A/rentals/RT2/return-requests
Authorization: Bearer (액세스 토큰)
→ 403
WWW-Authenticate: Bearer error="insufficient_scope",
  error_description="(영어 설명)",
  error_uri="https://tools.ietf.org/html/rfc6750#section-3.1"
```

| 앱이 볼 것 | 앱이 안 볼 것 |
|---|---|
| 번호(401, 403) | 영어 설명 `error_description`. 판이 바뀌면 글도 바뀌어요 |
| `error`의 낱말 하나 | `error_uri` |

`WWW-Authenticate`의 `error="invalid_token"`은 "새 토큰을 받아 보라"는 뜻이에요. `insufficient_scope`는 "받아 봐도 같다"예요. **스프링이 붙인 영어 설명은 기본값**이고 약속한 계약이 아니에요.

| 번호 | 다시 보내도 되나 |
|---|---|
| 400, 403, 404 | 안 돼요. 같은 답이 와요 |
| 401 | 새 토큰으로 **한 번만** |
| 409 | 새로 읽은 뒤 사람이 다시 고르면 |
| 503 | `Retry-After`만큼 기다린 뒤. 앱마다 조금씩 다른 때에 |
| 답이 없음 | 새로 빌리기는 같은 `Idempotency-Key`로. 반납은 그대로 다시 보내도 한 번이에요 |

## 이어진 연결 ^api-stream

```text out=cap/api part=20
# 이어진 연결
GET /me/stream
Authorization: Bearer (액세스 토큰)
→ 200
data:open
:beat
(서버가 연결을 닫음)
```

| 약속 | 까닭 |
|---|---|
| 이 문은 **본인 앞으로 온 것**만 보내요. 주소에 남의 번호를 적을 곳이 없어요 | 구독할 이름을 앱이 고르면 남의 것도 고를 수 있어요([[AS-13부_브라우저_모바일_실시간_연결#^as-50\|50장]]) |
| 토큰의 기한이 되거나 로그인이 끊기면 서버가 닫아요 | 열 때 한 번 본 것으로 계속 보내지 않으려고요 |
| 닫히면 앱은 갱신하고, 다시 잇고, **조회를 한 번** 해요 | 닫힌 동안의 소식은 다시 보내 주지 않아요 |
| 소식에는 번호와 바뀐 사실만 담아요 | 푸시와 연결은 화면이 잠긴 채로도 보여요([[AS-13부_브라우저_모바일_실시간_연결#^as-51\|51장]]) |

**이 실습의 연결은 `open`과 심장 소리만 보내요.** 진짜 소식을 실어 보내는 것은 [[AS-13부_브라우저_모바일_실시간_연결#^as-50|50장]]과 [[AS-13부_브라우저_모바일_실시간_연결#^as-51|51장]]의 실험에서 따로 했어요.

## 서비스끼리 ^api-inside

| 부르는 쪽 | 문 | 증명 | 거절 |
|---|---|---|---|
| 인가 서버 → 대여, 화면 서버 | `POST /internal/events` | 서명한 알림. 종류 `secevent+jwt`, 받는 쪽마다 다른 `aud`, 60초 | 401 |
| 대여 → 인가 서버 | `POST /oauth2/introspect` | 대여 서비스의 이름과 비밀값 | 401. 살아 있지 않은 토큰은 `active: false` |
| 화면 서버 → 대여 | 앱과 같은 문 | **그 사람의** 액세스 토큰 | 앱과 같음 |

화면 서버는 자기 이름으로 대여를 부르지 않아요. 부르면 "누가 청했나"가 사라져요([[AS-14부_MSA_게이트웨이_장치_신뢰#^as-53|53장]]).

```text out=cap/api part=18-19
# 끊었다는 알림의 문에 액세스 토큰을 보냄
POST /internal/events
(액세스 토큰)
→ 401

# 다른 서비스 앞으로 온 알림을 보냄
POST /internal/events
(aud가 화면 서버인 알림)
→ 401
```

알림의 문은 **바깥에 열려 있다고 생각하고** 만들었어요. 주소를 아는 것만으로는 아무도 못 끊어요. 두 번 와도 결과가 같고, 받으면 202예요.

## 본인의 계정 ^api-account

이 문들은 인가 서버에 있고 토큰이 아니라 **인가 서버의 세션**으로 들어와요. 앱은 브라우저 화면을 열어 줘요.

| 문 | 하는 일 | 다시 묻는 것 |
|---|---|---|
| `GET /me/devices` | 살아 있는 로그인 보기 | 없음 |
| `POST /me/devices/{sid}/end` | 기기 하나 끊기 | 비밀번호 |
| `POST /me/end-all` | 모두 끊기 | 비밀번호 |
| `POST /me/password` | 비밀번호 바꾸기. 모든 로그인이 끝나요 | 지금 비밀번호. 새것은 15자부터 |
| `POST /me/links`, `/me/links/end` | 외부 계정 잇기와 끊기 | 비밀번호와 외부 계정의 새 로그인 |

## 계약을 바꿀 때 ^api-change

| 바꾸는 것 | 괜찮은가 |
|---|---|
| 답에 칸을 더하기 | 괜찮아요. 앱은 모르는 칸을 무시해요. **그 칸을 누가 보는지는 [[AS_권한_행렬#^mx-fields\|필드 표]]에 먼저 적어요** |
| `state`에 새 값 | 앱이 모르는 값을 "확인 중"으로 보여 준다면 괜찮아요. 먼저 확인해요 |
| 200을 404로 | 권한을 좁히는 일이에요. 앱이 404를 견디는지 보고 해요 |
| 404를 403으로 | **안 돼요.** 있다는 사실이 새요 |
| 범위의 이름 | 새 이름을 더하고, 모든 앱이 옮긴 뒤에 옛것을 빼요 |
| 토큰의 기한을 늘리기 | 계약이 아니라 약속이 바뀌어요. [[AS_설계_결정문#^adr-3\|결정 3]]부터 고쳐요 |
