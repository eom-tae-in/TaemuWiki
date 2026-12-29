"""같은 열 건의 기록에 '성공률'을 세 가지로 물어봐요."""
# #region log
log = [                                            # (답, 걸린 ms, 1분 뒤 장치의 상태)
    ("202", 180, "열림"), ("202", 210, "열림"), ("202", 190, "열림"),
    ("202", 240, "열림"), ("202", 2600, "열림"),    # 답이 너무 늦었어요
    ("202", 200, "모름"), ("202", 220, "모름"),      # 장치의 확인이 안 왔어요
    ("409", 90, "-"), ("409", 85, "-"),            # 이미 남이 확보한 자전거
    ("없음", 2000, "열림"),                          # 앱은 답을 못 받았어요
]
# #endregion
# #region ask
answered = [r for r in log if r[0] != "없음"]
in_time = [r for r in log if r[0] in ("202", "409") and r[1] <= 1000]
tried = [r for r in log if r[0] != "409"]            # 정상 거절은 빼요
opened = [r for r in tried if r[0] == "202" and r[1] <= 1000 and r[2] == "열림"]
# #endregion
assert (len(answered), len(in_time), len(opened), len(tried)) == (9, 8, 4, 8)
print(f"서버가 답을 보냈나           {len(answered)}/{len(log)} = {len(answered)/len(log):.0%}")
print(f"1초 안에 결정을 들었나       {len(in_time)}/{len(log)} = {len(in_time)/len(log):.0%}")
print(f"1초 안에 듣고 정말 탔나       {len(opened)}/{len(tried)} = {len(opened)/len(tried):.0%}")
