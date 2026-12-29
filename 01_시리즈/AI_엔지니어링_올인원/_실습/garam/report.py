"""15장: 사진을 첨부한 고장 신고예요. 글자 인식(OCR)은 밖에서 넣고, 여기서는 검사만 해요."""
import re
from dataclasses import dataclass, field

BIKE_ID = re.compile(r"[A-Z]{2}-\d{4}")
# 사진에서 서로 헷갈리기 쉬운 글자예요. 고치지 않고 후보를 찾는 데만 써요.
LOOKALIKE = str.maketrans("OIBSZ", "01852")


@dataclass
class Draft:
    status: str  # ready | needs_human
    bike_id: str = ""
    symptom: str = ""
    reasons: list = field(default_factory=list)
    candidates: list = field(default_factory=list)


def review(read, symptom, registry, region, min_score=0.9):
    """OCR 결과를 등록 대장과 대조해요. 애매하면 추측하지 않고 사람에게 넘겨요."""
    text, score = read["text"].strip().upper(), read["score"]
    mine = {b for b, r in registry.items() if r == region}
    reasons, candidates = [], []
    if not BIKE_ID.fullmatch(text) or text not in mine:
        reasons.append("등록 대장에 없는 번호예요")
        head, tail = text[:3], text[3:].translate(LOOKALIKE)
        candidates = sorted(b for b in mine if b == head + tail)
    if score < min_score:
        reasons.append(f"인식 점수 {score:.2f}가 기준 {min_score:.2f}보다 낮아요")
    if not symptom.strip():
        reasons.append("증상 설명이 없어요")
    if reasons:
        return Draft("needs_human", text, symptom, reasons, candidates)
    return Draft("ready", text, symptom)
