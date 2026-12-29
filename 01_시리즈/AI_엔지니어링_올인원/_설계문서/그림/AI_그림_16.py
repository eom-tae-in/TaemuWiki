from ai_fig import Fig

f = Fig("요청은 형식, 엔진, 계산을 차례로 지나요", "Agent API의 JSON이 API 서버, 템플릿과 토크나이저, 엔진, GPU를 지나고 체크포인트 파일은 엔진이 시작할 때 읽는 그림")
f.box(24, 85, 116, 58, "Agent API", tone="rest")
f.box(204, 64, 356, 82, "", tone="main")
f.text(218, 84, "vllm serve", 13, "main", True, code=True)
f.box(218, 92, 90, 44, "API 서버", sub="형식", tone="plain", size=14); f.box(326, 92, 108, 44, "토크나이저", sub="글을 번호로", tone="plain", size=14); f.box(452, 92, 94, 44, "엔진", sub="요청 묶기", tone="plan", size=14)
f.box(616, 85, 80, 58, "GPU", sub="계산", tone="good")
f.arrow(140, 114, 218, 114, "JSON", tone="rest"); f.arrow(308, 114, 326, 114); f.arrow(434, 114, 452, 114); f.arrow(546, 114, 616, 114, tone="good")
f.box(412, 196, 174, 48, "체크포인트 파일", sub="Qwen3-1.7B", tone="shared")
f.arrow(499, 196, 499, 136, "시작할 때 한 번", tone="shared")
f.y = 256
f.done("AI-16_한눈에_보기")

f = Fig("모델은 숫자와 설계도이고 프로그램은 없어요", "모델 파일의 가중치 4.06GB, 설계도 config.json, 토크나이저, 채팅 템플릿과 실행 프로그램이 없다는 표")
f.rows([["가중치", "*.safetensors", "4.06GB"], ["설계도", "config.json", "726B"], ["글자와 번호의 규칙", "tokenizer.json", "11.4MB"], ["채팅 템플릿", "tokenizer_config.json", "9.7KB"], ["실행 프로그램", "", "없음"]],
       [220, 292, 160], head=["들어 있는 것", "파일", "크기"], tones={4: "bad"}, h=36, gap=7, code=(1,))
f.done("AI-16_모델_파일")

f = Fig("같은 숫자가 파일에 두 번 들어 있어요", "파일의 숫자 20억 개에서 입력 임베딩과 출력층이 함께 쓰는 3억 개를 한 번만 세면 17억 개인 막대")
f.bars([("파일에 적힌 수", 2.0317, "rest", "20.3억"), ("한 번만 세면", 1.7206, "good", "17.2억")], 2.0317, label_w=140, value_w=90)
f.done("AI-16_1.7B")

f = Fig("셋 중 하나만 어긋나도 도구 호출이 글로 나와요", "tools가 템플릿을 거쳐 글이 되고, 모델이 tool_call 글을 쓰고, 해석기가 JSON으로 옮기는 그림")
f.flow([("템플릿", "tools → 글", "main"), ("모델", "<tool_call> 글", "plan"), ("해석기", "글 → tool_calls", "good")], h=60)
f.done("AI-16_도구_호출의_세_층")

f = Fig("띄운 뒤 2분이 넘어서야 요청을 받았어요", "vllm serve를 실행하고 약 136초 뒤에 첫 요청을 받은 시간 막대")
f.lanes([("서버", [(0, 136, "모델 적재와 준비", "shared"), (136, 180, "응답", "good")])], 0, 180, ticks=((0, "실행"), (136, "136초")), label_w=60, h=44)
f.done("AI-16_준비_시간")

f = Fig("모양이 같아도 기본값은 달라요", "같은 요청을 보내도 Ollama는 문맥 4k, vLLM은 설정한 8192로 다르게 다뤄 긴 약관이 한쪽에서만 틀리는 그림")
f.pairs([
    ("개발, Ollama", "기본 문맥 길이 4k", "긴 약관을\n틀림", "bad"),
    ("운영, vLLM", "--max-model-len 8192", "긴 약관도\n읽음", "good"),
], heads=("서버", "문맥 길이", "같은 요청의 결과"), words=True)
f.done("AI-16_다른_기본값")

f = Fig("낮에만 바쁘면 겨우 본전이에요", "하루 3만 6천 건일 때 외부 API와 자체 서빙이 똑같이 하루 72,000원인 막대")
f.bars([("외부 API", 72000, "main", "72,000원"), ("자체, 낮 10시간", 30000, "good", "30,000원"), ("자체, 밤 14시간", 42000, "bad", "42,000원, 요청 0건")], 72000, label_w=150, value_w=160)
f.done("AI-16_하루_비용")
