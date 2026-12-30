// 노트(Obsidian 문법)를 사이트용으로 바꾸는 remark 플러그인 (ADR-0007).
// - [[위키 링크]] → 사이트 주소. 계획에만 있는 노트는 "준비 중", 위키의 다른 노트는 글자로만
// - Obsidian 콜아웃 → 제목 달린 상자(aside), 접힌 콜아웃(-, +) → details
// - ![[그림.svg]] → <img> (그림은 copy-viz.mjs가 public/figures로 복사한다)
// - [!viz] 콜아웃 → <kt-viz> 웹 컴포넌트 + 접힌 단계별 설명
// - 본문 첫 H1 제거 (사이트는 front matter title로 제목을 그린다)
import fs from 'node:fs';
import path from 'node:path';
import { remarkCallouts, remarkWikilinks, escapeHtml, isFigure } from '../../scripts/lib/obsidian.mjs';
import { notes, ROOT, BASE } from './notes.mjs';

/** 그림의 <title>과 <desc>를 대체 글로 쓴다. SVG의 글은 이미 이스케이프돼 있어 속성을 끊는 따옴표만 더 바꾼다 */
function figureHtml(name, file) {
  const svg = fs.readFileSync(file, 'utf8');
  const inner = (tag) => (svg.match(new RegExp(`<${tag}[^>]*>([^<]*)</${tag}>`))?.[1] ?? '').replaceAll('"', '&quot;');
  return `<img class="kai-figure" src="${BASE}/figures/${encodeURIComponent(name)}" alt="${inner('title')} — ${inner('desc')}" loading="lazy" />`;
}

export default function remarkKai() {
  return (tree, file) => {
    const filePath = file.path ?? file.history?.[0];
    if (!filePath || !path.resolve(filePath).startsWith(ROOT + path.sep)) return;
    const { hrefByName, planned, vizByCode } = notes();

    const h1 = tree.children.findIndex((n) => n.type === 'heading' && n.depth === 1);
    if (h1 >= 0) tree.children.splice(h1, 1);

    remarkCallouts({
      renderSpecial(co) {
        if (co.type !== 'viz') return null;
        const code = co.title.match(/^(V\d\d)\b/)?.[1];
        const scene = vizByCode.get(code);
        if (!scene) return null;
        // 본문의 첫 문단(웹 링크)은 사이트에서는 필요 없으므로 빼고, 단계별 설명만 접어서 남긴다
        const fallback = co.bodyNodes.filter((n) => n.type === 'blockquote');
        const title = co.title.replace(/^V\d\d\s*·\s*/, '');
        return [
          { type: 'html', value: `<figure class="kai-viz"><kt-viz scene="${escapeHtml(scene.id)}"></kt-viz><figcaption>▶ ${escapeHtml(code)} · ${escapeHtml(title)}</figcaption></figure>` },
          ...fallback,
        ];
      },
    })(tree);

    remarkWikilinks({
      resolve(target, link) {
        if (isFigure(link)) return { html: figureHtml(target, path.join(path.dirname(filePath), 'assets', target)) };
        if (hrefByName.has(target)) return { href: hrefByName.get(target) };
        if (planned.has(target)) return { missing: true };
        return { external: true };
      },
    })(tree);
  };
}
export { BASE };
