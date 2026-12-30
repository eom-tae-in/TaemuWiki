"""27-13 앱의 주소. 값은 _examples/27-13에서 2026-12-25에 본 것이에요."""
from netfig import Net

f = Net("27-13", "대표", "같은 앱이 DB에 접속하면", 0, "ECS의 bridge 모드만 노드의 주소로 바뀌어 보이고, 나머지는 앱의 주소가 그대로 보여요")
f.grid(78, heads=["앱이 가진 주소", "DB가 본 주소"], rows=[("EC2", [("10.0.10.87", "main"), ("10.0.10.87", "main")]), ("ECS bridge", [("172.17.0.2", "rest"), ("10.0.10.22", "bad")]), ("ECS awsvpc", [("10.0.10.60", "main"), ("10.0.10.60", "main")]), ("EKS Pod", [("10.0.10.101", "main"), ("10.0.10.101", "main")])], x=160, w=536, h=40)
f.done()

f = Net("27-13", "보안_그룹", "보안 그룹이 감싸는 것", 0, "EKS의 기본은 노드째로 감싸서 두 Pod가 모두 DB에 닿아요. ECS의 awsvpc는 태스크마다 감싸요")
f.panel(24, 72, 320, 150, "EKS: 노드의 app-sg", "shared")
f.box(44, 112, 280, 92, "", tone="plain")
f.text(60, 134, "node-a", 14, "plain", True)
f.box(60, 146, 118, 44, "shop-1", tone="good")
f.box(190, 146, 118, 44, "batch-1", tone="good")
f.panel(376, 72, 152, 150, "ECS: task-sg", "main")
f.box(396, 122, 112, 52, "task-a", tone="good")
f.panel(544, 72, 152, 150, "ECS: batch-sg", "plan")
f.box(564, 122, 112, 52, "task-c", tone="bad")
f.text(184, 246, "둘 다 DB에 접속됨", 14, "good", True, "middle")
f.text(452, 246, "접속됨", 14, "good", True, "middle")
f.text(620, 246, "막힘", 14, "bad", True, "middle")
f.done()

f = Net("27-13", "밖으로", "shop-1이 부르면 상대가 보는 주소", 0, "VPC 안에서는 Pod의 주소, 이웃 VPC에서는 노드의 주소예요. 노드의 변환을 끄면 둘 다 Pod의 주소예요")
f.grid(78, heads=["기본", "노드의 변환을 끔"], rows=[("같은 VPC의 db", [("10.0.10.101", "main"), ("10.0.10.101", "main")]), ("이웃 VPC의 stats-1", [("10.0.10.21 (노드)", "shared"), ("10.0.10.101", "main")])], x=190, w=506, h=44)
f.done()

f = Net("27-13", "자리", "c5.large 한 대에 들어가는 수", 0, "ECS awsvpc는 태스크 2개, 트렁킹을 켜면 10개, EKS는 Pod 29개까지예요")
f.bars(74, [("ECS awsvpc", 2, "2개", "bad"), ("ECS, 트렁킹", 10, "10개", "shared"), ("EKS", 29, "29개", "good")], most=29, x=170, w=460, h=32, gap=12)
f.done()
