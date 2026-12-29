"""17장: KV Cache와 가중치의 이론 크기를 계산해요. 할당 오버헤드는 넣지 않아요."""
GIB, MIB, GB = 2 ** 30, 2 ** 20, 10 ** 9


def kv_bytes(layers, kv_heads, head_dim, tokens, bytes_per_value=2):
    """K와 V 두 텐서 x 레이어 x KV 헤드 x 헤드 차원 x 토큰 x 원소 크기예요."""
    return 2 * layers * kv_heads * head_dim * tokens * bytes_per_value


def weight_bytes(params, bits):
    return params * bits / 8


def room(gpu_gib, share, weights_gib, work_gib, token_bytes, tokens):
    """(KV에 남는 GiB, 들어가는 토큰, tokens짜리 요청 수)예요. 모두 가정한 값이에요."""
    kv_gib = gpu_gib * share - weights_gib - work_gib
    fit = int(kv_gib * GIB // token_bytes)
    return kv_gib, fit, fit // tokens


if __name__ == "__main__":
    one = kv_bytes(32, 8, 128, 1)
    print(f"예제 모델: 토큰 하나 {one:,} B = {one // 1024} KiB")
    print(f"토큰 4,096개: {kv_bytes(32, 8, 128, 4096) / MIB:.0f} MiB")
    print("KV 헤드를 바꾸면(32층, 128차원, 4,096토큰):")
    for name, heads in (("MHA 32", 32), ("GQA 8", 8), ("MQA 1", 1)):
        print(f"  {name:7} {kv_bytes(32, heads, 128, 4096) / MIB:6.0f} MiB")

    print("입력 길이와 동시 요청(단위 GiB):")
    print("  토큰   |" + "".join(f"{n:>7}건" for n in (1, 8, 32)))
    for tokens in (1024, 4096, 16384):
        cells = "".join(f"{kv_bytes(32, 8, 128, tokens) * n / GIB:8.2f}" for n in (1, 8, 32))
        print(f"  {tokens:6} |{cells}")

    qwen = kv_bytes(28, 8, 128, 1)
    blocks = 2 * GIB // (qwen * 64)
    print(f"Qwen3-1.7B: 토큰 하나 {qwen:,} B, KV 2 GiB에 {2 * GIB / qwen:,.1f}개")
    print(f"  64토큰 블록으로 {blocks}개 = {blocks * 64:,}토큰")

    w = weight_bytes(8_000_000_000, 16)
    print(f"80억 파라미터 x 16비트 = {w / GB:.1f} GB = {w / GIB:.1f} GiB")
    print(f"80억 파라미터 x  4비트 = {weight_bytes(8_000_000_000, 4) / GB:.1f} GB")

    length = 4096
    print(f"24 GiB GPU의 90%, 작업 공간 1.5 GiB로 가정하면(예제 모델, 요청당 {length:,}토큰):")
    for bits in (16, 4):
        kv, fit, n = room(24, 0.9, weight_bytes(8_000_000_000, bits) / GIB, 1.5, one, length)
        print(f"  {bits:2}비트 가중치: KV {kv:.1f} GiB, {fit:,}토큰, 요청 {n}건")
