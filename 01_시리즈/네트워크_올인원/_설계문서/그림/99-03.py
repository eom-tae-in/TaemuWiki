"""99-03 실습의 수. 실습_분류.txt를 세어서 그려요."""
import collections
from pathlib import Path
from netfig import Net

names = {"1": "기초 확인", "2": "동작 원리 검증", "3": "백엔드 연동", "4": "인프라 구성", "5": "성능 측정", "6": "장애 재현과 복구"}
lines = (Path(__file__).resolve().parents[1] / "실습_분류.txt").read_text("utf-8").splitlines()
count = collections.Counter(line.split("|")[1] for line in lines if line and not line.startswith("#"))

f = Net("99-03", "단계", "실습 여섯 단계", 0, ", ".join(f"{names[k]} {count[k]}개" for k in names))
f.bars(70, [(names[k], count[k], f"{count[k]}개", tone) for k, tone in zip(names, ("rest", "main", "main", "plan", "shared", "bad"))], max(count.values()), x=180, w=430, h=30, gap=11)
f.done()
