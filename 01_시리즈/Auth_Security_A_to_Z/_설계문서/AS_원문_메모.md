# 원문 메모 (2026-12-25에 확인)

본문에 쓸 때 근처에 링크를 둬요. 받은 곳: `/home/user/as/src/`(ss=Spring Security 7.1.3 소스와 문서, owasp-cs, nist, asvs 5.0, mdn, rfc/t/rfcNNNN.txt). RFC 9700·9449·10017·OIDC Core·카카오·구글은 WebFetch로 읽음(12만 자까지만 보임).

## 표준의 지금 상태
- OAuth 2.0 RFC 6749(2012), Bearer RFC 6750, 보안 권고 **RFC 9700**(BCP 240, 2025-01).
- **OAuth 2.1은 아직 초안**: draft-ietf-oauth-v2-1-18(2026-12-11), WG 문서, IESG 제출 전. https://datatracker.ietf.org/doc/draft-ietf-oauth-v2-1/
- **브라우저 앱 문서는 RFC 10017로 발행**(BCP 212, 2026-08). 지시서가 말한 초안 상태는 끝남. https://www.rfc-editor.org/rfc/rfc10017.html
- RFC 10027 기기 사이 흐름의 보안(BCP, 2026-08), RFC 10070 JWT 클라이언트 인증 갱신(2026-11), RFC 10092 도메인 사이 신원·인가 이어 주기(2026-12), RFC 9728 보호 자원 메타데이터(2025-04), RFC 9701 인트로스펙션의 JWT 응답(2025-01), RFC 9901 SD-JWT(2025-11).
- RFC 8725를 고치는 rfc8725bis-10은 RFC 편집 대기(아직 RFC 아님). Token Status List-22도 편집 대기.
- 쿠키: RFC 6265가 발행본. rfc6265bis-22(2025-12-01)는 RFC 편집부 최종 검토 중이라 아직 RFC 번호 없음(SameSite, 접두어는 여기에 있음).
- **WebAuthn Level 3은 W3C 권고안**(2026-08-25). Level 2는 2021 권고안. https://www.w3.org/TR/webauthn-3/
- NIST SP 800-63-4 최종본(2025-07 발행, 저장소 2025-08-26). OWASP ASVS 5.0.
- Spring Boot 4.1.4, 4.2.1이 이미 나와 있음(2026-12-17 기준 메타데이터). 이 책은 지시서와 맞춘 4.1.3 고정이고 "최신"이라 쓰지 않음.

## RFC 9700 (절 번호와 말)
- 2.1 리다이렉트 URI는 **글자까지 같은지** 비교 MUST(네이티브 앱 localhost의 포트만 예외). 열린 리다이렉터 MUST NOT. 클라이언트는 CSRF를 막아야 함 MUST: PKCE 지원을 확인했으면 PKCE로, OIDC면 nonce로, 아니면 일회용 state. 여러 인가 서버와 거래하면 섞임 공격 방어 REQUIRED(iss 파라미터 RFC 9207).
- 2.1.1 공개 클라이언트 PKCE **MUST**, 기밀 클라이언트 RECOMMENDED. challenge/nonce는 거래마다 새로 MUST. S256 SHOULD(plain은 노출). 인가 서버 PKCE 지원 MUST, 다운그레이드 막기 MUST.
- 2.1.2 implicit SHOULD NOT. 2.4 비밀번호 직접 전달(ROPC) **MUST NOT**.
- 2.2.1 액세스 토큰 송신자 제한(mTLS, DPoP) SHOULD. 2.2.2 공개 클라이언트의 리프레시 토큰은 **송신자 제한 또는 회전 MUST**. 2.3 최소 권한, 대상 제한 SHOULD. 2.5 클라이언트 인증은 비대칭 키 RECOMMENDED. 2.6 메타데이터 게시 RECOMMENDED, 인가 응답은 암호화되지 않은 연결로 MUST NOT.
- 4.14 갱신: 회전에서 옛 토큰이 다시 오면 누가 진짜인지 모르므로 활성 갱신 토큰을 폐기(4.14.2).

## RFC 10017 (브라우저 앱)
- 세 구조: BFF(6.1), 토큰 중개 백엔드(6.2), 브라우저 안의 OAuth 클라이언트(6.3). BFF는 기밀 클라이언트 MUST.
- BFF 쿠키: Secure·HttpOnly MUST, SameSite=Strict SHOULD, Domain 붙이지 않기 SHOULD NOT, `__Host-Http-` 같은 접두어 SHOULD. CSRF 방어 MUST(SameSite만으로는 같은 site의 하위 도메인을 못 막음). 중계할 곳은 허용 목록 MUST.
- 브라우저 클라이언트: PKCE MUST, 비밀값으로 클라이언트 인증 요구 MUST NOT, 갱신 토큰은 회전이나 송신자 제한 MUST.

## RFC 6750 / 9068 / 9110 / OIDC
- 6750 3: 자격이 없거나 토큰이 안 되면 `WWW-Authenticate` MUST. invalid_request 400, invalid_token 401, insufficient_scope 403(각 SHOULD). 자격이 아예 없으면 오류 코드를 넣지 않는 것이 좋음(3.1). 한 요청에 두 방법으로 토큰 MUST NOT.
- 9068 2.1 typ `at+jwt`(MUST 미디어 타입, SHOULD application/ 뺀 값). 2.2 필수: iss exp aud sub client_id iat jti. 4: typ 확인, iss 정확히 일치, aud에 자기 자신, 서명, alg none 거절, exp.
- 9110 15.5.2 401은 WWW-Authenticate MUST. 15.5.4 403: 자격을 다시 내도 소용없을 수 있음, 숨기고 싶으면 404로 답해도 됨(MAY).
- OIDC Core 3.1.3.7: iss 정확히 일치 MUST, aud에 client_id MUST, exp MUST, nonce를 보냈으면 있어야 하고 같아야 함 MUST, 토큰 엔드포인트에서 직접 받았으면 TLS로 서명 확인을 대신 MAY(3.1.3.7의 6). auth_time은 max_age를 요청했을 때 확인. 5.3.2 UserInfo의 sub는 ID 토큰의 sub와 정확히 같아야 MUST. 5.7 안정되고 유일한 식별자는 iss+sub뿐, email 등은 MUST NOT.
- DPoP RFC 9449: 증명 JWT에 typ dpop+jwt, alg, jwk / jti, htm, htu, iat(, ath). cnf.jkt. XSS로 앱 안에서 돌아가는 코드는 범위 밖(11절).

## NIST SP 800-63B-4
- 비밀번호: 한 가지 인증으로만 쓰면 **15자 이상** SHALL, 다중 인증의 하나면 8자 이상 SHALL. 최대 64자 이상 허용 SHOULD. 조합 규칙 SHALL NOT, 주기적 변경 요구 SHALL NOT(유출 증거가 있으면 바꾸게 SHALL). 차단 목록과 **전체**를 비교 SHALL. 힌트 저장 SHALL NOT.
- 이메일을 대역 외 인증으로 SHALL NOT(메일로 보내는 확인·복구 코드는 별개). 문자(PSTN)는 제한된 인증 수단(3.2.9).
- AAL2에서는 피싱에 강한 방법을 하나 이상 제공 SHALL. 동기화되는 패스키는 AAL3에 SHALL NOT.
- 세션: AAL2 전체 24시간 이하 SHOULD, 놀고 있는 시간 1시간 이하 SHOULD. AAL3 12시간 SHALL, 15분 SHOULD.
- 미국 연방기관용 지침이에요. 국내 의무가 아니에요.

## 국내
- KISA 용어(https://identity.kisa.or.kr/web/main/contents/M010-05): 본인확인서비스 = "본인확인 입력정보를 이용하여 이용자를 안전하게 식별, 인증하기 위해 본인확인기관이 제공하는 서비스". CI = "정보통신서비스 제공자의 온ㆍ오프라인 서비스 연계를 위해 본인확인기관이 이용자의 주민번호와 본인확인기관간 공유 비밀정보를 이용하여 생성한 정보". DI = 웹사이트 가입자의 중복가입 여부를 확인하는 정보. 본인확인기관은 정보통신망법 제23조의3에 따라 지정(페이지는 옛 이름 방송통신위원회).
- 정보통신망법 제23조의6(연계정보의 안전조치, 2024-01-23 신설, 3·4항 2025-10-01 개정): 이용기관은 연계정보를 **주민등록번호와 분리해 보관·관리**하고 안전조치를 해야 함. 점검 주체는 방송미디어통신위원회. (조문 확인: itwiki의 법령 사본. 원문은 law.go.kr에서 다시 볼 것)
- 카카오(2026-10-27 사본): OIDC를 앱 관리에서 켬, ID 토큰 iss `https://kauth.kakao.com`, aud 앱 키, sub 회원번호, RS256. 회원번호는 **앱마다 다름**. 액세스 토큰 REST 6시간(Android/iOS 12, JS 2), 리프레시 2개월(1개월 남으면 새로). 로그아웃은 토큰만, 브라우저의 카카오계정 세션은 남음. 연결 끊기 `/v1/user/unlink`는 동의 철회 + 토큰 폐기. client_secret 기본 켜짐. 메타데이터에 S256 있음. CI는 동의항목, 권한 필요. 연결 해제 웹훅, 계정 상태 변경 웹훅(SSF/SET).
- 네이버 개발자 문서는 이 환경에서 열리지 않음(차단). 본문에는 "직접 확인하지 못함"으로 적고 확인할 칸만 줌.
- 구글(2026-12-25): sub는 "unique among all Google Accounts and never reused". email을 고유 키로 쓰지 말 것. iss는 `https://accounts.google.com` 또는 `accounts.google.com`. hd 요청 파라미터만 믿지 말고 클레임 확인. 리프레시 토큰은 access_type=offline일 때.

## 9부를 쓰며 다시 본 것 (2026-12-25)
- KISA 용어 원문: 본인확인기관 = 법 제23조의3제1항에 따라 지정을 받은 인증기관. 이용기관 = 본인확인서비스를 이용하는 기관. DI(중복가입 방지정보) = 중복가입 여부를 확인하는 데 사용, 이용자의 주민번호 + **웹사이트 식별번호** + 기관 간 공유비밀정보로 만듦. CI는 주민번호 + 공유 비밀정보(웹사이트 번호 없음).
- KISA 자료실(https://www.kisa.or.kr/2060308): "본인확인서비스 제공을 위한 본인확인기관-이용기관간 API 규격(2025.12)", "연계정보 이용기관 안전조치 실태점검 설명회 자료 및 FAQ(2026.6)"가 있음. 첨부 PDF 본문은 이 환경에서 읽지 못함.
- 카카오 활용하기(https://developers.kakao.com/docs/latest/kakaologin/utilize): "카카오는 본인인증기관이 아니므로 카카오계정의 연계정보로 서비스의 본인 인증을 대신할 수 없음". 이메일 항목은 인증 여부와 유효 여부를 함께 줌. ID 토큰 확인: iss, aud(앱 키), exp, nonce, 서명(kid).
- 카카오 이해하기: 연결 해제는 "서비스 이용 동의를 철회하고, 액세스 토큰과 리프레시 토큰을 모두 폐기". 회원번호는 "앱별 사용자 고유 ID".
- 애플(WWDC22 10122): 이용자 식별자는 "same identifier across all the apps in your developer team". 이름과 메일은 계정을 처음 만들 때만 옴. "hide my email"은 숨긴 전달 주소. 메일이 없는 계정도 있음. 탈퇴하려면 유효한 토큰으로 auth/revoke. 서버 알림(동의 철회, 계정 삭제)은 애플이 서명한 JWT.
- 구글: email을 고유 식별자로 쓰면 안 됨. sub는 재사용되지 않음. email_verified는 확인 여부.
- 네이버: 검색으로도 개발자 문서 원문을 열지 못함.
- 스프링(7.1.3) 클라이언트: `ClientSettings.requireProofKey` 처음 값 true(기밀 클라이언트도). nonce는 해시해서 보냄. UserInfo의 sub가 ID 토큰과 다르면 `invalid_user_info_response`. ID 토큰 시계 오차 60초.


## 13부에서 확인한 것(2026-12-25)
- RFC 10017 = BCP 212(2026-08). 6.1.4.3: BFF에 남는 공격은 "이용자의 브라우저를 빌려 요청하기"(client hijacking)뿐이라고 함. 6.1.4.1: 브라우저 앱의 본성이라 나쁜 코드를 막는 수밖에 없음. 6.2 중개 백엔드는 액세스 토큰이 브라우저에 드러남. 6.3 브라우저 앱: localStorage가 Web Worker보다 닿기 쉬움, 갱신 토큰을 Worker에 가두면 그 토큰으로 새로 받는 것은 막지만 **새 인가 흐름**은 못 막음, DPoP 키를 꺼낼 수 없는 CryptoKeyPair로 IndexedDB에.
- RFC 8252: 7.1 앱 고유 주소는 거꾸로 쓴 도메인 이름 MUST. 7.2 https 주소를 SHOULD 우선. 7.3 루프백 포트. 8.1 PKCE MUST. 8.4 앱 종류를 등록 때 적기 REQUIRED. 8.5 앱에 같이 넣은 비밀값은 비밀로 보면 안 됨(SHOULD NOT). 8.12 웹뷰 MUST NOT.
- Android Auth Tab(Chrome 137부터): 결과를 인텐트가 아니라 콜백으로 앱에 바로 줌. https 돌아올 주소는 Digital Asset Links 확인. 못 쓰면 Custom Tab으로.
- iOS ASWebAuthenticationSession: 같은 스킴을 등록한 앱이 여럿이어도 **부른 앱의 세션만** 콜백을 받음.
- Android Keystore: 키 재료가 앱 프로세스에 안 들어옴. 앱이 뚫리면 키를 **쓸 수는 있어도 꺼내지는 못함**. TEE/StrongBox는 기기가 그 조합을 지원할 때만.
- iOS kSecAttrAccessibleWhenUnlockedThisDeviceOnly: 잠금이 풀린 동안만, 새 기기로 옮겨지지 않음.
- FCM: 등록 토큰 API는 모든 플랫폼에서 deprecated, 대신 Firebase Installation ID(FID)와 `register()`/`unregister()`. 없앨 날짜는 안 적혀 있음(문서 2026-12-18). 등록을 시각과 함께 저장, 한 달 넘게 연결이 없으면 오래된 것으로, UNREGISTERED(404)면 지움, Android는 270일이면 만료.
- Spring Security 문서: WebSocket은 HTTP 연결 때의 Principal을 이어 씀. 보안은 **clientInboundChannel만** 지키고 clientOutboundChannel은 안 지킴(까닭은 성능). CONNECT에 CSRF 값 요구, Origin은 스프링이 처음부터 같은 출처만. 브라우저는 WebSocket에 동일 출처 정책을 안 씀.
- DPoPProofReplayValidator: iat 앞뒤 30초, jti를 캐시에 한 번만.
