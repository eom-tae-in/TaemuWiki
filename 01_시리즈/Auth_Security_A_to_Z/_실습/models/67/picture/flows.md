# 로그인 구조도 (최종_v3)

```mermaid
sequenceDiagram
  participant 앱
  participant 서버
  앱->>서버: POST /api/v1/login(아이디, 비밀번호)
  서버-->>앱: 토큰
  앱->>서버: POST /api/v1/return(토큰)
  서버-->>앱: 완료
```
