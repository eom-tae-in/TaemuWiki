"""21-05 GraphQL과 SOAP. 값은 _examples/21-05(Spring Boot 4.2.1, Spring GraphQL, Spring WS, 왕복 100ms)에서 2026-12-24에 본 것이에요."""
from netfig import Net

f = Net("21-05", "대표", "화면 하나를 채우는 시간, 왕복 100ms", 0, "REST로는 사람, 대여 목록, 자전거를 차례로 물어 일곱 번 묻고 360ms가 걸려요. GraphQL로는 한 번 묻고 134ms예요")
f.bars(72, [("REST, 요청 7번", 360, "360ms", "shared"), ("GraphQL, 1번", 134, "134ms", "good")], 360, x=180, w=430)
f.done()

f = Net("21-05", "하나씩_모아서", "대여 20건의 자전거를 찾을 때, DB를 부른 수", 0, "대여마다 자전거를 하나씩 찾으면 22번, 번호를 모아 한꺼번에 찾으면 3번이에요")
f.bars(72, [("하나씩", 22, "22번", "bad"), ("모아서", 3, "3번", "good")], 22, x=130, w=470)
f.done()

f = Net("21-05", "깊이", "같은 물음을 겹칠수록", 0, "물음은 65, 106, 147글자로 조금씩 길어지는데 DB 호출은 8, 99, 1,450번으로 늘어요. 세 번 겹치면 8초가 걸려요")
f.grid(76, [("한 번", [("65글자", "main"), ("8번", "good"), ("0.28초", "good")]), ("두 번 겹침", [("106글자", "main"), ("99번", "shared"), ("0.6초", "shared")]), ("세 번 겹침", [("147글자", "main"), ("1,450번", "bad"), ("8초", "bad")])], heads=("물음", "DB 호출", "시간"), x=140, w=556)
f.done()

f = Net("21-05", "봉투", "SOAP 메시지", 250, "Envelope 안에 Header와 Body가 있어요. Header에는 서명이나 보안 정보가, Body에는 부탁이나 답이 들어가요")
f.panel(24, 62, 672, 172, "Envelope")
f.box(44, 94, 632, 48, "Header", "서명, 보안 토큰", tone="rest", size=15)
f.box(44, 150, 632, 70, "Body", "GetBikeRequest  id = 8", tone="main", size=15)
f.done()
