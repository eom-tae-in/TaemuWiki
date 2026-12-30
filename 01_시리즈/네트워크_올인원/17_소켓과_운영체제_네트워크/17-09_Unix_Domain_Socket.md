---
id: "17-09"
title: "Unix Domain Socket"
part: "17 소켓과 운영체제 네트워크"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, Linux 6.18, JDK 25, nginx 1.29.8, Redis 8.4"
tags: [network]
aliases: [Unix Domain Socket, UDS, 유닉스 소켓, AF_UNIX, docker.sock, mysqld.sock, SO_PEERCRED, UnixDomainSocketAddress]
---

# 17-09. Unix Domain Socket

**같은 컴퓨터에 있는 프로그램끼리도 IP와 포트가 필요할까요?**

> **한 문장 답**: 아니요. **파일 이름**을 주소로 쓰는 소켓이 있어요. 밖에서는 아예 닿을 수 없고, 누가 들어올 수 있는지를 파일 권한으로 정해요.

![[네트워크_17-09_대표.svg]]

**기억할 세 줄**

1. 주소가 IP와 포트가 아니라 **파일 경로**예요.
2. 좋은 점은 속도보다 **권한**이에요. 커널이 상대가 누구인지도 알려 줘요.
3. 서버가 죽어도 **파일은 남아서** 다음 시작을 막을 수 있어요.

## 0. 학습 정보

- **목표**
  - TCP 루프백과 Unix 소켓을 골라 쓰는 기준을 말해요.
  - 소켓 파일의 권한 오류와 남은 파일 문제를 풀어요.
  - `localhost`로 DB에 못 붙는 까닭 하나를 알아요.
- **선행 지식**: [[17-02_Socket_API|17-02 Socket API]], [[17-03_소켓_버퍼|17-03 소켓 버퍼]]
- **난이도**: 보통
- **관련 장**: [[08-05_포트_바인딩과_재사용|08-05 포트 바인딩과 재사용]], [[20-01_Proxy의_종류|20-01 Proxy의 종류]], [[28-03_방화벽과_WAF|28-03 방화벽과 WAF]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 파일이 주소인 소켓 | 3 | 3 | 4 | 2 | 3 |
| 권한과 상대 확인 | 2 | 2 | 4 | 2 | 3 |
| TCP 루프백과의 차이 | 3 | 3 | 3 | 3 | 1 |

## 1. 한 문장 정의

**Unix Domain Socket(유닉스 도메인 소켓, UDS)은** 같은 컴퓨터 안의 프로그램끼리 **파일 경로를 주소로** 이야기하는 소켓이에요. `socket`, `bind`, `connect`, `read`, `write`는 TCP와 똑같이 써요.

## 2. 쉽게 이해하기

> [!tip] 비유: 사내 통로
> - `127.0.0.1`: 옆 부서에 줄 서류를 봉투에 넣고 주소를 써서 **건물 우편함**에 넣어요. 우편함이 건물 안 편지인 것을 알고 바로 돌려줘요.
> - Unix 소켓: 두 부서 사이의 **문**이에요. 건물 밖에서는 이 문이 보이지도 않아요. 출입증이 있어야 열려요.

**비유와 다른 점**은 문이 파일이라는 거예요. 파일이 지워지면 문도 못 찾아요. 이미 들어온 사람은 계속 이야기할 수 있어요.

## 3. 등장 배경

소켓은 처음부터 다른 컴퓨터와도, 같은 컴퓨터와도 **한 가지 방법으로** 말하려고 만들었어요. 같은 컴퓨터 안이면 유실도 순서 뒤바뀜도 없어서, TCP가 하는 순서 번호와 확인 응답, 혼잡 제어가 모두 필요 없어요. 그래서 그 부분을 뺀 종류를 따로 뒀어요.

## 4. 핵심 개념

### 4.1 TCP와 IP를 건너뛰어요

보낸 데이터를 커널이 **상대의 받는 줄에 바로** 넣어요. 패킷도, 머리표도, 포트도 없어요. `tcpdump`에도 안 잡혀요.

| 잰 것 | `127.0.0.1` | Unix 소켓 |
|---|---:|---:|
| 자바로 100바이트 주고받기 | 35.0us | 27.6us |
| Redis `GET`, 연결 하나 | 초당 24,631개 | 초당 25,961개 |

차이가 생각보다 작아요. 시간의 대부분이 **잠든 상대를 깨우는 일**에 들기 때문이에요. 두 프로그램을 CPU 하나에 묶어 깨우는 시간을 없앴더니 둘 다 3.5~7.1us로 줄었어요.

Redis 문서는 리눅스에서 50%쯤 더 처리할 수 있다고 적어 두는데, 이 환경에서는 5%였어요. 다른 일로 바쁜 컴퓨터에서는 21us와 22us로 **뒤집히기도** 했어요.

**조건**: 연결 하나로 하나씩 주고받았어요. 세 번 재서 가운데 값이에요.

### 4.2 누가 들어올지 파일 권한으로 정해요

![[네트워크_17-09_문의_권한.svg]]

들어가려면 소켓 파일에 **쓰기 권한**이 있어야 해요. 비밀번호 전에 운영체제가 막아 주는 거예요. TCP 포트는 그 컴퓨터의 누구나 두드릴 수 있어요.

들어온 상대의 사용자 번호와 프로세스 번호는 **커널이 알려 줘요**(`SO_PEERCRED`). 상대가 꾸밀 수 없어서, PostgreSQL은 이것만으로 비밀번호 없이 로그인시키기도 해요(peer 인증).

### 4.3 서버가 죽어도 파일은 남아요

![[네트워크_17-09_남은_파일.svg]]

TCP 포트는 프로그램이 끝나면 커널이 거둬 가요. 소켓 파일은 **아무도 안 지워요.** 그래서 서버들은 시작할 때 옛 파일을 지우고 문을 열어요.

**정확히 말하면** 지우기 전에 정말 죽었는지 봐야 해요. `connect`가 `Connection refused`면 듣는 프로그램이 없는 거예요. 살아 있는 서버의 파일을 지우면 새 손님만 못 들어오는 이상한 상태가 돼요.

### 4.4 `localhost`가 TCP가 아닐 수 있어요

```text
$ mysql -h localhost
Can't connect to local MySQL server through socket
'/var/run/mysqld/mysqld.sock' (2)
$ mysql -h 127.0.0.1
Can't connect to MySQL server on '127.0.0.1:3306' (111)
```

리눅스와 맥의 `mysql` 명령은 `localhost`를 **소켓 파일로 붙으라는 말**로 알아들어요. DB가 다른 컨테이너에 있으면 그 파일이 없으니 못 붙어요. 괄호 안의 2는 "그런 파일이 없음", 111은 "연결 거부"예요.

MySQL의 자바 드라이버(Connector/J)는 소켓 파일을 스스로 지원하지 않아서 `localhost`여도 TCP로 붙어요. 그래서 앱은 되는데 명령만 안 되는 일이 생겨요.

## 5. 내부 구조

| 종류 | 주소 | 특징 |
|---|---|---|
| 경로 | `/run/shop/shop.sock` | 파일이 생겨요. 경로는 107바이트까지 |
| 이름 없음 | 없음 | `socketpair`로 만든 한 쌍. 부모와 자식이 써요 |
| 추상(리눅스만) | 0바이트로 시작하는 이름 | 파일이 안 생기고 저절로 사라져요. **파일 권한도 없어요** |

| 방식 | 뜻 |
|---|---|
| `SOCK_STREAM` | TCP처럼 이어진 바이트. 대부분 이것을 써요 |
| `SOCK_DGRAM` | 메시지 단위. UDP와 달리 **안 잃어버리고 순서도 지켜요** |
| `SOCK_SEQPACKET` | 연결이 있고 메시지의 경계도 지켜요 |

> [!note]- 더 깊이: 열린 파일을 통째로 건네기
> Unix 소켓으로는 **열린 파일이나 소켓 자체를** 다른 프로세스에게 넘길 수 있어요(`SCM_RIGHTS`). 이미 연결된 손님을 새 버전의 서버에 넘겨주는 무중단 교체에 쓰여요. TCP로는 할 수 없어요.

## 6. 내부 동작 원리

1. 서버가 `bind`하면 커널이 그 경로에 **소켓 종류의 파일**을 만들어요. 내용은 언제나 0바이트예요.
2. 손님이 `connect`하면 커널이 경로를 따라가며 디렉터리와 파일의 권한을 봐요.
3. 통과하면 두 소켓을 **서로 바로 이어요.** 악수 패킷은 없어요.
4. `write`하면 커널이 데이터를 복사해 상대의 받는 줄에 넣고 깨워요. 줄이 차면 보내는 쪽이 기다려요.
5. 한쪽이 닫으면 상대의 `read`가 0을 돌려줘요. TIME_WAIT는 없어요.

## 7. 시각화

```mermaid
flowchart TB
    Q1{"상대가 다른 컴퓨터로<br>옮겨 갈 수 있나요?"}
    Q1 -->|네| T["TCP"]
    Q1 -->|아니요| Q2{"아무나 두드리면<br>안 되나요?"}
    Q2 -->|네| U["Unix 소켓"]
    Q2 -->|아니요| Q3{"왕복 몇 us가<br>중요한가요?"}
    Q3 -->|네| U
    Q3 -->|아니요| T
```

## 8. 실제 데이터 예시

Docker도 이 소켓으로 명령을 받아요. 그 위에서 오가는 것은 보통의 HTTP예요.

```text
$ ls -l /var/run/docker.sock
srw-rw---- 1 root docker 0 Dec 24 03:51 /var/run/docker.sock
$ curl -s --unix-socket /var/run/docker.sock http://localhost/version
{"Platform":{"Name":"Docker Engine - Community"},"Version":"29.10.1",…}
```

맨 앞의 `s`가 소켓이라는 뜻이에요. `docker` 그룹에 든 사람만 쓸 수 있어요.

**우리 서비스에서 얼마나 빨라질까요**: 요청 하나가 앞의 nginx와 한 번 오가면 7.4us가 줄어요. 응답 시간이 20ms면 **0.04%예요.** 속도 때문에 바꿀 까닭은 없어요. 요청 하나에 캐시를 200번 부르는 코드라면 1.5ms가 줄지만, 그때는 묶어서 부르는 쪽이 먼저예요.

## 9. 실제 코드 및 설정 예시

**코드: 자바(16부터).** 주소를 만드는 줄만 달라요.

```java
var address = UnixDomainSocketAddress.of("/run/shop/shop.sock");
var door = ServerSocketChannel.open(StandardProtocolFamily.UNIX).bind(address);
var guest = SocketChannel.open(address);          // 손님 쪽
```

`SocketChannel`에서만 돼요. 옛 `Socket`과 `ServerSocket`은 못 써요.

**설정: nginx가 뒤의 앱을 파일로 부르기.**

```nginx
proxy_pass http://unix:/run/shop/shop.sock:/;   # 경로를 콜론으로 감싸요
```

**설정: Tomcat이 파일로 받기.** 문서로만 확인한 예시예요. 포트 대신 적어요.

```xml
<Connector unixDomainSocketPath="/run/shop/shop.sock"
           unixDomainSocketPathPermissions="rw-rw----" />
```

**명령: 열린 Unix 소켓 보기.** `-x`가 Unix 소켓이에요. `-t`로는 안 보여요.

```bash
ss -xlp | grep shop
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 네트워크로는 아예 못 닿아요 | 다른 컴퓨터로 옮길 수 없어요 |
| 파일 권한으로 막아요 | 권한과 폴더를 맞춰야 해요 |
| 상대가 누군지 확실히 알아요 | 남은 파일을 치워야 해요 |
| 포트와 TIME_WAIT 걱정이 없어요 | `tcpdump`로 못 봐요 |

## 11. 관련 기술과 비교

| 기준 | TCP 루프백 | Unix 소켓 | 파이프 | 공유 메모리 |
|---|---|---|---|---|
| 방향 | 양쪽 | 양쪽 | 한쪽 | 양쪽 |
| 손님 여럿 | 돼요 | 돼요 | 어려워요 | 돼요(직접 맞춤) |
| 다른 컴퓨터로 | 주소만 바꿔요 | 안 돼요 | 안 돼요 | 안 돼요 |
| 막는 방법 | 방화벽, 비밀번호 | 파일 권한 | 부모와 자식 | 파일 권한 |
| 커널의 복사 | 두 번 | 두 번 | 두 번 | 없음 |

## 12. 실제 서비스 적용 사례

- **Docker와 containerd**: 관리 명령을 받는 문이에요. 쿠버네티스의 kubelet도 `/run/containerd/containerd.sock`으로 컨테이너를 띄워요.
- **PostgreSQL, MySQL, Redis**: 같은 서버 안의 관리 작업에 써요. PostgreSQL의 파일 이름은 `.s.PGSQL.5432`예요.
- **nginx와 PHP-FPM, Python 앱**: 한 서버에 함께 있을 때 흔한 구성이에요.
- **스프링 서비스**: 앱과 프록시가 서로 다른 컨테이너라 보통 TCP를 써요.

## 13. 장애 상황과 해결 방법

### 13.1 nginx가 502를 내고 로그에 `Permission denied`가 있어요

**상황**: 앱은 잘 떠 있는데 nginx를 거치면 모두 502예요. 로그는 `connect() to unix:/run/shop/shop.sock failed (13: Permission denied)`예요.

**원인**: 소켓 파일이 `srw-rw---- root root`인데 nginx는 `nginx` 사용자로 돌아요. 쓰기 권한이 없어요.

**확인**: `ls -l`로 파일의 주인과 권한을, `id nginx`로 그룹을 봐요. **위쪽 폴더의** 권한도 봐요. 하나라도 못 지나가면 같은 오류예요.

**임시 해결**: 파일의 그룹을 `nginx`로 바꿔요. 곧바로 200이 됐어요. **근본 해결**: 앱이 파일을 만들 때부터 두 프로그램이 함께 든 그룹과 `rw-rw----`로 만들게 해요. **재발 방지**: `777`로 열지 않아요. 그러면 이 소켓을 쓰는 까닭이 사라져요.

### 13.2 서버가 다시 안 켜져요: `Address already in use`

**상황**: 메모리 부족으로 강제 종료된 뒤 다시 켜려는데 주소를 이미 쓰고 있다고 나와요. `ss -tlnp`에는 아무것도 없어요.

**원인**: 소켓 파일이 남아 있어요. 포트가 아니라 **파일이** 이미 있다는 뜻이에요.

**확인**: `ss -xlp`에 그 경로를 듣는 프로그램이 없는데 파일은 있어요.

**임시 해결**: 듣는 프로그램이 없는지 확인하고 파일을 지워요. **근본 해결**: 시작할 때 `connect`해 보고, 거부되면 지우고 열게 해요. **재발 방지**: 재부팅하면 비워지는 `/run` 아래에 둬요.

### 13.3 컨테이너에 `docker.sock`을 넣어 뒀어요

**상황**: 빌드 도구가 필요하다고 해서 `/var/run/docker.sock`을 컨테이너에 연결했어요.

**원인**: 이 문으로 들어온 사람은 Docker에게 **무엇이든** 시킬 수 있어요. Docker는 관리자 권한으로 돌기 때문에, 그 컨테이너가 뚫리면 서버 전체가 뚫린 것과 같아요.

**확인**: 돌고 있는 컨테이너 가운데 이 파일을 연결한 것이 있는지 `docker inspect`의 `Mounts`에서 봐요.

**임시 해결**: 꼭 필요하지 않은 연결을 빼요. **근본 해결**: 이 문이 필요 없는 빌드 도구를 써요. **재발 방지**: 이 파일을 연결하는 배포를 검사에서 막아요. 읽기 전용(`:ro`)으로 연결해도 명령은 그대로 보낼 수 있어요.

## 14. 자주 하는 오해

- **"Unix 소켓이면 훨씬 빠르다."** 이 환경에서는 왕복 7us 차이였고, 바쁠 때는 차이가 없었어요.
- **"파일이니까 디스크에 쓴다."** 파일은 이름표일 뿐이에요. 데이터는 메모리로만 오가요.
- **"`localhost`는 언제나 `127.0.0.1`이다."** `mysql` 명령처럼 소켓 파일로 붙는 도구가 있어요. IPv6의 `::1`일 때도 있어요.
- **"컨테이너끼리는 못 쓴다."** 같은 호스트에서 소켓 파일이 든 폴더를 함께 연결하면 돼요.

## 15. 실습

**환경**: Docker. [[17-01_사용자_공간과_커널_공간|17-01 사용자 공간과 커널 공간]]의 상자를 써요.

**준비: 상자를 켜요.**

```bash
cd _examples/17-01 && . ./lib.sh && up
```

**빠르기: `unix`가 7us쯤 빨라요.** 컴퓨터가 바쁘면 차이가 없어져요. 둘째 명령은 CPU 하나에 묶어요.

```bash
box java /ex/17-09/Talk.java
box taskset -c 1 java /ex/17-09/Talk.java
```

**권한과 남은 파일: mina는 막히고, 강제로 끝낸 뒤에는 파일을 지워야 다시 열려요.**

```bash
box bash /ex/17-09/door.sh
```

**nginx의 502: 소켓 파일의 그룹을 바꾸면 200이 돼요.**

```bash
bash ../17-09/proxy.sh
```

**Redis로 견주기: 차이가 몇 퍼센트예요.**

```bash
bash ../17-09/redis.sh
```

**정리**: `down`

## 16. 핵심 요약

- 파일 경로가 주소인, 같은 컴퓨터 안에서만 쓰는 소켓이에요.
- 파일 권한으로 막고, 상대가 누군지 커널이 알려 줘요.
- 서버가 죽어도 파일이 남으니 시작할 때 치워요.

- 실무에서 특히: `docker.sock`을 컨테이너에 연결하는 것은 서버의 관리자 권한을 주는 거예요.
- 면접에서 특히: 속도와 함께 권한, 상대 확인을 말해요.
- 장애 분석에서 특히: 502에 13이면 권한, 2면 파일 없음, 111이면 듣는 프로그램이 없음이에요.

## 17. 이해도 검증

1. **(객관식)** Unix 소켓에 `connect`하려면 소켓 파일에 어떤 권한이 필요한가요?
   ① 읽기 ② 쓰기 ③ 실행 ④ 필요 없음
2. **(단답형)** 커널에게 상대의 사용자 번호를 물어보는 소켓 옵션의 이름은?
3. **(단답형)** `ss`에서 Unix 소켓을 보는 옵션은?
4. **(계산)** 요청 하나가 옆의 캐시를 30번 불러요. 왕복이 35us에서 28us로 줄면 요청 하나에 몇 us가 줄고, 응답 시간 10ms의 몇 %인가요?
5. **(계산)** 하루에 요청이 8,640만 개이고 하나마다 7us를 아끼면, 1초에 아끼는 시간은 평균 몇 ms인가요?
6. **(서술형)** TCP 루프백에 있는데 Unix 소켓에는 없는 것 세 가지를 적고, 왜 필요 없는지 쓰세요.
7. **(동작 원리)** 서버가 강제로 끝난 뒤 새 서버가 문을 못 여는 까닭은? TCP 포트와 무엇이 다른가요?
8. **(장애 분석)** 앱은 DB에 잘 붙는데 같은 컨테이너에서 `mysql -h localhost`는 `(2)` 오류예요. 왜 그런가요?
9. **(설계)** 한 Pod 안에 앱과 로그 수집기가 있어요. 둘 사이를 TCP와 Unix 소켓 가운데 무엇으로 잇고, 무엇을 정해야 하나요?

> [!success]- 정답과 해설
> 1. **필요한 권한**: 쓰기예요. 파일까지 가는 폴더들도 지나갈 수 있어야 해요.
> 2. **상대를 묻는 옵션**: `SO_PEERCRED`예요.
> 3. **`ss`의 옵션**: `-x`예요.
> 4. **줄어드는 시간**: 30 × 7us = 210us이고, 210 ÷ 10,000 = 2.1%예요.
> 5. **1초에 아끼는 시간**: 86,400,000 ÷ 86,400 = 초당 1,000개이고, × 7us = 7ms예요.
> 6. **없는 것 세 가지**: 확인 응답과 재전송, 순서 번호, 혼잡 제어예요. 커널이 메모리에서 바로 넘겨주니 잃어버리거나 뒤바뀌거나 회선이 막힐 일이 없어요.
> 7. **문을 못 여는 까닭**: `bind`는 파일을 새로 만들어야 하는데 옛 파일이 남아 있어요. 포트는 커널의 표에만 있어서 프로세스가 끝나면 함께 사라져요.
> 8. **명령만 안 되는 까닭**: `mysql` 명령은 `localhost`를 소켓 파일로 붙으라는 뜻으로 읽어요. DB가 다른 컨테이너라 파일이 없어요. JDBC는 TCP로 붙어요. `--protocol=TCP`나 실제 주소를 적어요.
> 9. **Pod 안의 두 컨테이너**: 둘 다 돼요. Pod 안은 네트워크를 함께 써서 `127.0.0.1`이 간단해요. 다른 컨테이너가 못 쓰게 하려면 두 컨테이너만 연결한 `emptyDir`에 소켓 파일을 둬요. 파일의 그룹과 권한, 남은 파일을 치우는 쪽, 누가 먼저 켜져도 되도록 다시 붙는 방법을 정해요.

## 18. 예상 기술 면접 질문

**Q1. 같은 서버 안의 통신에 TCP와 Unix 소켓 가운데 무엇을 쓰나요?**

- 답변: 상대가 앞으로도 같은 컴퓨터에 있고 접근을 막아야 하면 Unix 소켓이에요. 파일 권한으로 막고 상대의 사용자도 확인할 수 있어요. 나중에 나눠 놓을 수 있거나 컨테이너가 다르면 TCP가 편해요. 속도 차이는 대개 결정할 만큼 크지 않아요.
- 꼬리 질문: 왜 더 빠른가요? (TCP와 IP의 처리를 건너뛰고 상대의 받는 줄에 바로 넣어요.)

**Q2. `docker.sock`을 컨테이너에 연결하면 왜 위험한가요?**

- 답변: 그 소켓으로 Docker에게 무엇이든 시킬 수 있어요. Docker는 보통 관리자 권한으로 돌아서, 컨테이너 하나가 뚫리면 서버 전체로 번져요. 읽기 전용으로 연결해도 명령은 보낼 수 있어요.
- 꼬리 질문: 꼭 필요하면요? (필요한 요청만 통과시키는 중간 프록시를 두거나, 관리자 권한 없이 도는 Docker를 써요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 빠르기, 권한 오류, 남은 파일, nginx의 502, `mysql` 명령의 오류는 직접 봤어요. Tomcat의 설정과 PostgreSQL의 peer 인증, 추상 주소, `SCM_RIGHTS`는 문서로만 확인했어요.

- [unix(7)](https://man7.org/linux/man-pages/man7/unix.7.html): 주소의 종류, 쓰기 권한, `SO_PEERCRED`, `SCM_RIGHTS`
- [UnixDomainSocketAddress (Java SE 25)](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/UnixDomainSocketAddress.html): 자바 16부터
- [ServerSocketChannel (Java SE 25)](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/nio/channels/ServerSocketChannel.html): 닫아도 파일이 남음
- [Docker Engine security](https://docs.docker.com/engine/security/): Unix 소켓을 쓰는 까닭, 믿을 수 있는 사용자에게만
- [MySQL 9.7: Connection Transport Protocols](https://dev.mysql.com/doc/refman/9.7/en/transport-protocols.html): `localhost`는 소켓 파일
- [MySQL Connector/J: Connecting Using Unix Domain Sockets](https://dev.mysql.com/doc/connectors/en/connector-j-unix-socket.html): 스스로 지원하지 않음
- [PostgreSQL: Peer Authentication](https://www.postgresql.org/docs/current/auth-peer.html): 커널이 알려 준 사용자 이름으로 로그인
- [PostgreSQL: Connections and Authentication](https://www.postgresql.org/docs/current/runtime-config-connection.html): 소켓 파일의 이름과 쓰기 권한
- [Redis benchmark](https://redis.io/docs/latest/operate/oss_and_stack/management/optimization/benchmarks/): 루프백보다 약 50%
- [nginx: ngx_http_proxy_module](https://nginx.org/en/docs/http/ngx_http_proxy_module.html): `unix:` 주소
- [Tomcat 11: The HTTP Connector](https://tomcat.apache.org/tomcat-11.0-doc/config/http.html): `unixDomainSocketPath`
- [Kubernetes: Container Runtimes](https://kubernetes.io/docs/setup/production-environment/container-runtimes/): containerd의 소켓 경로
