"""[[설명_구조_규칙]]에 들어간 그림 다섯 장을 만들어요. 99_가이드 폴더에서 python3 도구/설명_규칙_그림.py"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from wiki_figure import Figure

# 1. 노트 한 편의 모양
f=Figure("한 노트를 세 가지 깊이로 읽을 수 있어요",462,"노트를 위에서 아래로 첫 화면, 개념 블록, 합쳐 보기, 확인과 근거로 나누고, 30초와 5분과 끝까지 읽는 사람이 각각 어디를 보는지 나타낸 그림")
f.panel(24,60,390,328)
f.box(40,76,358,62,"첫 화면",sub="질문 · 한 문장 답 · 대표 그림 · 기억할 세 줄",tone="main")
for i,y in enumerate((150,206,262)):
    f.box(40,y,358,46,"",tone="plain")
    f.box(48,y+7,74,32,"그림",tone="shared",size=14)
    f.text(136,y+28,("개념 블록 1: 제목이 곧 주장","개념 블록 2","개념 블록 3 (보통 3~6개)")[i],15,bold=True)
f.box(40,320,172,54,"합쳐 보기",sub="처음부터 끝까지 한 번",size=15)
f.box(226,320,172,54,"확인과 근거",sub="오해 · 문제 · 출처",tone="rest",size=15)
def br(x,y1,y2,t,s,tone):
    f.line(x,y1,x,y2,tone,width=4); f.text(x+12,(y1+y2)/2-3,t,16,tone,True); f.text(x+12,(y1+y2)/2+17,s,13,tone)
br(430,76,138,"30초","무엇이고 왜 필요한가","main")
br(430,150,308,"5분: 제목과 그림만","어떤 순서로 움직이나","shared")
br(610,76,374,"끝까지","언제 깨지나","good")
f.note("앞에서 멈춰도 틀린 것을 배우지 않고, 더 읽을수록 깊어져요.")
f.save("assets/설명_규칙_노트_모양.svg")
# 2. 개념 블록
f=Figure("개념 하나는 이 순서로 설명해요",500,"개념 블록의 여섯 칸을 위에서 아래로 그린 그림. 주장 제목, 그림, 쉬운 설명, 정확한 설명, 실제 값, 접힌 심화 순서")
rows=[("①","주장 제목","완성된 문장으로. 제목만 읽어도 결론을 알 수 있게","main",44),
("②","그림","질문 하나에 답하는 그림. 실제 값과 번호를 넣기","shared",96),
("③","쉬운 설명","그림의 번호를 따라 2~4문장. 새 낱말은 여기서 풀기","main",44),
("④","정확히 말하면","정의, 성립하는 조건, 숫자와 버전, 비유와 다른 점","good",44),
("⑤","실제로 보면","코드, 출력, 로그, SQL 가운데 하나만","plain",44),
("⑥","더 깊이","접힌 상자. 증명, 옵션 목록, 예외, 버전 역사","rest",44)]
y=60
for n,t,s,tone,h in rows:
    f.box(24,y,672,h,"",tone=tone,dashed=(n=="⑥"))
    f.text(42,y+h/2+5,f"{n} {t}",15,tone,True); f.text(196,y+h/2+5,s,14,"plain"); y+=h+8
f.note("①~④는 늘 있어요. ⑤와 ⑥은 필요할 때만 넣어요.")
f.save("assets/설명_규칙_개념_블록.svg")
# 3. 본보기
jobs=[3,20,4,5,18,3,4,6]
def static(s=2):
    r=[];now=0
    for i in range(0,8,s):
        r+=[(k,i+k,now,now+n) for k,n in enumerate(jobs[i:i+s])]; now+=max(jobs[i:i+s])
    return r
def cont(s=2):
    free=[0]*s;r=[]
    for i,n in enumerate(jobs):
        k=free.index(min(free)); r.append((k,i,free[k],free[k]+n)); free[k]+=n
    return r
f=Figure("같은 요청 8개, 같은 자리 2개인데 끝나는 때가 달라요",430,"자리 둘에 길이가 3, 20, 4, 5, 18, 3, 4, 6단계인 요청 A~H를 넣은 시간표. 묶음이 다 끝날 때까지 기다리면 49단계, 자리가 빌 때마다 넣으면 33단계에 모두 끝나요.")
X=lambda t:96+t*11.6
for y,num,title,rows_,tone in((76,"①","묶음이 다 끝나야 다음 묶음을 받아요",static(),"bad"),(220,"②","자리가 비면 바로 다음 요청을 받아요",cont(),"good")):
    end=max(r[3] for r in rows_); f.text(24,y,f"{num} {title}",15,tone,True); f.text(696,y,f"{end}단계에 끝",15,tone,True,"end")
    for k in(0,1):
        yy=y+14+k*42; f.text(24,yy+22,f"자리 {k+1}",14,"rest"); t=0
        for _,i,a,b in sorted(r for r in rows_ if r[0]==k):
            if a>t: f.empty(X(t),yy,(a-t)*11.6,34,f"빈자리 {a-t}단계" if a-t>9 else "")
            f.box(X(a)+1,yy,(b-a)*11.6-2,34,chr(65+i),tone="main",size=14); t=b
        if t<end: f.empty(X(t),yy,(end-t)*11.6,34)
    f.line(X(end),y+8,X(end),y+100,tone)
f.text(24,346,"단계",13,"rest")
for t in range(0,51,10): f.text(X(t),346,str(t),13,"rest",anchor="middle")
f.note("빈자리(빗금)가 줄어든 만큼 빨리 끝나요. 요청마다 할 계산은 그대로예요.")
f.save("assets/설명_규칙_연속_배칭.svg")
# 4. 그림 고르기
f=Figure("보여줄 것에 따라 그림의 모양이 달라져요",496,"SVG로 그리는 여섯 가지 그림의 작은 예. 포개진 상자, 전과 후, 시간표 막대, 비례 막대, 좌우 비교, 실제 값 그래프")
W=214; X=[24,253,482]; Y=[60,246]
def cell(c,r,q,name):
    x,y=X[c],Y[r]; f.panel(x,y,W,172); f.text(x+14,y+24,q,14,"main",True); f.text(x+14,y+160,name,13,"rest"); return x,y
x,y=cell(0,0,"무엇이 무엇 안에?","포개진 상자")
f.box(x+14,y+36,186,102,"",tone="rest"); f.text(x+24,y+54,"노드",13,"rest"); f.box(x+26,y+62,162,66,"",tone="plan"); f.text(x+36,y+80,"Pod",13,"plan"); f.box(x+66,y+86,88,32,"앱",tone="main",size=14)
x,y=cell(1,0,"값이 어떻게 바뀌나?","같은 배치의 전과 후")
f.box(x+14,y+58,70,54,"2대",sub="예약 전",tone="rest"); f.arrow(x+86,y+85,x+128,y+85,tone="main"); f.box(x+130,y+58,70,54,"1대",sub="예약 후",tone="good")
x,y=cell(2,0,"언제 일하고 기다리나?","시간표 막대")
f.text(x+14,y+68,"A",14,"rest"); f.box(x+34,y+50,80,26,"일",tone="main",size=14); f.text(x+14,y+108,"B",14,"rest"); f.empty(x+34,y+90,80,26,"기다림"); f.box(x+116,y+90,80,26,"일",tone="main",size=14)
x,y=cell(0,1,"무엇이 얼마나 차지?","길이가 값에 비례")
a=186*14.9/24; f.box(x+14,y+60,a,40,"가중치 14.9",tone="main",size=14); f.box(x+14+a,y+60,186-a,40,"나머지",tone="rest",size=14); f.text(x+14,y+124,"0",13,"rest"); f.text(x+200,y+124,"24GiB",13,"rest",anchor="end")
x,y=cell(1,1,"둘은 무엇이 다른가?","같은 배치, 다른 곳만 색")
for i,(t,c,n) in enumerate((("끊김","bad","✕"),("이어짐","good","○"))):
    xx=x+14+i*98; f.box(xx,y+44,88,26,"앱",size=14); f.box(xx,y+104,88,26,"DB",size=14); f.line(xx+20,y+70,xx+20,y+104,c,dashed=(c=="bad")); f.text(xx+30,y+92,f"{n} {t}",13,c,True)
x,y=cell(2,1,"잰 값이 어떻게 변하나?","실제 값 그래프")
f.line(x+30,y+40,x+30,y+128); f.line(x+30,y+128,x+200,y+128)
P=[(1,57),(2,57),(4,275),(8,712)]; q=[(x+44+(a-1)*20,y+126-b/712*70) for a,b in P]
for a,b in zip(q,q[1:]): f.line(*a,*b,"main",width=3)
f.text(q[-1][0]-8,q[-1][1]+2,"712ms",13,"main",True,anchor="end"); f.text(q[0][0]-4,q[0][1]-9,"57ms",13,"main",True)
f.note("상자와 화살표는 순서와 관계에만 써요. 크기와 시간은 길이로 보여줘요.")
f.save("assets/설명_규칙_그림_고르기.svg")

# 5. 6절의 예제 코드와 같은 그림
f = Figure("요청은 서버를 거쳐 데이터베이스에 닿아요", height=210, desc="앱, 서버, DB가 차례로 이어진 그림")
f.box(24, 64, 150, 60, "앱", sub="버튼을 누름", tone="main")
f.box(285, 64, 150, 60, "서버")
f.box(546, 64, 150, 60, "DB", tone="shared")
f.arrow(174, 94, 285, 94, "① 요청", tone="main")
f.arrow(435, 94, 546, 94, "② 조회", tone="main")
f.note("번호가 일어나는 순서예요.")
f.save("assets/설명_규칙_그림_예제.svg")
