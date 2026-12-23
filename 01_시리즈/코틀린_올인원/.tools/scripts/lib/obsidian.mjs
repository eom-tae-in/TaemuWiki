// Obsidian 문법(콜아웃, [[위키 링크]])을 mdast에서 다루는 공통 코드.
// 검사 도구와 사이트(remark 플러그인)가 같은 해석을 쓰도록 한곳에 둡니다.
import { toString } from 'mdast-util-to-string';

const CALLOUT_HEAD = /^\[!([A-Za-z][\w-]*)\]([+-]?)[ \t]?/;

/**
 * blockquote가 콜아웃이면 {type, fold, title(문자열), titleNodes, bodyNodes}를 돌려준다.
 * 첫 줄(첫 문단의 첫 줄바꿈 전)이 제목, 나머지가 본문입니다.
 */
export function parseCallout(bq) {
  if (bq?.type !== 'blockquote') return null;
  const first = bq.children[0];
  if (first?.type !== 'paragraph' || first.children[0]?.type !== 'text') return null;
  const head = first.children[0].value.match(CALLOUT_HEAD);
  if (!head) return null;
  const children = structuredClone(first.children);
  children[0] = { ...children[0], value: children[0].value.slice(head[0].length) };
  const titleNodes = [];
  const rest = [];
  let inTitle = true;
  for (const c of children) {
    if (!inTitle) { rest.push(c); continue; }
    if (c.type === 'text' && c.value.includes('\n')) {
      const i = c.value.indexOf('\n');
      if (i > 0) titleNodes.push({ ...c, value: c.value.slice(0, i) });
      const after = c.value.slice(i + 1);
      if (after) rest.push({ ...c, value: after });
      inTitle = false;
    } else if (c.type === 'break') {
      inTitle = false;
    } else {
      titleNodes.push(c);
    }
  }
  const bodyNodes = [];
  if (rest.length) bodyNodes.push({ type: 'paragraph', children: rest, position: first.position });
  bodyNodes.push(...bq.children.slice(1));
  return {
    type: head[1].toLowerCase(),
    fold: head[2] || null,
    title: toString({ type: 'paragraph', children: titleNodes }).trim(),
    titleNodes,
    bodyNodes,
  };
}

/** 위키 링크: [[대상]], [[대상|보이는 글자]], [[대상#제목]], ![[임베드]] */
export const WIKILINK_RE = /(!?)\[\[([^\[\]|#^\n]+)((?:#|\^)[^\[\]|\n]*)?(?:\\?\|([^\[\]\n]*))?\]\]/g;

export function findWikilinks(text) {
  const out = [];
  for (const m of text.matchAll(WIKILINK_RE)) {
    out.push({ raw: m[0], embed: m[1] === '!', target: m[2].trim(), anchor: m[3] ?? '', alias: m[4]?.trim() ?? null, index: m.index });
  }
  return out;
}

/** 노트에 끼워 넣은 그림 파일인가 (![[NN-MM_이름.svg]]) */
export const isFigure = (link) => link.embed && /\.(svg|png|webp)$/i.test(link.target);

/** front matter 값에 쓰인 "[[파일명]]" 하나를 파일명으로 */
export function unwrapWikilink(value) {
  const m = String(value).match(/^\[\[([^\]|#]+)(?:[|#][^\]]*)?\]\]$/);
  return m ? m[1].trim() : null;
}

/** 이 노드가 코드·링크 안에 있는지 */
const SKIP = new Set(['code', 'inlineCode', 'link', 'linkReference', 'html', 'yaml']);

/** 닫히지 않은 채 끝나는 "[[대상|글자…" — 뒤에 `코드`나 **강조**가 이어지는 위키 링크의 앞부분 */
const OPEN_WIKILINK_RE = /(!?)\[\[([^\[\]|#^\n]+)((?:#|\^)[^\[\]|\n]*)?\\?\|([^\[\]\n]*)$/;

/** `코드`가 섞여 쪼개진 위키 링크의 대상. 없으면 null */
export function openWikilinkTarget(value) {
  return value.match(OPEN_WIKILINK_RE)?.[2].trim() ?? null;
}

const text = (value) => ({ type: 'text', value });

/** 글자 노드 하나를 [글자, 위키 링크, 글자…]로 나눈다 */
function splitText(value) {
  const parts = [];
  let last = 0;
  for (const w of findWikilinks(value)) {
    if (w.index > last) parts.push(text(value.slice(last, w.index)));
    parts.push({ type: 'wikilink', link: w, label: w.alias ? [text(w.alias)] : null });
    last = w.index + w.raw.length;
  }
  if (last < value.length) parts.push(text(value.slice(last)));
  return parts;
}

/** 보이는 글자에 `코드`가 섞이면 파서가 링크를 여러 노드로 쪼갠다. 다시 한 덩어리로 묶는다 */
function joinSplitWikilinks(children) {
  const out = [];
  const queue = [...children];
  while (queue.length > 0) {
    const node = queue.shift();
    const open = node.type === 'text' ? node.value.match(OPEN_WIKILINK_RE) : null;
    const end = open ? queue.findIndex((n) => n.type === 'text' && n.value.includes(']]')) : -1;
    if (end < 0) { out.push(node); continue; }
    const closing = queue[end].value;
    const cut = closing.indexOf(']]');
    const label = [text(open[4]), ...queue.slice(0, end), text(closing.slice(0, cut))].filter((n) => n.type !== 'text' || n.value);
    if (open.index > 0) out.push(text(node.value.slice(0, open.index)));
    out.push({ type: 'wikilink', link: { embed: open[1] === '!', target: open[2].trim(), anchor: open[3] ?? '' }, label });
    queue.splice(0, end + 1, ...(cut + 2 < closing.length ? [text(closing.slice(cut + 2))] : []));
  }
  return out;
}

const labelHtml = (nodes) => nodes
  .map((n) => (n.type === 'inlineCode' ? `<code>${escapeHtml(n.value)}</code>` : n.children ? labelHtml(n.children) : escapeHtml(n.value ?? '')))
  .join('');

/**
 * remark 플러그인: 텍스트 속 [[위키 링크]]를 링크로 바꾼다.
 * resolve(target, link) → { href } | { html } | { missing: true, label? } | { external: true, label? }
 */
export function remarkWikilinks({ resolve }) {
  const render = ({ link, label }) => {
    const shown = label ?? [text(link.target.replace(/^\d\d-\d\d[a-z]?_/, '').replace(/_/g, ' '))];
    const r = resolve(link.target, link);
    if (r?.html) return { type: 'html', value: r.html };
    if (r?.href) {
      return { type: 'link', url: r.href + (link.anchor.startsWith('#') ? '#' + slugAnchor(link.anchor.slice(1)) : ''), children: shown };
    }
    const cls = r?.external ? 'kai-wikilink kai-wikilink--external' : 'kai-wikilink kai-wikilink--planned';
    const note = r?.external ? '위키 노트 (사이트에 없음)' : '준비 중';
    return { type: 'html', value: `<span class="${cls}" title="${note}">${labelHtml(shown)}</span>` };
  };
  const visit = (node) => {
    if (!node.children || SKIP.has(node.type)) return;
    node.children = joinSplitWikilinks(node.children)
      .flatMap((c) => (c.type === 'text' ? splitText(c.value) : [c]))
      .map((c) => {
        if (c.type === 'wikilink') return render(c);
        visit(c);
        return c;
      });
  };
  return visit;
}

const slugAnchor = (s) => s.trim().toLowerCase().replace(/\s+/g, '-');
export const escapeHtml = (s) => String(s).replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]);

/** 콜아웃 종류 → 사이트 표시 변형(Starlight aside 색) */
const VARIANT = {
  note: 'note', info: 'note', abstract: 'tip', summary: 'tip', tldr: 'tip', quote: 'note', cite: 'note',
  example: 'note', todo: 'note', success: 'tip', check: 'tip', done: 'tip', question: 'caution', help: 'caution',
  tip: 'tip', hint: 'tip', important: 'tip', warning: 'caution', caution: 'caution', attention: 'caution',
  danger: 'danger', error: 'danger', bug: 'danger', failure: 'danger', fail: 'danger', viz: 'note',
};

/**
 * remark 플러그인: Obsidian 콜아웃을 HTML(aside / details)로 바꾼다.
 * renderSpecial(callout) → mdast 노드 배열이면 그것으로 대체 (예: [!viz])
 */
export function remarkCallouts({ renderSpecial } = {}) {
  return (tree) => {
    const visit = (node) => {
      if (!node.children) return;
      node.children = node.children.flatMap((c) => {
        const co = parseCallout(c);
        if (!co) { visit(c); return [c]; }
        // 본문 안의 콜아웃(중첩)도 바꾼다
        const body = { type: 'root', children: co.bodyNodes };
        visit(body);
        co.bodyNodes = body.children;
        const special = renderSpecial?.(co);
        if (special) return special;
        const variant = VARIANT[co.type] ?? 'note';
        const cls = `starlight-aside starlight-aside--${variant} kai-callout kai-callout--${co.type}`;
        const title = { type: 'paragraph', data: { hName: co.fold ? 'summary' : 'p', hProperties: { className: ['starlight-aside__title', 'kai-callout__title'] } }, children: co.titleNodes.length ? co.titleNodes : [{ type: 'text', value: co.type }] };
        const content = { type: 'blockquote', data: { hName: 'div', hProperties: { className: ['starlight-aside__content'] } }, children: co.bodyNodes };
        return [{
          type: 'blockquote',
          data: { hName: co.fold ? 'details' : 'aside', hProperties: { className: cls.split(' '), ...(co.fold === '+' ? { open: true } : {}) } },
          children: [title, content],
        }];
      });
    };
    visit(tree);
  };
}
