"""22장: 검색 점수, 전후 비교, 반복 성공, 사람끼리의 일치를 작은 숫자로 계산해요."""
from math import comb

from evals.run_eval import wilson
from garam.context import demo_context
from garam.rag import Vectors, eligible, load_chunks, search

# 사람이 미리 정한 정답 조각이에요. 마지막 질문은 답이 없어서 찾으면 안 돼요.
GOLD = {"60분권으로 75분을 타면 한 사람당 초과요금은 얼마야?": "A-v2#추가 이용료",
        "기본 시간을 넘겨서 반납하면 돈을 더 내야 해?": "A-v2#추가 이용료",
        "대여소가 꽉 찼으면 어디에 반납해?": "A-v2#반납",
        "자전거 체인이 빠졌는데 어떻게 알려?": "A-v2#고장 신고"}


def recall(mode, k, chunks, vectors):
    hits = 0
    for question, want in GOLD.items():
        hits += want in [c["chunk_id"] for c, _ in search(question, chunks, mode, k, vectors)]
    return hits, len(GOLD)


def sign_test(fixed, broken):
    """바뀐 사례만 봐요. 좋아짐과 나빠짐이 반반이라면 이만큼 치우칠 확률이에요(양쪽)."""
    n = fixed + broken
    tail = sum(comb(n, i) for i in range(min(fixed, broken) + 1)) / 2 ** n
    return min(1.0, 2 * tail)


def kappa(pairs):
    """우연히 맞을 몫을 뺀 일치도예요. 1이면 완전히 같고 0이면 우연 수준이에요."""
    n = len(pairs)
    same = sum(a == b for a, b in pairs) / n
    luck = sum((sum(a == v for a, _ in pairs) / n) * (sum(b == v for _, b in pairs) / n)
               for v in {x for p in pairs for x in p})
    return same, (same - luck) / (1 - luck)


if __name__ == "__main__":
    at = demo_context().clock()
    chunks = [c for c in load_chunks() if eligible(c, "CITY_A", at)]
    print(f"[1] Recall@k (질문 {len(GOLD)}개, 거른 뒤 조각 {len(chunks)}개)")
    for mode in ("bm25", "dense", "hybrid"):
        print(f"  {mode:6}", ", ".join("@{} {}/{}".format(k, *recall(mode, k, chunks, Vectors()))
                                       for k in (1, 2, 3)))

    print("[2] 같은 94%라도 표본에 따라")
    for ok, n in ((30, 32), (300, 320), (3000, 3200)):
        low, high = wilson(ok, n)
        print(f"  {ok}/{n}: 95% 구간 {low:.1%}~{high:.1%}")

    print("[3] 고치기 전과 뒤: 좋아짐 5, 나빠짐 1 -> p =", round(sign_test(5, 1), 2))
    print("    좋아짐 15, 나빠짐 3이었다면 -> p =", round(sign_test(15, 3), 3))

    print("[4] 한 번의 성공률이 94%일 때 연속으로 모두 성공할 확률")
    print("   ", ", ".join(f"{k}번 {0.94 ** k:.0%}" for k in (1, 3, 5, 10)))

    # 가상의 두 사람이 답 50개를 '좋음/나쁨'으로 나눈 결과예요
    pairs = [("좋음",) * 2] * 42 + [("좋음", "나쁨")] * 3 + [("나쁨", "좋음")] * 3 + [("나쁨",) * 2] * 2
    same, k = kappa(pairs)
    print(f"[5] 두 사람의 판정이 같은 비율 {same:.0%}, 우연을 빼면(카파) {k:.2f}")
