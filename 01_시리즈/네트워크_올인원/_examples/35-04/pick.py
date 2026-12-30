"""상황을 읽고 통신 방식을 골라요. 고른 뒤에 까닭과 볼 장이 나와요.

  python3 pick.py            열두 상황을 섞어서
  python3 pick.py 4          네 상황만
"""
import random
import sys

# (상황, [고를 것 셋. 맨 앞이 답], 까닭, 볼 장)
CASES = [
    ("버스 앱이 정류장 화면을 열어 둔 동안 도착 시간을 계속 고쳐 보여 줘요. 앱이 서버에 보낼 것은 없어요.",
     ["SSE", "WebSocket", "5초마다 폴링"], "서버만 말하면 되니 SSE로 충분해요. HTTP 그대로라 프록시와 인증이 쉽고, 끊기면 브라우저가 다시 이어요.", "19-02"),
    ("두 사람이 같은 문서를 함께 고쳐요. 글자마다 양쪽에서 쉴 새 없이 오가요.",
     ["WebSocket", "SSE", "롱 폴링"], "양쪽이 모두 자주 말해요. 요청마다 헤더를 붙이는 방식은 낭비가 커요.", "19-03"),
    ("대여가 끝나면 마일리지를 쌓아야 해요. 몇 초 늦어도 되지만 빠지면 안 돼요.",
     ["메시지 큐", "REST로 바로 부르기", "WebSocket"], "마일리지 서비스가 꺼져 있어도 쌓여 있다가 처리돼요. 두 번 올 수 있으니 받는 쪽이 같은 일인지 알아봐야 해요.", "21-07"),
    ("결제하기를 누르면 됐는지 안 됐는지를 그 화면에서 바로 말해 줘야 해요.",
     ["REST로 부르고 기다리기", "메시지 큐에 넣고 바로 '완료'라고 하기", "푸시"], "답이 화면에 필요해요. 큐에 넣은 것은 '맡았다'이지 '됐다'가 아니에요. 답이 안 올 때를 위해 멱등 키를 붙여요.", "22-02"),
    ("앱을 닫아 둔 사용자에게 반납 시간이 다 됐다고 알려야 해요.",
     ["푸시(FCM, APNs)", "WebSocket", "SSE"], "앱이 닫히면 우리의 연결도 없어요. 운영체제가 들고 있는 연결 하나를 빌리는 것이 푸시예요.", "19-08"),
    ("영상 통화예요. 소리가 0.3초만 늦어도 말이 겹쳐요.",
     ["WebRTC(UDP)", "WebSocket(TCP)", "HTTP로 0.1초씩 보내기"], "늦게 온 소리는 쓸 데가 없어요. TCP는 잃은 조각을 다시 받을 때까지 뒤의 소리도 붙잡아요.", "10-04"),
    ("우리 서비스 스무 개가 서로 초당 수천 번 불러요. 모두 우리가 만들어요.",
     ["gRPC", "GraphQL", "Webhook"], "계약을 파일로 함께 쓰고, 연결 하나에 여럿을 섞고, 글자보다 작게 담아요. L4로 나누면 한 대에 쏠리는 것만 조심해요.", "21-03"),
    ("처음 보는 회사들이 우리 API를 써요. 어떤 언어로 만들지 몰라요.",
     ["REST와 JSON", "gRPC", "우리만의 이진 형식"], "브라우저와 curl로도 되고, 눈으로 볼 수 있고, 어느 언어에나 도구가 있어요.", "21-02"),
    ("결제사가 '승인이 취소됐어요'를 우리에게 알려 줘야 해요. 언제 생길지 몰라요.",
     ["Webhook", "1분마다 결제사에 묻기", "WebSocket"], "일이 생긴 쪽이 우리 주소로 불러 줘요. 서명을 확인하고, 두 번 와도 한 번만 처리하고, 못 받은 때를 위해 가끔 물어보기도 해요.", "21-06"),
    ("은행 화면이에요. 직원이 '이 사람을 지금 당장 내보내기'를 누르면 바로 끊겨야 해요.",
     ["서버가 기억하는 세션", "하루짜리 JWT", "API Key"], "서버의 한 줄을 지우면 다음 요청부터 막혀요. 만료까지 살아 있는 JWT는 따로 막는 목록이 있어야 해요.", "15-09"),
    ("사내 서비스끼리 서로가 진짜인지 확인해야 해요. 사람은 끼지 않아요.",
     ["mTLS", "아이디와 비밀번호", "쿠키 세션"], "두 쪽이 인증서로 서로를 확인해요. 인증서를 자동으로 바꿔 주는 장치가 함께 있어야 해요.", "13-10"),
    ("지하철에서 쓰는 앱이에요. 와이파이와 5G를 오가고 패킷을 자주 잃어요.",
     ["HTTP/3", "HTTP/1.1", "HTTP/2"], "잃은 조각이 든 응답만 늦고, 주소가 바뀌어도 연결 이름으로 이어 가요. UDP가 막힌 곳을 위해 HTTP/2도 함께 켜 둬요.", "12-12"),
]
MARKS = "가나다"


def main(count):
    right, missed = 0, []
    for n, (scene, options, why, chapter) in enumerate(random.sample(CASES, count), 1):
        shown = random.sample(options, 3)
        print(f"\n[{n}/{count}] {scene}")
        for mark, option in zip(MARKS, shown):
            print(f"  {mark}: {option}")
        try:
            said = input("> ").strip()[:1]
        except EOFError:
            print()
            break
        ok = said in MARKS and said != "" and shown[MARKS.index(said)] == options[0]
        right += ok
        if not ok:
            missed.append(chapter)
        print(f"{'맞아요.' if ok else '답은 ' + options[0] + '.'} {why} ({chapter})")
    print(f"\n{count}개 가운데 {right}개. " + (f"다시 볼 장: {', '.join(sorted(set(missed)))}" if missed else "모두 맞았어요"))


if __name__ == "__main__":
    if len(sys.argv) > 2 or (len(sys.argv) == 2 and not sys.argv[1].isdigit()):
        sys.exit(__doc__)
    main(max(1, min(int(sys.argv[1]) if len(sys.argv) == 2 else len(CASES), len(CASES))))
