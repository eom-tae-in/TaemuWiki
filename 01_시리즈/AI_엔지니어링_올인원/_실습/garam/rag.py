"""약관 문서를 조각내고, 거르고, 찾고, 근거를 확인해요."""
import hashlib
import json
import math
import re
from collections import Counter
from datetime import datetime

from . import domain
from .fixtures import DATA_DIR


# ---- 색인: 질문이 오기 전에 미리 해 두는 일이에요 ----

def parse_doc(text):
    """머리말(---)의 속성과 '## 제목' 단위의 조각을 읽어요."""
    _, head, body = text.split("---\n", 2)
    meta = dict(line.split(":", 1) for line in head.strip().splitlines())
    meta = {k.strip(): v.strip() or None for k, v in meta.items()}
    chunks = []
    for part in re.split(r"^## ", body, flags=re.M)[1:]:
        heading, content = part.split("\n", 1)
        content = " ".join(content.split())
        chunks.append({**meta, "chunk_id": f"{meta['doc_id']}#{heading.strip()}",
                       "heading": heading.strip(), "text": content,
                       "sha256": hashlib.sha256(content.encode()).hexdigest()})
    return chunks


def load_chunks(folder=None):
    folder = folder or DATA_DIR / "policy_docs"
    return [c for p in sorted(folder.glob("*.md")) for c in parse_doc(p.read_text("utf-8"))]


def tokenize(text):
    """한글은 두 글자씩, 숫자는 통째로 잘라요. 형태소 분석기를 대신하는 단순한 방법이에요."""
    out = re.findall(r"\d+|[a-z]+", text.lower())
    for word in re.findall(r"[가-힣]+", text):
        out += [word[i:i + 2] for i in range(len(word) - 1)] or [word]
    return out


class Bm25:
    def __init__(self, texts, k1=1.2, b=0.75):
        self.k1, self.b = k1, b
        self.docs = [Counter(tokenize(t)) for t in texts]
        self.lengths = [sum(d.values()) for d in self.docs]
        self.avg = sum(self.lengths) / max(1, len(self.docs))
        self.df = Counter(t for d in self.docs for t in d)

    def idf(self, term):
        n = self.df[term]
        return math.log(1 + (len(self.docs) - n + 0.5) / (n + 0.5))

    def score(self, query, i):
        doc, total = self.docs[i], 0.0
        for t in set(tokenize(query)):
            tf = doc[t]
            norm = self.k1 * (1 - self.b + self.b * self.lengths[i] / self.avg)
            total += self.idf(t) * tf * (self.k1 + 1) / (tf + norm)
        return total


def cosine(a, b):
    dot = sum(x * y for x, y in zip(a, b))
    return dot / (math.sqrt(sum(x * x for x in a)) * math.sqrt(sum(y * y for y in b)))


# ---- 질의: 질문이 온 뒤에 하는 일이에요 ----

def eligible(chunk, region, at):
    """권한과 유효기간은 점수가 아니라 조건이에요."""
    start, end = chunk["valid_from"], chunk["valid_to"]
    return (chunk["region"] == region
            and (start is None or datetime.fromisoformat(start) <= at)
            and (end is None or at < datetime.fromisoformat(end)))


def rrf(rankings, k=60):
    """여러 순위를 1/(k+순위)의 합으로 섞어요. 점수의 단위가 달라도 쓸 수 있어요."""
    total = Counter()
    for ranking in rankings:
        for rank, item in enumerate(ranking, 1):
            total[item] += 1 / (k + rank)
    return [item for item, _ in sorted(total.items(), key=lambda x: (-x[1], x[0]))]


class Vectors:
    """미리 계산해 둔 임베딩이에요. 저장된 질문에만 쓸 수 있어요."""

    def __init__(self, path=None):
        with open(path or DATA_DIR / "embeddings.json", encoding="utf-8") as f:
            saved = json.load(f)
        self.model, self.chunks, self.queries = saved["model"], saved["chunks"], saved["queries"]

    def score(self, query, chunk):
        entry = self.chunks.get(chunk["chunk_id"])
        if entry is None or entry["sha256"] != chunk["sha256"]:
            raise domain.Unavailable(f"{chunk['chunk_id']}: 원문이 바뀌어 색인이 낡았어요")
        return cosine(self.queries[query], entry["vector"])


def search(query, chunks, mode="bm25", k=3, vectors=None):
    """(조각, 점수) 목록이에요. 거르기는 이 함수를 부르기 전에 끝내요."""
    if mode == "hybrid":
        ranks = [[c["chunk_id"] for c, _ in search(query, chunks, m, len(chunks), vectors)]
                 for m in ("bm25", "dense")]
        by_id = {c["chunk_id"]: c for c in chunks}
        return [(by_id[i], None) for i in rrf(ranks)[:k]]
    if mode == "dense":
        scored = [(c, vectors.score(query, c)) for c in chunks]
    else:
        index = Bm25([c["heading"] + " " + c["text"] for c in chunks])
        scored = [(c, index.score(query, i)) for i, c in enumerate(chunks)]
        scored = [(c, s) for c, s in scored if s > 0]
    return sorted(scored, key=lambda x: (-x[1], x[0]["chunk_id"]))[:k]


FEE = re.compile(r"시작한 (\d+)분마다 (\d[\d,]*)원")


def fee_from_docs(query, ctx, ride_minutes, chunks, log, mode="bm25", k=3, vectors=None):
    """근거 문장을 찾아 요금을 계산해요. 근거가 없거나 서로 다르면 보류해요."""
    allowed = [c for c in chunks if eligible(c, ctx.principal.region, ctx.clock())]
    hits = search(query, allowed, mode, k, vectors)
    log.emit("retrieved", mode=mode, chunk_ids=[c["chunk_id"] for c, _ in hits])
    found = [(c, m) for c, _ in hits if (m := FEE.search(c["text"]))]
    rules = {(m.group(1), m.group(2)) for _, m in found}
    if len(rules) != 1:
        reason = "no_evidence" if not rules else "conflicting_evidence"
        log.emit("abstained", reason=reason)
        return {"status": "abstained", "reason": reason}
    chunk, m = found[0]
    unit, price = int(m.group(1)), int(m.group(2).replace(",", ""))
    _, fee = domain.overage_fee(ride_minutes, 60, unit, price)
    return {"status": "ok", "extra_fee_per_person_krw": fee, "policy_id": chunk["doc_id"],
            "citation": {"chunk_id": chunk["chunk_id"], "quote": m.group(0),
                         "sha256": chunk["sha256"]}}


def citation_ok(citation, chunks, region, at):
    """인용이 진짜인지 원문과 비교해요: 있는 조각인가, 볼 수 있나, 그 문장이 있나."""
    c = next((c for c in chunks if c["chunk_id"] == citation["chunk_id"]), None)
    return (c is not None and eligible(c, region, at)
            and c["sha256"] == citation["sha256"] and citation["quote"] in c["text"])
