// 순수 렌더러: 상태 → HTML 문자열. 같은 함수를 브라우저(웹 컴포넌트)와 Node(정적 대체본 생성)에서 쓴다.
import type { CodeBlock, BarsView, GraphView, Highlight, LanesView, MemoryView, TypesView, View } from './types.ts';
import { displayFileName } from './file-name.ts';

export const esc = (s: string) =>
  s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

const KIND_LABEL: Record<Highlight['kind'], string> = {
  active: '실행 중',
  waiting: '호출 안에서 대기',
  error: '컴파일 오류',
  suspended: '멈춘 지점',
};

/** 코드 패널. 강조 줄은 색과 함께 기호(▶ ⏸ ✕ ⋯)로도 표시해 색에만 의존하지 않는다. */
export function renderCode(blocks: CodeBlock[], highlights: Highlight[]): string {
  const mark: Record<Highlight['kind'], string> = { active: '▶', waiting: '⋯', error: '✕', suspended: '⏸' };
  const files = blocks.map((b) => b.file);
  return blocks
    .map((b) => {
      const rows = b.lines
        .map((text, i) => {
          const line = b.startLine + i;
          const h = highlights.find((x) => x.file === b.file && x.line === line);
          const cls = h ? ` class="hl hl-${h.kind}"` : '';
          const label = h ? ` aria-label="${line}행 — ${KIND_LABEL[h.kind]}"` : '';
          return `<div${cls}${label}><span class="ln" aria-hidden="true">${h ? mark[h.kind] : ''}${line}</span><code>${esc(text) || ' '}</code></div>`;
        })
        .join('');
      return `<figure class="code-block"><figcaption>${esc(displayFileName(b.file, files))}</figcaption><pre>${rows}</pre></figure>`;
    })
    .join('');
}

const TYPES_COLUMNS = ['식', '타입', '이유'];
const typesChangedLabel = (v: TypesView) => v.changedLabel ?? '좁혀짐';

function renderTypes(v: TypesView): string {
  const rows = v.rows
    .map(
      (r) => `<tr class="${r.changed ? 'changed' : ''}"><th scope="row"><code>${esc(r.name)}</code></th><td><code>${esc(r.type)}</code>${r.changed ? ` <span class="badge">${esc(typesChangedLabel(v))}</span>` : ''}</td><td>${esc(r.note ?? '')}</td></tr>`,
    )
    .join('');
  const diag = v.diagnostic
    ? `<div class="diagnostic" role="note"><strong>✕ 컴파일 오류 <code>${esc(v.diagnostic.name)}</code></strong><p lang="en">${esc(v.diagnostic.message)}</p><small>Kotlin ${esc(v.diagnostic.compiler)} 컴파일러의 실제 메시지</small></div>`
    : '';
  return `<table class="types"><caption>${esc(v.caption ?? '이 줄에서 컴파일러가 아는 타입')}</caption><thead><tr>${(v.columns ?? TYPES_COLUMNS).map((c) => `<th scope="col">${esc(c)}</th>`).join('')}</tr></thead><tbody>${rows}</tbody></table>${diag}`;
}

function renderMemory(v: MemoryView): string {
  const frames = v.frames.length
    ? v.frames
        .map(
          (f) => `<div class="frame${f.leaving ? ' leaving' : ''}"><div class="frame-name">${esc(f.name)}${f.leaving ? ' <span class="badge">반환 → 사라짐</span>' : ''}</div>${
            f.vars.length
              ? `<dl>${f.vars.map((x) => `<div><dt><code>${esc(x.name)}</code></dt><dd>${x.ref ? `<span class="ref" data-ref="${esc(x.ref)}">→ ${esc(x.ref)}</span>` : `<code>${esc(x.value)}</code>`}</dd></div>`).join('')}</dl>`
              : '<p class="empty">(지역 변수 없음)</p>'
          }</div>`,
        )
        .join('')
    : '<p class="empty">(호출 중인 함수 없음)</p>';
  const heap = v.heap.length
    ? v.heap
        .map(
          (o) => `<div class="obj${o.highlight ? ' highlight' : ''}" data-id="${esc(o.id)}"><div class="obj-name"><span class="obj-id">${esc(o.id)}</span> ${esc(o.label)}</div>${o.fields.length ? `<dl>${o.fields.map((x) => `<div><dt><code>${esc(x.name)}</code></dt><dd>${x.ref ? `<span class="ref" data-ref="${esc(x.ref)}">→ ${esc(x.ref)}</span>` : `<code>${esc(x.value)}</code>`}</dd></div>`).join('')}</dl>` : ''}${o.note ? `<p class="note">${esc(o.note)}</p>` : ''}</div>`,
        )
        .join('')
    : '<p class="empty">(없음)</p>';
  return `<div class="memory"><section aria-label="호출 스택"><h4>호출 스택 <small>(위가 가장 최근)</small></h4>${frames}</section><section aria-label="함수 밖에 남는 것"><h4>함수 밖에 남는 것</h4>${heap}</section></div>`;
}

const LANE_STATE: Record<LanesView['lanes'][number]['state'], string> = {
  running: '▶ 실행 중',
  idle: '대기',
  waiting: '⋯ 호출 안에서 기다림',
  suspended: '⏸ 멈춤',
  done: '✓ 끝남',
};

function renderLanes(v: LanesView): string {
  const lanes = v.lanes
    .map((l) => `<div class="lane lane-${l.state}"><div class="lane-name">${esc(l.label)}</div><div class="lane-state">${esc(l.stateText ?? LANE_STATE[l.state])}</div>${l.note ? `<div class="lane-note">${esc(l.note)}</div>` : ''}</div>`)
    .join('');
  const title = esc(v.logTitle ?? '출력');
  const entries = v.log?.length
    ? `<ol class="log">${v.log.map((x) => `<li class="log-${esc(x.actor)}${x.fresh ? ' fresh' : ''}">${esc(x.text)}</li>`).join('')}</ol>`
    : `<p class="empty">(아직 없음)</p>`;
  const log = v.log ? `<section aria-label="${title}"><h4>${title}</h4>${entries}</section>` : '';
  const m = v.machine
    ? `<div class="machine"><h4>${esc(v.machine.title)}</h4><dl>${v.machine.fields.map((f) => `<div class="${f.changed ? 'changed' : ''}"><dt><code>${esc(f.name)}</code></dt><dd><code>${esc(f.value)}</code></dd></div>`).join('')}</dl>${v.machine.chain?.length ? `<p class="chain">continuation 사슬: ${v.machine.chain.map((c) => `<code>${esc(c)}</code>`).join(' → ')}</p>` : ''}${v.machine.note ? `<p class="note">${esc(v.machine.note)}</p>` : ''}</div>`
    : '';
  return `<div class="lanes">${lanes}</div><div class="lanes-detail">${log}${m}</div>`;
}

const NODE_MARK: Record<NonNullable<GraphView['rows'][number][number]['state']>, string> = { active: '▶ ', path: '· ', target: '✓ ', blocked: '✕ ' };
const NODE_STATE: Record<NonNullable<GraphView['rows'][number][number]['state']>, string> = { active: '출발', path: '지나감', target: '닿음', blocked: '갈 수 없음' };
const textWidth = (s: string) => [...s].reduce((n, c) => n + (c.charCodeAt(0) > 0x2000 ? 13 : 8), 0);

function renderGraph(v: GraphView): string {
  const rowGap = 62;
  const boxHeight = 28;
  const width = 440;
  const height = v.rows.length * rowGap - (rowGap - boxHeight) + 12;
  const spot = new Map<string, { x: number; y: number; w: number }>();
  v.rows.forEach((row, r) => row.forEach((n, i) => {
    spot.set(n.id, { x: width * (n.x ?? (i + 0.5) / row.length), y: 6 + r * rowGap, w: textWidth((n.state ? NODE_MARK[n.state] : '') + n.label) + 20 });
  }));
  const lines = v.edges.map((e) => {
    const a = spot.get(e.from)!;
    const b = spot.get(e.to)!;
    return `<line class="edge${e.state ? ` edge-${e.state}` : ''}" x1="${a.x}" y1="${a.y}" x2="${b.x}" y2="${b.y + boxHeight + 3}" marker-end="url(#${e.state ? 'tip-path' : 'tip'})"/>`;
  }).join('');
  const boxes = v.rows.flat().map((n) => {
    const p = spot.get(n.id)!;
    return `<g class="node${n.state ? ` node-${n.state}` : ''}"><rect x="${p.x - p.w / 2}" y="${p.y}" width="${p.w}" height="${boxHeight}" rx="6"/><text x="${p.x}" y="${p.y + 19}" text-anchor="middle">${esc((n.state ? NODE_MARK[n.state] : '') + n.label)}</text></g>`;
  }).join('');
  const tip = (id: string, size: number) => `<marker id="${id}" class="${id}" viewBox="0 0 8 8" refX="7" refY="4" markerWidth="${size}" markerHeight="${size}" orient="auto"><path d="M0 0 L8 4 L0 8 z"/></marker>`;
  return `<figure class="graph"><figcaption>${esc(v.title)}</figcaption><svg viewBox="0 0 ${width} ${height}" role="img" aria-label="${esc(graphText(v))}"><defs>${tip('tip', 7)}${tip('tip-path', 4)}</defs>${lines}${boxes}</svg>${v.note ? `<p class="note">${esc(v.note)}</p>` : ''}</figure>`;
}

function graphText(v: GraphView): string {
  const label = new Map(v.rows.flat().map((n) => [n.id, n.label]));
  const walked = v.edges.filter((e) => e.state === 'path').map((e) => `${label.get(e.from)} → ${label.get(e.to)}`);
  const marked = v.rows.flat().filter((n) => n.state).map((n) => `${n.label}(${NODE_STATE[n.state!]})`);
  return [`${v.title}.`, marked.length ? `표시된 상자: ${marked.join(', ')}.` : '', walked.length ? `지나간 화살표: ${walked.join(', ')}.` : ''].filter(Boolean).join(' ');
}

const barValue = (value: number, unit: string) => `${value.toLocaleString('ko-KR')}${unit}`;

function renderBars(v: BarsView): string {
  const longest = Math.max(...v.bars.map((b) => b.value));
  const rows = v.bars
    .map((b) => `<div class="bar-row${b.dim ? ' dim' : ''}"><dt>${esc(b.label)}</dt><dd><span class="bar" style="width:${Math.max(0.5, (b.value / longest) * 70).toFixed(1)}%"></span><span class="bar-value">${esc(barValue(b.value, v.unit))}</span></dd></div>`)
    .join('');
  return `<figure class="bars"><figcaption>${esc(v.title)}</figcaption><dl>${rows}</dl>${v.note ? `<p class="note">${esc(v.note)}</p>` : ''}</figure>`;
}

export function renderView(v: View): string {
  switch (v.type) {
    case 'types': return renderTypes(v);
    case 'memory': return renderMemory(v);
    case 'lanes': return renderLanes(v);
    case 'graph': return renderGraph(v);
    case 'bars': return renderBars(v);
  }
}

/** 정적 대체본(텍스트)용: 보기를 Markdown 표·목록으로 */
export function viewToMarkdown(v: View): string {
  switch (v.type) {
    case 'types': {
      const rows = v.rows.map((r) => `| \`${r.name}\` | \`${r.type}\`${r.changed ? ` (${typesChangedLabel(v)})` : ''} | ${r.note ?? ''} |`).join('\n');
      const diag = v.diagnostic ? `\n\n> ✕ 컴파일 오류 \`${v.diagnostic.name}\` (Kotlin ${v.diagnostic.compiler}): ${v.diagnostic.message}` : '';
      return `| ${(v.columns ?? TYPES_COLUMNS).join(' | ')} |\n|---|---|---|\n${rows}${diag}`;
    }
    case 'memory': {
      const f = v.frames.map((x) => `- 프레임 \`${x.name}\`${x.leaving ? ' (반환 → 사라짐)' : ''}: ${x.vars.map((y) => `\`${y.name}\` = ${y.ref ? '→ ' + y.ref : y.value}`).join(', ') || '(없음)'}`).join('\n');
      const h = v.heap.map((o) => `- ${o.id} ${o.label}: ${o.fields.map((y) => `\`${y.name}\` = ${y.ref ? '→ ' + y.ref : y.value}`).join(', ')}${o.note ? ` — ${o.note}` : ''}`).join('\n');
      return `호출 스택:\n${f || '- (없음)'}\n\n함수 밖에 남는 것:\n${h || '- (없음)'}`;
    }
    case 'lanes': {
      const l = v.lanes.map((x) => `- ${x.label}: ${x.stateText ?? LANE_STATE[x.state]}${x.note ? ` (${x.note})` : ''}`).join('\n');
      const m = v.machine ? `\n\n${v.machine.title}: ${v.machine.fields.map((f) => `\`${f.name}\`=${f.value}`).join(', ')}` : '';
      return `${l}${m}`;
    }
    case 'bars': return `| ${v.title} | 값 |\n|---|---|\n${v.bars.map((b) => `| ${b.label} | ${barValue(b.value, v.unit)} |`).join('\n')}${v.note ? `\n\n${v.note}` : ''}`;
    case 'graph': {
      const label = new Map(v.rows.flat().map((n) => [n.id, n.label]));
      const rows = v.rows.map((row) => `- ${row.map((n) => `\`${n.label}\`${n.state ? ` (${NODE_STATE[n.state]})` : ''}`).join(', ')}`).join('\n');
      const edges = v.edges.map((e) => `\`${label.get(e.from)}\` → \`${label.get(e.to)}\``).join(', ');
      return `${v.title} (위에서 아래로):\n${rows}\n\n화살표: ${edges}${v.note ? `\n\n${v.note}` : ''}`;
    }
  }
}
