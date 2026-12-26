"""프로세스끼리 서로의 클래스를 쓰지 않는지 봐요. 함께 써도 되는 것은 contract뿐이에요."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).parent / 'src/main/java/capstone'
PARTS = ['auth', 'rental', 'web', 'outside', 'accept']


def main():
    bad = []
    for part in PARTS:
        used = set()
        for f in sorted((ROOT / part).glob('*.java')):
            for other in re.findall(r'\bcapstone\.(\w+)\.', f.read_text(encoding='utf-8')):
                if other != part:
                    used.add(other)
                    if other != 'contract':
                        bad.append(f'{part}/{f.name} -> {other}')
        print(f'{part:8} 바깥에서 쓰는 것: {", ".join(sorted(used)) or "없음"}')
    print('어긋난 곳:', '없음' if not bad else '')
    for b in bad:
        print('  ' + b)
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
