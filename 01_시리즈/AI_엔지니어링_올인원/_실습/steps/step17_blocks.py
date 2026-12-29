"""17장: 메모리를 블록으로 나눠 주고, 같은 앞부분을 함께 쓰는 원리를 작게 흉내 내요.

실제 엔진의 코드가 아니에요. 글자 하나를 토큰 하나로 치고, 블록 하나에 8토큰을 담아요.
"""
import hashlib

BLOCK = 8


def reserve(lengths, limit):
    """요청마다 최대 길이만큼 미리 잡아요. (잡은 칸, 실제로 쓴 칸)을 돌려줘요."""
    return len(lengths) * limit, sum(lengths)


def paged(lengths):
    """필요할 때 블록을 하나씩 줘요. 요청마다 마지막 블록만 덜 찰 수 있어요."""
    return sum(-(-n // BLOCK) * BLOCK for n in lengths), sum(lengths)


class PrefixCache:
    """꽉 찬 블록만, 앞에서부터 이어지는 것만 다시 써요."""

    def __init__(self):
        self.blocks = set()

    def keys(self, tokens, salt=""):
        parent, out = salt, []
        for i in range(0, len(tokens) - BLOCK + 1, BLOCK):
            # 앞 블록의 해시를 넣어서, 같은 글자라도 앞이 다르면 다른 블록이 돼요
            parent = hashlib.sha256((parent + "|" + tokens[i:i + BLOCK]).encode()).hexdigest()
            out.append(parent)
        return out

    def run(self, tokens, salt=""):
        """(다시 쓴 토큰, 새로 계산한 토큰)을 돌려줘요."""
        hit = 0
        keys = self.keys(tokens, salt)
        for k in keys:
            if k not in self.blocks:
                break
            hit += BLOCK
        self.blocks.update(keys)
        return hit, len(tokens) - hit


if __name__ == "__main__":
    lengths = [30, 100, 12, 58]
    for name, (held, used) in (("미리 잡기", reserve(lengths, 256)), ("블록으로", paged(lengths))):
        print(f"{name}: 잡은 칸 {held:4}, 쓴 칸 {used}, 쓴 비율 {used / held:.0%}")

    rule = "공통 규칙: 도구 결과에 있는 숫자만 말한다. "
    trials = (
        ("첫 요청", rule + "도서관은 몇 대?", ""),
        ("규칙이 앞, 질문만 다름", rule + "공원은 몇 대?", ""),
        ("시각이 맨 앞", "09:00:01 " + rule + "도서관은 몇 대?", ""),
        ("시각만 1초 뒤", "09:00:02 " + rule + "도서관은 몇 대?", ""),
        ("다른 고객(salt)", rule + "도서관은 몇 대?", "tenant-b"),
    )
    cache = PrefixCache()
    print("다시 쓴 토큰 / 새로 계산한 토큰")
    for name, text, salt in trials:
        hit, new = cache.run(text, salt)
        print(f"  {hit:3} / {new:3}  {name}")
