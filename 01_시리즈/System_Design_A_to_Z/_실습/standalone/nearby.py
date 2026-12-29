from math import radians, sin, cos, sqrt, atan2

def meters(p,q):
    a,b = map(radians,p)
    c,d = map(radians,q)
    h = sin((d-b)/2)**2 + cos(b)*cos(d)*sin((c-a)/2)**2
    h = min(1.0,max(0.0,h))
    return 2*6_371_000*atan2(sqrt(h),sqrt(1-h))

center = (127.000,37.500)
points = [
    ("A","S1",127.003,37.500),
    ("A","S2",127.005,37.504),
    ("A","S3",127.000,37.504),
    ("A","S4",127.000,37.508),
    ("B","S1",127.000,37.500)]
def allowed(rows):
    return sorted((meters(center,(x,y)),t,i) for t,i,x,y in rows if t=="A")
box = [p for p in points if 126.994<=p[2]<=127.006 and 37.495<=p[3]<=37.505]
candidates = allowed(box)
result = [(t,i) for m,t,i in candidates if m<=500]
assert result == [(t,i) for m,t,i in allowed(points) if m<=500]
assert result == [("A","S1"),("A","S3")]
print("box",[(i,round(m)) for m,t,i in candidates])
print("within",result)
