"""46장: 이벤트의 모양을 바꿀 때 옛 소비자와 새 소비자가 무엇을 읽나. 큐에 남은 옛 이벤트도 있어요."""
import json, pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from table import flush

#region reader
def old(e):                          # 옛 소비자는 minutes만 알아요
    return f"{e['minutes']}분"

def strict(e):                       # 새 필드만 읽는 성급한 새 소비자
    return f"{e['seconds'] // 60}분"

def new(e):                          # 새 필드가 없으면 옛 필드로 읽어요
    return f"{e['seconds'] // 60}분" if 'seconds' in e else f"{e['minutes']}분"
#endregion reader

SHAPES = {                                                                  # 7분 탄 이용 R1이 끝났다는 이벤트 E1
    '옛 모양': {'id': 'E1', 'ride': 'R1', 'minutes': 7},
    '필드를 더함': {'id': 'E1', 'ride': 'R1', 'minutes': 7, 'seconds': 420},
    '이름을 바꿈': {'id': 'E1', 'ride': 'R1', 'seconds': 420},
    '뜻만 바꿈 (분→초)': {'id': 'E1', 'ride': 'R1', 'minutes': 420},
}

def read(f, e):
    try: return f(json.loads(json.dumps(e)))
    except KeyError as x: return f'오류 ({x.args[0]} 없음)'

if __name__ == '__main__':
    print('7분 탄 이용을 몇 분으로 읽나'); print()
    flush([['이벤트의 모양', '옛 소비자', '새 필드만 읽는 소비자', '둘 다 아는 새 소비자']] + [[n, *(read(f, e) for f in (old, strict, new))] for n, e in SHAPES.items()])
