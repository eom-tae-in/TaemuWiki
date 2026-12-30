// 화면이 비어 있으면 틀을 그리고 API를 불러 채워요. 이미 채워져 있으면 버튼만 살려요
async function show(id) {
  const bike = await fetch('/api/bikes/' + id).then(r => r.json());
  const h1 = document.createElement('h1'); h1.setAttribute('elementtiming', 'bike'); h1.textContent = bike.name;
  document.querySelector('main').replaceChildren(h1);
}
if (!document.querySelector('main')) {
  document.body.innerHTML = '<header elementtiming=frame>자전거 가게</header><main></main>';
  show(location.pathname.split('/').pop());
}
performance.mark('ready');          // 이때부터 버튼이 눌려요
