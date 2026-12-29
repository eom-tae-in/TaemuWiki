"""12장: 조각과 임베딩을 pgvector 표로 넣고 찾는 SQL을 만들어요.

docker run -d --rm --name garam-pg -e POSTGRES_PASSWORD=local-only pgvector/pgvector:pg18
python3 -m optional.pgvector.make_sql | docker exec -i garam-pg psql -U postgres -v ON_ERROR_STOP=1
docker stop garam-pg
"""
import json

from garam.rag import Vectors, load_chunks

QUESTION = "60분권으로 75분을 타면 한 사람당 초과요금은 얼마야?"


def text(value):
    return "NULL" if value is None else "'" + value.replace("'", "''") + "'"


def main():
    v = Vectors()
    q = QUESTION
    dim = len(v.queries[q])
    print(f"""CREATE EXTENSION IF NOT EXISTS vector;
DROP TABLE IF EXISTS policy_chunk;
CREATE TABLE policy_chunk (
  chunk_id   text PRIMARY KEY,
  doc_id     text NOT NULL,
  region     text NOT NULL,
  valid_from timestamptz,
  valid_to   timestamptz,
  body       text NOT NULL,
  sha256     text NOT NULL,
  embedding  vector({dim}) NOT NULL
);""")
    for c in load_chunks():
        vec = json.dumps(v.chunks[c["chunk_id"]]["vector"])
        print("INSERT INTO policy_chunk VALUES (" + ", ".join(
            [text(c[k]) for k in ("chunk_id", "doc_id", "region", "valid_from", "valid_to",
                                  "text", "sha256")] + [f"'{vec}'"]) + ");")
    near = f"embedding <=> '{json.dumps(v.queries[q])}'"
    print(f"""\\echo [1] 거르지 않은 상위 3개
SELECT chunk_id, round((1 - ({near}))::numeric, 3) AS cosine FROM policy_chunk ORDER BY {near} LIMIT 3;
\\echo [2] 지역과 유효기간을 먼저 거른 상위 3개
SELECT chunk_id, round((1 - ({near}))::numeric, 3) AS cosine FROM policy_chunk
WHERE region = 'CITY_A'
  AND (valid_from IS NULL OR valid_from <= '2026-05-18T09:00:00+09:00')
  AND (valid_to IS NULL OR '2026-05-18T09:00:00+09:00' < valid_to)
ORDER BY {near} LIMIT 3;
\\echo [3] HNSW 색인 만들기
CREATE INDEX ON policy_chunk USING hnsw (embedding vector_cosine_ops);
SELECT extversion FROM pg_extension WHERE extname = 'vector';""")


if __name__ == "__main__":
    main()
