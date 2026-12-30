---
id: "19-07"
title: "WebRTC"
part: "19 실시간 통신"
status: 초안
verified: 2026-12-24
lab: "Docker 29.10, 크롬 161 둘, coturn 4.9, Spring Boot 4.2.1(시그널링), JDK 25"
tags: [network]
aliases: [WebRTC, RTCPeerConnection, 시그널링, signaling, SDP, offer, answer, SFU, 데이터 채널, data channel, 화상 통화, P2P]
---

# 19-07. WebRTC

**화상 통화의 영상은 서버를 지나가나요?**

> **한 문장 답**: 되도록 **안 지나가요.** 서버는 두 브라우저를 소개만 하고, 영상은 둘이 직접 주고받아요.

![[네트워크_19-07_대표.svg]]

**기억할 세 줄**

1. 소개(시그널링)는 **우리가 만들어야** 해요. 규격은 방법을 정하지 않았어요.
2. 직접 닿지 못하는 두 사람을 위해 중계 서버(TURN)를 준비해요.
3. 여러 명이면 서버가 영상을 받아 나눠 주는 방식(SFU)을 써요.

## 0. 학습 정보

- **목표**
  - 두 브라우저가 이어지는 차례를 설명하고 시그널링 서버를 만들어요.
  - 중계 서버가 왜 필요하고 얼마나 드는지 계산해요.
  - WebRTC와 WebSocket 가운데 무엇을 쓸지 정해요.
- **선행 지식**: [[07-06_NAT_Traversal|07-06 NAT Traversal]], [[10-04_실시간_미디어와_RTP|10-04 실시간 미디어와 RTP]], [[19-03_WebSocket_핸드셰이크와_프레임|19-03 WebSocket 핸드셰이크와 프레임]]
- **난이도**: 어려움
- **관련 장**: [[13-02_암호_기술_기초|13-02 암호 기술 기초]], [[19-12_실시간_서비스_사례|19-12 실시간 서비스 사례]], [[01-03_클라이언트와_서버_그리고_P2P|01-03 클라이언트와 서버 그리고 P2P]]

| 주제 | CS | 백엔드 | 인프라 | 면접 | 장애 |
|---|:-:|:-:|:-:|:-:|:-:|
| 시그널링 | 2 | 4 | 2 | 3 | 3 |
| STUN과 TURN 운영 | 3 | 3 | 4 | 3 | 4 |
| 데이터 채널과 SFU | 3 | 2 | 3 | 2 | 2 |

## 1. 한 문장 정의

- **WebRTC(Web Real-Time Communication)는** 브라우저끼리 소리, 화면, 글을 직접 주고받게 하는 기술의 묶음이에요.
- **시그널링(signaling)은** 두 사람이 이어지기 전에 서로의 정보를 주고받는 소개예요.
- **SFU(Selective Forwarding Unit)는** 참가자의 영상을 받아 다른 참가자에게 나눠 주는 서버예요.

## 2. 쉽게 이해하기

> [!tip] 비유: 소개팅
> 친구가 둘의 연락처를 전해 줘요. 둘이 연락이 닿으면 친구는 빠져요. 친구에게 매번 말을 전해 달라고 하면 친구가 힘들고 말도 늦어요.

**비유와 다른 점**은 연락처를 받아도 못 만날 수 있다는 거예요. 공유기와 방화벽이 가로막으면 중간에서 전해 줄 사람이 다시 필요해요.

## 3. 등장 배경

예전의 화상 통화는 플러그인을 설치해야 했고, 회사마다 방식이 달랐어요. 브라우저에 공통 기능을 넣으려고 W3C가 자바스크립트 API를, IETF가 프로토콜을 정했어요.

영상을 서버로 돌리지 않는 까닭은 둘이에요. 가까운 두 사람이 먼 서버를 거치면 **늦고**, 서버의 **대역폭 값이** 커요.

## 4. 핵심 개념

### 4.1 소개는 서버로, 대화는 직접

![[네트워크_19-07_소개.svg]]

소개서는 **SDP**라는 글이에요. 쓸 수 있는 압축 방식, 암호의 지문이 적혀 있어요. 거는 쪽의 것이 offer, 받는 쪽의 것이 answer예요.

주소는 찾는 대로 하나씩 보내요(trickle ICE). 다 찾을 때까지 기다리면 그만큼 늦게 이어져요.

**정확히 말하면** 전해 주는 방법은 무엇이든 돼요. 실습에서는 [[19-03_WebSocket_핸드셰이크와_프레임|19-03 WebSocket 핸드셰이크와 프레임]]의 채팅 앱을 고치지 않고 그대로 썼어요. 이어진 뒤에 그 서버를 꺼도 대화는 계속됐어요.

### 4.2 직접 닿지 못하면 중계가 필요해요

![[네트워크_19-07_길.svg]]

STUN은 "밖에서 보이는 내 주소"를 알려 줄 뿐이에요. 그 주소로도 안 닿으면 포기해요. TURN은 데이터를 **대신 전해 줘요.** 설정은 `iceServers: [{ urls: 'stun:…' }]`를 `iceServers: [{ urls: 'turn:…' }]`로 바꾸고 이름과 비밀번호를 더하면 돼요.

주소를 찾고 고르는 자세한 방법은 [[07-06_NAT_Traversal|07-06 NAT Traversal]]에 있어요.

회사 망처럼 밖으로 나가는 UDP를 막는 곳이 있어요. TURN을 TCP와 443번의 TLS로도 열어 두면 이런 곳에서도 이어져요.

### 4.3 중계는 대역폭이 값이에요

![[네트워크_19-07_중계의_값.svg]]

중계 서버는 받은 만큼 다시 보내요. 그래서 한 사람이 올리는 양의 두 배가 서버의 회선을 지나가요. 직접 이어지면 서버는 소개할 때만 일해요.

### 4.4 한 통로에 화면도 글도 실어요

![[네트워크_19-07_한_통로.svg]]

화면과 소리는 늦은 것을 버리는 SRTP로 가요([[10-04_실시간_미디어와_RTP|10-04 실시간 미디어와 RTP]]). 글과 파일은 **데이터 채널**(data channel)로 가요. 게임처럼 늦으면 쓸모없는 값은 순서와 재전송을 끌 수도 있어요.

암호는 끌 수 없어요. 규격이 암호화하지 않은 전송을 금지해요.

### 4.5 여러 명이면 서버가 나눠 줘요

![[네트워크_19-07_여럿.svg]]

집의 인터넷은 대개 올리는 쪽이 좁아요. 사람이 늘 때마다 같은 화면을 한 번씩 더 압축하고 올리면 노트북도 회선도 못 버텨요.

SFU는 화면을 풀어 보지 않고 **전달만** 해요. 그래서 합쳐서 하나로 만드는 서버(MCU)보다 CPU가 훨씬 적게 들어요.

## 5. 내부 구조

서비스를 만들 때 필요한 서버들이에요.

| 서버 | 하는 일 | 규모를 정하는 것 |
|---|---|---|
| 시그널링 | 방, 로그인, 소개서 전달. **우리 백엔드의 몫**이에요 | 동시 연결 수 |
| STUN | 밖에서 보이는 주소를 알려 줘요 | 거의 안 들어요 |
| TURN | 직접 안 되는 통화를 중계해요 | 대역폭 |
| SFU | 여러 명의 화면을 나눠 줘요 | 대역폭과 참가자 수 |

> [!note]- 더 깊이: 시그널링 서버를 믿어야 하는 까닭
> 소개서에는 암호에 쓸 인증서의 **지문**(fingerprint)이 있어요. 브라우저는 상대의 인증서가 이 지문과 같은지 확인해요.
>
> 그런데 지문을 전해 준 것이 시그널링 서버예요. 이 서버가 나쁜 마음을 먹고 지문을 바꾸면 가운데서 들을 수 있어요. 그래서 시그널링은 `wss`로 하고, 방에 들어올 자격을 꼭 확인해요.

> [!note]- 더 깊이: 주소가 `….local`로 보이는 까닭
> 크롬은 집 안의 사설 주소를 웹사이트에 알려 주지 않으려고 임의의 이름으로 바꿔 보내요. 같은 망의 기기는 mDNS로 그 이름을 풀어요. 실습의 `host` 주소가 모두 이 모양이었어요. 카메라나 마이크를 허락한 화면에는 진짜 주소가 보여요.

## 6. 내부 동작 원리

mina가 jun에게 전화를 거는 동안의 일이에요.

1. mina의 브라우저가 화면을 붙이고 offer를 만들어 시그널링 서버로 보내요.
2. jun이 offer를 받아 answer로 답해요.
3. 그 사이 둘 다 STUN과 TURN에 물어 자기 주소들을 모으고, 하나씩 상대에게 보내요.
4. 주소를 짝지어 "닿나요?"를 보내 보고, 답이 온 짝 가운데 순위가 높은 것을 골라요.
5. 그 길로 DTLS를 맺어 열쇠를 나누고, 소개서의 지문과 견줘요.
6. 화면은 SRTP로, 글은 데이터 채널로 흘러요.

길이 정해진 뒤에도 "닿나요?"는 계속 보내요. 와이파이에서 LTE로 바뀌면 주소를 다시 모아 길을 새로 골라야 해요(ICE restart).

## 7. 시각화

```mermaid
flowchart TB
    s["시그널링: offer, answer, 주소"] --> t{"둘이 직접 닿나요?"}
    t -->|"예"| d["직접 이어요"]
    t -->|"아니요"| u{"TURN이 있나요?"}
    u -->|"예"| r["중계로 이어요"]
    u -->|"아니요"| f["실패"]
    d --> e["DTLS로 암호 맺기"]
    r --> e
    e --> m["화면과 소리, 글"]
```

## 8. 실제 데이터 예시

글 통로만 있는 소개서(SDP)의 핵심 줄이에요. 크롬이 만든 것에서 골랐어요.

```text
m=application 9 UDP/DTLS/SCTP webrtc-datachannel   글 통로 하나
a=ice-ufrag:Ihn+                                   길을 확인할 때 쓸 이름
a=ice-pwd:Jqo7vkCsYA206lsfHhoxRSmx                 길을 확인할 때 쓸 비밀번호
a=fingerprint:sha-256 48:2F:30:82:30:6E:…          내 인증서의 지문
a=setup:actpass                                    DTLS는 어느 쪽이 시작해도 돼요
```

글 통로만 있으면 소개서가 527글자, 화면을 더하면 압축 방식의 목록이 붙어 4,741글자였어요. 톰캣의 WebSocket은 글을 8,192바이트까지만 받아요([[19-03_WebSocket_핸드셰이크와_프레임|19-03 WebSocket 핸드셰이크와 프레임]]). 소리까지 더하면 넘을 수 있으니 한도를 늘려 둬요.

**계산(중계의 값)**: 한 사람이 1.5Mbps로 올리는 둘의 통화가 1,000쌍이고, 그 가운데 20%가 중계를 쓴다고 **가정해요.**

- 중계하는 통화: 1,000 × 0.2 = 200쌍
- 서버가 내보내는 양: 200 × 2명 × 1.5Mbps = **600Mbps**
- 한 시간이면: 600 × 3,600 ÷ 8 = 270,000MB, 곧 270GB

클라우드는 밖으로 나가는 바이트에 값을 매겨요. 중계의 비율은 손님의 망에 따라 크게 달라지니 직접 재서 넣어요.

**계산(여섯 명의 회의)**: 서로 직접 이으면 한 사람이 5 × 1.5 = 7.5Mbps를 올려요. SFU를 쓰면 1.5Mbps만 올리고, 서버가 6 × 5 × 1.5 = 45Mbps를 내보내요.

## 9. 실제 코드 및 설정 예시

**코드: 전화를 거는 쪽.** `signal`은 상대에게 글을 전해 주는 WebSocket이에요.

```javascript
const pc = new RTCPeerConnection({ iceServers });     // 서버에서 받은 목록
pc.onicecandidate = e => {
  if (e.candidate) signal.send(JSON.stringify({ candidate: e.candidate }));
};
pc.onconnectionstatechange = () => show(pc.connectionState);
const line = pc.createDataChannel('chat');
line.onmessage = e => show(e.data);

await pc.setLocalDescription();                       // offer를 만들어 정해요
signal.send(JSON.stringify({ offer: pc.localDescription }));
```

**코드: 받는 쪽.** 주소가 offer보다 먼저 올 수 있어요. 실습의 `call.js`는 그런 주소를 잠시 모아 둬요.

```javascript
pc.ondatachannel = e => { e.channel.onmessage = m => show(m.data); };
signal.onmessage = async e => {
  const { offer, candidate } = JSON.parse(e.data);
  if (offer) {
    await pc.setRemoteDescription(offer);
    await pc.setLocalDescription();                   // answer
    signal.send(JSON.stringify({ answer: pc.localDescription }));
  }
  if (candidate) await pc.addIceCandidate(candidate);
};
```

**코드: 잠깐만 통하는 TURN 비밀번호.** 백엔드가 로그인한 사람에게만 내줘요. 비밀번호를 화면에 박아 두면 남이 가져다 써요.

```java
static String[] issue(String user, long seconds, String secret)
        throws Exception {
    long until = System.currentTimeMillis() / 1000 + seconds;
    String name = until + ":" + user;                 // 만료 시각:이름
    Mac mac = Mac.getInstance("HmacSHA1");
    mac.init(new SecretKeySpec(secret.getBytes(), "HmacSHA1"));
    byte[] sign = mac.doFinal(name.getBytes());
    return new String[] { name, Base64.getEncoder().encodeToString(sign) };
}
```

**설정: coturn.** `static-auth-secret`은 위의 `secret`과 같아야 해요. 사설 주소로는 중계하지 않게 막아요.

```ini
use-auth-secret
static-auth-secret=바꿀-값-아주-긴-비밀
realm=example.com
external-ip=203.0.113.50
min-port=49152
max-port=65535
denied-peer-ip=10.0.0.0-10.255.255.255
denied-peer-ip=172.16.0.0-172.31.255.255
denied-peer-ip=192.168.0.0-192.168.255.255
```

## 10. 장점과 단점

| 장점 | 단점 |
|---|---|
| 가까운 두 사람은 아주 빠르게 이어져요 | 이어지기까지의 단계가 많아 실패할 곳도 많아요 |
| 직접 이어지면 서버의 대역폭이 거의 안 들어요 | TURN과 SFU를 따로 운영해야 해요 |
| 늘 암호화돼요 | 서버가 통화를 못 보니 문제를 손님 쪽 통계로 찾아야 해요 |

## 11. 관련 기술과 비교

| | WebRTC | WebSocket | HLS |
|---|---|---|---|
| 길 | 브라우저끼리, 또는 SFU | 브라우저와 서버 | CDN에서 내려받기 |
| 바탕 | 주로 UDP | TCP | HTTP |
| 늦은 데이터 | 버릴 수 있어요 | 모두 차례로 와요 | 버퍼로 가려요 |
| 지연 | 1초 아래 | 1초 아래 | 몇 초에서 수십 초 |
| 어울리는 곳 | 통화, 원격 조종 | 채팅, 알림 | 수만 명이 보는 방송 |

채팅만 필요하면 WebSocket이 나아요. 글은 어차피 저장해야 하니 서버를 거치는 것이 손해가 아니에요.

## 12. 실제 서비스 적용 사례

- **화상 회의**: 둘이면 직접, 셋부터는 SFU로 나눠요. 처음부터 SFU만 쓰는 곳도 많아요. 녹화와 품질 관리가 쉬워요.
- **상담 통화**: 우리 가게라면 채팅용 WebSocket으로 시그널링을 하고, SFU와 TURN은 이미 만들어진 것을 써요.
- **파일 보내기**: 데이터 채널로 두 기기 사이에 바로 보내요. 둘 다 화면을 켜 둔 동안만 돼요.

## 13. 장애 상황과 해결 방법

### 13.1 사무실에서는 되는데 밖의 손님과는 연결이 안 돼요

**상황**: 개발자끼리는 늘 되고, 손님 몇 명은 "연결 중"이 15초쯤 이어지다 실패해요.

**원인**: 직접 닿지 못하는 망인데 TURN이 없거나 비밀번호가 만료됐어요.

**확인**: 크롬의 `chrome://webrtc-internals`에서 `relay` 주소가 있는지 봐요. 없으면 TURN에 못 닿은 거예요. `iceTransportPolicy: 'relay'`로 바꿔 **중계만으로** 이어지는지 시험해요.

**임시 해결**: TURN을 켜고 새 비밀번호를 내줘요. **근본 해결**: 443번의 TLS로도 열어요. **재발 방지**: 중계만 쓰는 통화를 주기적으로 자동 시험해요.

### 13.2 연결은 됐는데 가끔 소개가 엇갈려요

**상황**: 둘이 동시에 서로에게 걸면 둘 다 이어지지 않아요. 콘솔에 상태가 맞지 않는다는 오류가 나요.

**원인**: 둘 다 offer를 보낸 상태에서 상대의 offer를 받았어요.

**확인**: 시그널링 기록에 1초 안의 offer가 둘이에요.

**임시 해결**: 둘 가운데 하나가 다시 걸어요. **근본 해결**: 한쪽을 미리 "양보하는 쪽"으로 정해 자기 offer를 거둬요. MDN이 perfect negotiation이라는 이름으로 소개해요. **재발 방지**: 동시에 거는 경우를 시험에 넣어요.

### 13.3 TURN 서버의 요금이 갑자기 열 배가 됐어요

**상황**: 통화 수는 그대로인데 나가는 바이트만 늘었어요.

**원인**: 화면 코드에 박힌 비밀번호를 누군가 꺼내 자기 서비스에 쓰고 있어요.

**확인**: TURN의 기록에서 이름별 사용량을 봐요. 우리 손님의 수보다 연결이 많아요.

**임시 해결**: 비밀번호를 바꿔요. **근본 해결**: 로그인한 사람에게 몇 분만 통하는 비밀번호를 내줘요. **재발 방지**: 이름별 연결 수와 대역폭에 한도를 걸고 요금 알림을 켜요.

## 14. 자주 하는 오해

- **"WebRTC는 서버가 필요 없다."** 시그널링은 꼭 필요하고, 실제 서비스에는 TURN도 있어야 해요.
- **"STUN이 있으면 다 이어진다."** STUN은 주소를 알려 줄 뿐이에요. 실습에서도 닿지 않는 두 망은 STUN만으로 실패했어요.
- **"P2P라서 서버보다 늘 빠르다."** 두 사람이 멀거나 집의 회선이 좁으면 좋은 망에 있는 SFU가 더 안정적일 수 있어요.
- **"상대에게 내 IP가 안 보인다."** 직접 이어지면 보여요. 가려야 하면 중계만 써요.
- **"SFU를 쓰면 서버도 내용을 못 본다."** 암호는 브라우저와 SFU 사이에 맺어요. 서버도 못 보게 하려면 앱이 한 겹 더 잠가야 해요.

## 15. 실습

**환경**: Docker. mina와 jun은 같은 망, boss는 다른 망에 있어요. 가운데 서버만 두 망에 모두 붙어 있어요.

**준비: 시그널링 앱을 만들고 다섯 상자를 켜요.**

```bash
cd _examples/19-07
docker run --rm -v "$PWD/../19-03/chat:/w" -w /w \
  maven:3.9-eclipse-temurin-25 mvn -q package
. ./lib.sh && up
```

**직접 잇기: 고른 길이 `host`나 `srflx`이고, 주소를 다 모으기 전에 이어져요.**

```bash
meet jun stun
```

**시그널링 서버를 꺼 보기: "끊김"이 나온 뒤에도 글이 계속 와요.**

```bash
meet jun stun 10 & sleep 6; docker exec mid pkill -9 -x java; wait
docker restart -t 0 mid turn; up
```

**닿지 않는 망: STUN만으로는 15초쯤 뒤에 `failed`, TURN을 쓰면 `relay`로 이어져요.**

```bash
meet boss stun 20
meet boss turn
```

**중계의 값: 직접은 수십 킬로바이트, 중계는 수 메가바이트가 서버를 지나가요.**

```bash
through meet jun stun video 12
through meet boss turn video 12
```

**잠깐만 통하는 비밀번호: 만료되지 않은 것은 되고, 5초 전에 만료된 것은 거절돼요.**

```bash
ask 60
ask -5
```

**정리**: `down`

## 16. 핵심 요약

- 서버는 소개서와 주소를 전해 주고, 화면은 두 브라우저가 직접 주고받아요.
- 직접 닿지 못하면 TURN이 중계하고, 그 값은 대역폭이에요.
- 화면과 소리는 SRTP, 글은 데이터 채널로 가고 모두 암호화돼요.
- 여러 명이면 SFU가 받아서 나눠 줘요.

- 실무에서 특히: TURN의 비밀번호는 로그인한 사람에게 짧게만 내줘요.
- 면접에서 특히: 시그널링, STUN, TURN, SFU의 할 일을 한 줄씩 나눠 말해요.
- 장애 분석에서 특히: 중계만 쓰게 해서 TURN이 살아 있는지부터 확인해요.

## 17. 이해도 검증

1. **(객관식)** 규격이 방법을 정하지 않은 것은?
   ① 화면의 암호화 ② 시그널링 메시지를 전하는 방법 ③ 길을 고르는 절차 ④ 데이터 채널의 바탕
2. **(단답형)** 거는 쪽이 보내는 소개서를 무엇이라고 하나요?
3. **(단답형)** 여러 명의 화면을 풀지 않고 나눠 주는 서버는?
4. **(계산)** 네 명이 서로 직접 이으면 연결은 모두 몇 개인가요?
5. **(계산)** 한 사람이 2Mbps를 올리는 1대1 통화 50쌍을 모두 중계하면 서버가 내보내는 양은?
6. **(서술형)** 통화 중에 시그널링 서버가 꺼져도 화면이 계속 나오는 까닭은?
7. **(동작 원리)** 상대가 진짜 그 사람인지, 암호의 어느 값으로 확인하나요? 그 값은 누가 전해 주나요?
8. **(장애 분석)** 특정 회사의 손님만 모두 실패해요. TURN은 UDP 3478번으로 열려 있어요. 무엇을 의심하나요?
9. **(설계)** 상담원 한 명과 손님 한 명의 화상 상담을 만들어요. 필요한 서버와 그 까닭을 적어요.

> [!success]- 정답과 해설
> 1. **정하지 않은 것**: 시그널링 메시지를 전하는 방법이에요. WebSocket이든 HTTP든 돼요.
> 2. **거는 쪽의 소개서**: offer예요.
> 3. **나눠 주는 서버**: SFU예요.
> 4. **네 명의 연결**: 4 × 3 ÷ 2 = 6개예요.
> 5. **중계의 양**: 50 × 2명 × 2Mbps = 200Mbps예요.
> 6. **계속 나오는 까닭**: 화면은 둘 사이의 길로 가요. 시그널링 서버는 소개할 때와 길을 다시 고를 때만 필요해요.
> 7. **확인하는 값**: 소개서에 적힌 인증서의 지문이에요. 시그널링 서버가 전해 주니 그 서버를 믿을 수 있어야 해요.
> 8. **회사 손님만 실패**: 회사가 밖으로 나가는 UDP를 막는 것을 의심해요. 443번의 TLS로 TURN을 열어요.
> 9. **화상 상담의 서버**: 시그널링(방과 로그인), STUN(주소), TURN(직접 안 되는 손님)이 필요해요. 둘뿐이라 SFU는 없어도 되지만, 녹화가 필요하면 SFU를 둬요.

## 18. 예상 기술 면접 질문

**Q1. WebRTC로 두 브라우저가 연결되는 과정을 설명해 주세요.**

- 답변: 먼저 시그널링 서버로 offer와 answer를 주고받아 쓸 수 있는 압축 방식과 인증서 지문을 알려요. 동시에 STUN과 TURN으로 자기 주소들을 모아 교환해요. 주소의 짝을 시험해 닿는 길을 고르고, 그 위에서 DTLS로 열쇠를 나눈 뒤 화면은 SRTP로, 글은 데이터 채널로 보내요.
- 꼬리 질문: 백엔드 개발자가 만드는 부분은요? (시그널링 서버와 TURN의 임시 비밀번호를 내주는 API예요.)

**Q2. 채팅도 WebRTC의 데이터 채널로 하면 서버가 필요 없지 않나요?**

- 답변: 상대가 꺼져 있으면 보낼 수 없고, 기록이 남지 않고, 여러 기기에서 볼 수도 없어요. 채팅은 저장이 필요하니 WebSocket으로 서버를 거치는 편이 맞아요.
- 꼬리 질문: 데이터 채널이 어울리는 곳은요? (통화 중의 커서 위치처럼 금방 쓸모없어지는 값이나, 두 기기 사이의 큰 파일이에요.)

## 19. 참고 자료

2026-12-24에 확인했어요. 두 크롬의 연결, 중계, 바이트 수, 임시 비밀번호는 직접 봤어요. 진짜 공유기와 통신사 망, 카메라, SFU, 443번의 TLS로 여는 TURN은 해 보지 않았어요. 화면은 그림판을 움직여 만든 640×360 영상이에요.

- [RFC 8825: Overview: Real-Time Protocols for Browser-Based Applications](https://datatracker.ietf.org/doc/html/rfc8825): 전체 구조와 시그널링의 뜻
- [RFC 8827: WebRTC Security Architecture](https://datatracker.ietf.org/doc/html/rfc8827): 암호화가 필수인 점, 지문의 확인
- [RFC 8831: WebRTC Data Channels](https://datatracker.ietf.org/doc/html/rfc8831): 순서와 재전송을 고르는 데이터 채널
- [RFC 9429: JavaScript Session Establishment Protocol](https://datatracker.ietf.org/doc/html/rfc9429): offer와 answer의 규칙(2024년에 RFC 8829를 대체)
- [WebRTC: Real-Time Communication in Browsers (W3C)](https://www.w3.org/TR/webrtc/): `RTCPeerConnection`, `iceTransportPolicy`
- [Introduction to WebRTC protocols (MDN)](https://developer.mozilla.org/en-US/docs/Web/API/WebRTC_API/Protocols): SFU와 여러 명의 통화
- [Perfect negotiation (MDN)](https://developer.mozilla.org/en-US/docs/Web/API/WebRTC_API/Perfect_negotiation): 동시에 걸 때 한쪽이 양보하는 방법
- [coturn](https://github.com/coturn/coturn): `use-auth-secret`, `denied-peer-ip`
