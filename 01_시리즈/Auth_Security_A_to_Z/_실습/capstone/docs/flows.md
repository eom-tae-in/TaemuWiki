# 순서도 셋

## 로그인

```mermaid
sequenceDiagram
  participant 앱 as 전화 앱
  participant 브 as 전화의 브라우저
  participant 인 as 인가 서버
  participant 대 as 대여 서비스
  앱->>브: 로그인 화면 열기(PKCE의 해시, state, nonce)
  브->>인: GET /oauth2/authorize
  인-->>브: 로그인 화면
  브->>인: POST /login
  인-->>앱: 등록한 주소로 코드
  앱->>인: POST /oauth2/token(코드, PKCE의 원래 값)
  인-->>앱: 액세스, 갱신, ID 토큰
  앱->>대: GET /regions/{region}/rentals(액세스 토큰)
  대-->>앱: 볼 수 있는 대여
```

## 갱신

```mermaid
sequenceDiagram
  participant 앱 as 전화 앱
  participant 인 as 인가 서버
  앱->>인: POST /oauth2/token(갱신 토큰)
  인->>인: 쓴 표시를 남김
  인-->>앱: 새 액세스, 새 갱신 토큰
  Note over 앱,인: 같은 갱신 토큰이 다시 오면 그 로그인을 닫아요
```

## 기기 끊기

```mermaid
sequenceDiagram
  participant 본 as 본인의 다른 기기
  participant 인 as 인가 서버
  participant 대 as 대여 서비스
  participant 화 as 화면 서버
  본->>인: POST /me/devices/{sid}/end(비밀번호 다시)
  인->>인: 로그인 끝냄, 알릴 일 적음
  인-->>본: 끊었어요
  인->>대: POST /internal/events(서명한 알림)
  대->>대: 토큰, 연결, 푸시 기기 끊음
  인->>화: POST /internal/events(서명한 알림)
  화->>화: 세션 닫음
```
