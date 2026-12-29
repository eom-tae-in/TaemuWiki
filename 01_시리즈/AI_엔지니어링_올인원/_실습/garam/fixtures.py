"""고정 데이터를 읽어 와요. 모든 값은 교육용 합성 데이터예요."""
import json
from datetime import datetime, timedelta, timezone
from pathlib import Path

DATA_DIR = Path(__file__).resolve().parent.parent / "data"
KST = timezone(timedelta(hours=9), "KST")

# 교재 전체의 기준 시각과 출발점이에요.
NOW = datetime(2026, 5, 18, 9, 0, 0, tzinfo=KST)
ORIGIN = "GARAM_EXIT_2"

QUESTION = (
    "가람역 2번 출구에서 걸어서 500m 안에 지금 자전거 두 대를 빌릴 수 있는 "
    "가장 가까운 대여소가 어디야? 각자 60분권으로 75분씩 타면 "
    "한 사람당 초과요금은 얼마야?"
)


def load_stations():
    with open(DATA_DIR / "stations.json", encoding="utf-8") as f:
        return json.load(f)["stations"]


def load_policies():
    with open(DATA_DIR / "policies.json", encoding="utf-8") as f:
        return json.load(f)["policies"]
