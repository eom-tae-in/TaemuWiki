import gc, sys, weakref
class Bike: pass
gc.disable()                                    # 참조 세기만 남겨요
b = Bike(); w = weakref.ref(b)
print("[1] 참조 수:", sys.getrefcount(b) - 1)     # 물어보느라 잠깐 늘어난 하나를 빼요
other = b
print("[2] 별명을 하나 더 만들면:", sys.getrefcount(b) - 1)
del b, other
print("[3] 둘 다 지우면 바로 사라졌나?", w() is None)
x, y = Bike(), Bike(); x.friend, y.friend = y, x; w = weakref.ref(x)
del x, y
print("[4] 서로 가리키면 사라졌나?", w() is None)
gc.collect()
print("[5] 순환을 찾는 수집기를 돌리면?", w() is None)
