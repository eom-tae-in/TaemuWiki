"""18-04 Tomcat 커넥터의 구조. 값은 _examples/18-04 실습에서 2026-12-24에 본 것이에요(Spring Boot 4.2.1의 Tomcat 11, JDK 25)."""
from netfig import Net

f = Net("18-04", "대표", "연결은 하나가 받고, 하나가 지켜보고, 여럿이 처리해요", 214, "Acceptor 스레드 하나가 연결을 받고, Poller 스레드 하나가 말하기를 기다리고, 작업 스레드 10개에서 200개가 요청을 처리해요")
f.box(24, 86, 190, 96, "Acceptor", sub="연결을 받음, 1개", tone="rest", size=18); f.arrow(218, 134, 258, 134, "", tone="plain" if False else "rest")
f.box(262, 86, 190, 96, "Poller", sub="말하기를 기다림, 1개", tone="shared", size=18); f.arrow(456, 134, 496, 134, "", tone="shared")
f.box(500, 86, 196, 96, "작업 스레드", sub="요청을 처리, 10~200개", tone="main", size=18)
f.done()

f = Net("18-04", "기다리는_곳", "손님 50명이 멈춰 있을 때 붙잡힌 스레드", 0, "답을 받고 쉬는 손님과 헤더를 쓰다 만 손님은 스레드를 0개 붙잡고, 본문을 쓰다 만 손님과 답을 안 읽는 손님은 50개를 붙잡아요")
f.bars(72, [("답을 받고 쉼", 0.4, "0개", "good"), ("헤더를 쓰다 맒", 0.4, "0개", "good"), ("본문을 쓰다 맒", 50, "50개", "bad"), ("답을 안 읽음", 50, "50개", "bad")], 50, x=150, w=440)
f.done()

f = Net("18-04", "한_요청", "GET /bikes/123의 시스템 콜", 0, "Acceptor가 accept, Poller가 epoll_ctl로 등록하고 epoll_wait로 알림을 받아 등록을 지우고, exec-2가 read와 write를 해요")
f.match(70, [("Acceptor", "accept(12) = [[16]]", "새 소켓 16번", "rest"), ("Poller", "epoll_ctl([[ADD]], 16)", "지켜보기 시작", "shared"), ("Poller", "epoll_wait() = [[1]]", "말했음", "shared"), ("Poller", "epoll_ctl([[DEL]], 16)", "작업 스레드에 넘김", "shared"), ("exec-2", 'read(16, "[[GET /bikes/123]]…")', "86바이트", "main"), ("exec-2", 'write(16, "[[HTTP/1.1 200]]…")', "134바이트", "main")], ("스레드", "시스템 콜", "뜻"), (104, 340, 180), mono=True)
f.done()

f = Net("18-04", "겹", "Controller에 닿기까지 지나는 겹", 330, "커넥터가 바이트를 HTTP로 바꾸고, 컨테이너가 앱을 고르고, 필터를 지나 DispatcherServlet이 Controller를 불러요")
f.panel(24, 64, 672, 240, "커넥터: 바이트를 HTTP로", "rest"); f.panel(110, 104, 570, 186, "컨테이너: 어느 앱인지", "shared"); f.panel(210, 144, 454, 132, "필터: 모든 요청이 지남", "plan")
f.panel(320, 184, 328, 78, "DispatcherServlet", "main"); f.box(500, 200, 132, 46, "Controller", tone="good", size=16)
f.done()
