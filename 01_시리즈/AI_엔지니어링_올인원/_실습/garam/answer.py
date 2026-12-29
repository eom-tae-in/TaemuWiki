"""답변을 근거에서 조립하고, 모델의 초안을 검사하고, 문장으로 바꿔요."""
from dataclasses import dataclass, field


@dataclass
class Answer:
    """재고와 요금은 서로 독립이에요. 한쪽이 실패해도 다른 쪽은 답해요."""
    station_status: str = "not_asked"  # found | no_match | unavailable | not_asked
    fee_status: str = "not_asked"      # ok | unavailable | not_asked
    station: dict = field(default_factory=dict)
    fee: dict = field(default_factory=dict)
    evidence: list = field(default_factory=list)
    unsupported: str = ""

    @property
    def outcome(self):
        if self.unsupported:
            return "unsupported"
        parts = {self.station_status, self.fee_status} - {"not_asked"}
        if not parts or parts == {"unavailable"}:
            return "failed"
        return "partial" if "unavailable" in parts else "complete"


def compose(results, want_station=True, want_fee=True):
    """도구 결과만 보고 답을 만들어요. 모델의 문장은 쓰지 않아요."""
    a = Answer(station_status="unavailable" if want_station else "not_asked",
               fee_status="unavailable" if want_fee else "not_asked")
    for r in results:
        if not r.ok:
            continue
        if r.name == "find_station":
            a.station_status = r.data["status"]
            a.station = {k: v for k, v in r.data.items() if k != "status"}
            a.evidence.append(r.call_id)
        elif r.name == "quote_overage_fee":
            a.fee_status = "ok"
            a.fee = {k: v for k, v in r.data.items() if k != "status"}
            a.evidence.append(r.data["policy_id"])
    return a


def draft_problems(draft, answer):
    """모델의 구조화된 초안이 근거와 같은지 비교해요. 다른 점의 목록을 돌려줘요."""
    if not isinstance(draft, dict):
        return ["초안이 JSON 객체가 아니에요"]
    expected = {"station_id": answer.station.get("station_id"),
                "extra_fee_per_person_krw": answer.fee.get("extra_fee_per_person_krw")}
    out = []
    for key, want in expected.items():
        if draft.get(key) != want:
            out.append(f"{key}: 초안 {draft.get(key)!r}, 근거 {want!r}")
    return out


def render(a, nearest=True):
    """검증한 값만 문장에 넣어요. 다른 곳과 비교하지 않았으면 nearest=False예요."""
    if a.unsupported:
        return "예약은 지원하지 않아요. 대여소와 예상 요금만 확인해 드릴 수 있어요."
    out = []
    if a.station_status == "found":
        s = a.station
        place = f"{s['station_name']} 대여소({s['station_id']})"
        out.append((f"가장 가까운 곳은 {place}예요. " if nearest else f"{place}는 ") +
                   f"도보 {s['walk_m']}m이고, {s['observed_at'][11:19]} 기준으로 "
                   f"{s['bikes']}대를 빌릴 수 있었어요.")
    elif a.station_status == "no_match":
        out.append("조회는 됐지만 조건에 맞는 대여소가 없어요.")
        if a.station.get("unverified"):
            out.append(f"최근 값이 없어서 확인하지 못한 곳이 {a.station['unverified']}곳 있어요.")
    elif a.station_status == "unavailable":
        out.append("지금은 최신 재고를 확인할 수 없어요.")
    if a.fee_status == "ok":
        f = a.fee
        out.append(f"{f['pass_minutes']}분권으로 {f['ride_minutes']}분을 타면 예상 초과요금은 "
                   f"1인당 {f['extra_fee_per_person_krw']:,}원이에요(요금 정책 {f['policy_id']}).")
    elif a.fee_status == "unavailable":
        out.append("요금 정책은 확인하지 못해서 초과요금은 말씀드릴 수 없어요.")
    if a.station_status == "found":
        out.append("도착했을 때도 자전거가 남아 있다고 보장할 수는 없어요.")
    return " ".join(out)
