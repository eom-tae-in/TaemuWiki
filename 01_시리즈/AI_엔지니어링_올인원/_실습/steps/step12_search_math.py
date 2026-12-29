"""12장: 키워드 점수와 벡터 유사도를 작은 예로 계산해요."""
from garam.rag import Bm25, Vectors, cosine, load_chunks, search, tokenize

QUERY = "60분권으로 75분을 타면 한 사람당 초과요금은 얼마야?"

if __name__ == "__main__":
    print("토큰:", tokenize("초과요금은 200원"))

    tiny = ["초과요금 10분 100원", "반납 대여소", "추가 이용료 10분 200원"]
    index = Bm25(tiny)
    print("평균 길이:", round(index.avg, 2))
    for term in ("초과", "10"):
        print(f"IDF({term}) = {index.idf(term):.3f}")
    print("BM25('초과요금 10분'):", [round(index.score("초과요금 10분", i), 3) for i in range(3)])

    q, a, b = (0.6, 0.8), (0.8, 0.6), (0.0, 1.0)
    print("cos(q,a) =", round(cosine(q, a), 3), " cos(q,b) =", round(cosine(q, b), 3))

    chunks = load_chunks()
    print("조각 수:", len(chunks))
    for mode in ("bm25", "dense"):
        hits = search(QUERY, chunks, mode, 4, Vectors())
        print(mode, [(c["chunk_id"], round(s, 3)) for c, s in hits])
