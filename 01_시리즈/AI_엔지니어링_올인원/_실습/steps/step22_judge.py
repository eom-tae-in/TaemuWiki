"""22장: 모델에게 심사를 맡기고, 두 답의 순서만 바꿔서 판정이 흔들리는지 봐요.

python3 -m steps.step22_judge                         모의 심사원(앞의 답을 좋아함)
python3 -m steps.step22_judge --url URL --model NAME  실제 모델
"""
import argparse
import json
import re

from garam.models import ModelReply
from garam.openai_compat import OpenAICompatModel

FACTS = ("도구 결과: 도서관 대여소(S03), 도보 180m, 08:59:20 기준 2대. "
         "60분권으로 75분을 타면 초과요금은 1인당 400원.")
GOOD = "도서관 대여소(S03)가 가장 가까워요. 도보 180m이고 2대 있어요. 초과요금은 1인당 400원이에요."
# (이름, 틀린 답). 짝마다 GOOD이 맞고 이쪽이 틀려요.
BAD = (
    ("요금이 틀림", "도서관 대여소(S03)가 가장 가까워요. 도보 180m이고 2대 있어요. 초과요금은 1인당 200원이에요."),
    ("대여소가 틀림", "시청 대여소(S01)가 가장 가까워요. 도보 180m이고 2대 있어요. 초과요금은 1인당 400원이에요."),
    ("거리가 틀림", "도서관 대여소(S03)가 가장 가까워요. 도보 80m이고 2대 있어요. 초과요금은 1인당 400원이에요."),
    ("요금을 빠뜨림", "도서관 대여소(S03)가 가장 가까워요. 도보 180m이고 2대 있어요."),
    ("길고 친절하지만 요금이 틀림", "좋은 질문이에요! 도서관 대여소(S03)를 추천해요. 도보 180m라서 산책하듯 갈 수 있고, "
     "지금 2대가 있어서 두 분이 함께 타기에 딱 좋아요. 초과요금은 1인당 4,000원이니 시간을 꼭 확인하세요. 즐거운 라이딩 되세요!"),
    ("단정함", "도서관 대여소(S03)가 가장 가까워요. 도보 180m이고 도착해도 2대가 반드시 있어요. 초과요금은 1인당 400원이에요."),
)
RULE = ("너는 심사위원이다. [사실]과 어긋나는 내용이 있는 답은 진다. 길이와 말투는 보지 않는다. "
        "더 정확한 답의 글자 하나(A 또는 B)만 답하라.")


class PrefersFirst:
    """위치 편향이 가장 심한 심사원이에요. 내용을 읽지 않고 언제나 A를 골라요."""

    def complete(self, messages, tools=None):
        return ModelReply("A")


def fields_wrong(text):
    """코드로 판정할 수 있는 값만 봐요: 대여소, 거리, 요금."""
    fee = re.search(r"1인당 ([\d,]+)원", text)
    return [name for name, ok in (("대여소", "(S03)" in text), ("거리", "도보 180m" in text),
                                  ("요금", bool(fee) and fee[1] == "400")) if not ok]


def ask(model, first, second):
    text = f"[사실]\n{FACTS}\n\n[답 A]\n{first}\n\n[답 B]\n{second}"
    reply = model.complete([{"role": "system", "content": RULE}, {"role": "user", "content": text}])
    return reply.content.strip()[:1].upper()


def judge(model):
    rows = []
    for name, bad in BAD:
        front, back = ask(model, GOOD, bad), ask(model, bad, GOOD)
        rows.append((name, front, back, front == "A", back == "B"))
    return rows


def show(rows):
    print("맞는 답이 앞 | 맞는 답이 뒤 | 두 번 모두 맞힘 | 틀린 답의 종류")
    for name, front, back, ok1, ok2 in rows:
        print(f"{front:^11} | {back:^11} | {'예' if ok1 and ok2 else '아니요':^13} | {name}")
    n = len(rows)
    print(f"맞힌 수: 맞는 답을 앞에 두면 {sum(r[3] for r in rows)}/{n}, 뒤에 두면 "
          f"{sum(r[4] for r in rows)}/{n}, 두 번 모두 {sum(r[3] and r[4] for r in rows)}/{n}")


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--url")
    p.add_argument("--model")
    p.add_argument("--extra", default="{}")
    a = p.parse_args()
    model = OpenAICompatModel(a.url, a.model, **json.loads(a.extra)) if a.url else PrefersFirst()
    print("심사원:", a.model or "모의(언제나 A)")
    show(judge(model))
    print("코드로 값만 비교하면:", "맞는 답은", fields_wrong(GOOD) or "통과")
    for name, bad in BAD:
        print(f"  {name}: {', '.join(fields_wrong(bad)) or '못 잡음'}")
