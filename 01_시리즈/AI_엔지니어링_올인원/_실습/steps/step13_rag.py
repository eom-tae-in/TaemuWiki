"""13장: 거르기 전후의 순위, 요금 계산, 인용 확인, 보류를 보여 줘요."""
from garam.context import demo_context
from garam.events import EventLog
from garam.rag import Vectors, citation_ok, eligible, fee_from_docs, load_chunks, search

QUERY = "60분권으로 75분을 타면 한 사람당 초과요금은 얼마야?"
SAME_MEANING = {"초과요금": "추가 이용료"}  # 우리 약관에서 같은 뜻으로 쓰는 말이에요


def widen(query):
    """질문의 낱말 뒤에 같은 뜻의 낱말을 덧붙여요. 원래 질문은 지우지 않아요."""
    return " ".join([query] + [v for k, v in SAME_MEANING.items() if k in query])


def ids(hits):
    return [c["chunk_id"] for c, _ in hits]


if __name__ == "__main__":
    ctx, chunks, vectors = demo_context(), load_chunks(), Vectors()
    allowed = [c for c in chunks if eligible(c, "CITY_A", ctx.clock())]
    print("전체 조각", len(chunks), "-> 볼 수 있고 유효한 조각", len(allowed))
    for mode in ("bm25", "dense", "hybrid"):
        print(f"{mode:7} 거르기 전:", ids(search(QUERY, chunks, mode, 3, vectors)))
        print(f"{mode:7} 거른 뒤  :", ids(search(QUERY, allowed, mode, 3, vectors)))
    print("bm25    질문을 넓힘:", ids(search(widen(QUERY), allowed, "bm25", 3)))
    log = EventLog(ctx)
    good = fee_from_docs(QUERY, ctx, 75, chunks, log, "hybrid", 3, vectors)
    print("답:", good)
    print("인용 확인:", citation_ok(good["citation"], chunks, "CITY_A", ctx.clock()))
    without = [c for c in chunks if c["doc_id"] != "A-v2"]
    print("A-v2가 없을 때:", fee_from_docs(QUERY, ctx, 75, without, log))
    print("k=1일 때(bm25):", fee_from_docs(QUERY, ctx, 75, chunks, log, "bm25", 1))
