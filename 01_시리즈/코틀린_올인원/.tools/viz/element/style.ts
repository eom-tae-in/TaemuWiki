// 시각화 스타일. Starlight 사이트 안에서는 사이트의 색 변수를 따르고, 밖에서는 자체 값(밝은/어두운 모드)을 쓴다.
export const STYLE = `
:host {
  --bg: var(--sl-color-bg, #ffffff);
  --bg-soft: var(--sl-color-gray-7, #f4f5f7);
  --fg: var(--sl-color-text, #1b1d22);
  --muted: var(--sl-color-gray-3, #5a606b);
  --line: var(--sl-color-hairline, #d8dbe0);
  --accent: var(--sl-color-accent, #6b46c1);
  --active: #fff3bf;   --active-edge: #b38600;
  --waiting: #e7f0ff;  --waiting-edge: #3b6fd4;
  --error: #ffe3e3;    --error-edge: #c92a2a;
  --suspended: #e6f7ec; --suspended-edge: #2b8a3e;
  display: block; margin: 1.5rem 0; color: var(--fg); container-type: inline-size;
  font-family: var(--sl-font, system-ui, sans-serif); font-size: 0.95rem;
}
@media (prefers-color-scheme: dark) {
  :host {
    --bg: var(--sl-color-bg, #17181c); --bg-soft: var(--sl-color-gray-6, #23252b); --fg: var(--sl-color-text, #e7e8ea);
    --muted: var(--sl-color-gray-3, #a3a8b3); --line: var(--sl-color-hairline, #383b43);
    --active: #4a3f12; --waiting: #1d2c4a; --error: #4a1d1d; --suspended: #183824;
  }
}
:host-context([data-theme='dark']) {
  --active: #4a3f12; --waiting: #1d2c4a; --error: #4a1d1d; --suspended: #183824;
}
* { box-sizing: border-box; }
.viz { border: 1px solid var(--line); border-radius: 10px; background: var(--bg); padding: 0.75rem; outline: none; }
.viz:focus-visible { box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 45%, transparent); }
header { display: flex; flex-wrap: wrap; gap: 0.5rem 1rem; justify-content: space-between; align-items: center; }
.options { display: flex; flex-wrap: wrap; gap: 0.5rem 1rem; align-items: center; }
fieldset.layers { border: 0; padding: 0; margin: 0; display: flex; gap: 0.6rem; }
fieldset.layers legend { float: left; margin-right: 0.4rem; color: var(--muted); }
.badge { font-size: 0.75rem; border: 1px solid var(--line); border-radius: 999px; padding: 0 0.5rem; color: var(--muted); }
.scenario-note { color: var(--muted); margin: 0.4rem 0; min-height: 0; }
.scenario-note:empty { display: none; }
.body { display: grid; grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr); gap: 0.75rem; margin-top: 0.5rem; }
@container (max-width: 820px) { .body { grid-template-columns: minmax(0, 1fr); } }
.code-block { margin: 0 0 0.5rem; }
.code-block figcaption { font-size: 0.75rem; color: var(--muted); }
pre { margin: 0; background: var(--bg-soft); border-radius: 6px; padding: 0.4rem 0; overflow-x: auto; font-size: 0.8rem; line-height: 1.45; }
pre > div { display: flex; padding: 0 0.5rem; border-left: 3px solid transparent; }
pre .ln { width: 3.2em; flex: none; text-align: right; padding-right: 0.8em; color: var(--muted); user-select: none; white-space: nowrap; }
pre code { white-space: pre; font-family: var(--__sl-font-mono, ui-monospace, monospace); }
.hl-active { background: var(--active); border-left-color: var(--active-edge); }
.hl-waiting { background: var(--waiting); border-left-color: var(--waiting-edge); }
.hl-error { background: var(--error); border-left-color: var(--error-edge); }
.hl-suspended { background: var(--suspended); border-left-color: var(--suspended-edge); }
.view h4 { margin: 0.2rem 0 0.4rem; font-size: 0.85rem; color: var(--muted); }
table.types { width: 100%; border-collapse: collapse; font-size: 0.85rem; }
table.types caption { text-align: left; color: var(--muted); font-size: 0.8rem; padding-bottom: 0.3rem; }
table.types th, table.types td { border-bottom: 1px solid var(--line); padding: 0.3rem; text-align: left; vertical-align: top; }
tr.changed td:nth-child(2) { font-weight: 700; }
.diagnostic { margin-top: 0.6rem; border-left: 3px solid var(--error-edge); background: var(--error); padding: 0.4rem 0.6rem; border-radius: 4px; }
.diagnostic p { margin: 0.3rem 0; font-family: ui-monospace, monospace; font-size: 0.8rem; }
.memory { display: grid; grid-template-columns: 1fr 1fr; gap: 0.6rem; }
.frame, .obj { border: 1px solid var(--line); border-radius: 6px; padding: 0.35rem 0.5rem; margin-bottom: 0.4rem; background: var(--bg-soft); }
.frame.leaving { opacity: 0.55; border-style: dashed; }
.obj.highlight { border-color: var(--accent); box-shadow: 0 0 0 2px color-mix(in srgb, var(--accent) 30%, transparent); }
.frame-name, .obj-name { font-weight: 600; font-size: 0.85rem; }
.obj-id { font-family: ui-monospace, monospace; color: var(--accent); }
dl { margin: 0.2rem 0 0; } dl > div { display: flex; gap: 0.5rem; font-size: 0.82rem; } dt { min-width: 5.5em; } dd { margin: 0; }
.ref { color: var(--accent); font-family: ui-monospace, monospace; }
.note, .empty { color: var(--muted); font-size: 0.8rem; margin: 0.2rem 0; }
.lanes { display: grid; gap: 0.4rem; }
.lane { display: grid; grid-template-columns: 7em 1fr; gap: 0.2rem 0.5rem; border: 1px solid var(--line); border-radius: 6px; padding: 0.35rem 0.5rem; }
.lane-note { grid-column: 1 / -1; color: var(--muted); font-size: 0.8rem; }
.lane-running { background: var(--active); border-color: var(--active-edge); }
.lane-waiting { background: var(--waiting); border-color: var(--waiting-edge); }
.lane-suspended { background: var(--suspended); border-color: var(--suspended-edge); }
.lane-done { opacity: 0.7; }
.lanes-detail { display: grid; gap: 0.5rem; margin-top: 0.5rem; }
ol.log { margin: 0; padding-left: 1.4rem; font-size: 0.82rem; }
ol.log li.fresh { font-weight: 700; }
ol.log li.log-coroutine::marker { color: var(--suspended-edge); }
.machine { border: 1px dashed var(--line); border-radius: 6px; padding: 0.4rem 0.5rem; }
.machine .changed dd { font-weight: 700; }
.chain { font-size: 0.75rem; color: var(--muted); overflow-wrap: anywhere; }
.bars { margin: 0; }
.bars figcaption { font-size: 0.85rem; color: var(--muted); margin-bottom: 0.4rem; }
.bar-row { display: grid; grid-template-columns: 11em 1fr; align-items: center; gap: 0.5rem; margin-bottom: 0.4rem; }
.bar-row dt { min-width: 0; } .bar-row dd { display: flex; align-items: center; gap: 0.4rem; }
.bar { flex: none; height: 14px; background: var(--accent); border-radius: 0 4px 4px 0; }
.bar-value { white-space: nowrap; font-variant-numeric: tabular-nums; }
.bar-row.dim .bar { opacity: 0.35; } .bar-row.dim { color: var(--muted); }
.graph { margin: 0; }
.graph figcaption { font-size: 0.85rem; color: var(--muted); margin-bottom: 0.3rem; }
.graph svg { width: 100%; height: auto; max-height: 26rem; }
.graph text { fill: var(--fg); font: 600 13px var(--__sl-font-mono, ui-monospace, monospace); }
.graph rect { fill: var(--bg-soft); stroke: var(--line); }
.graph .edge { stroke: var(--muted); stroke-width: 1.2; opacity: 0.6; }
.graph .edge-path { stroke: var(--accent); stroke-width: 3; opacity: 1; }
.graph .tip path { fill: var(--muted); } .graph .tip-path path { fill: var(--accent); }
.graph .node-active rect { fill: var(--active); stroke: var(--active-edge); stroke-width: 2; }
.graph .node-path rect { stroke: var(--accent); stroke-width: 2; }
.graph .node-target rect { fill: var(--suspended); stroke: var(--suspended-edge); stroke-width: 2; }
.graph .node-blocked rect { fill: var(--error); stroke: var(--error-edge); stroke-width: 2; }
.caption { margin-top: 0.6rem; padding: 0.5rem 0.6rem; border-radius: 6px; background: var(--bg-soft); min-height: 2.6em; }
.step-no { font-weight: 700; color: var(--accent); margin-right: 0.3rem; }
.right { color: var(--suspended-edge); font-weight: 700; } .wrong { color: var(--error-edge); font-weight: 700; }
.predict { margin-top: 0.5rem; border: 2px solid var(--accent); border-radius: 6px; padding: 0.5rem 0.6rem; }
.predict p { margin: 0 0 0.4rem; }
.choices { display: flex; flex-wrap: wrap; gap: 0.4rem; }
.controls { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; margin-top: 0.6rem; }
button { font: inherit; border: 1px solid var(--line); background: var(--bg-soft); color: var(--fg); border-radius: 6px; padding: 0.25rem 0.6rem; cursor: pointer; min-width: 2.4rem; min-height: 2rem; }
button:hover:not(:disabled) { border-color: var(--accent); }
button:disabled { opacity: 0.45; cursor: default; }
button:focus-visible, select:focus-visible, input:focus-visible { outline: 2px solid var(--accent); outline-offset: 1px; }
select { font: inherit; background: var(--bg); color: var(--fg); border: 1px solid var(--line); border-radius: 6px; }
.scrub { flex: 1 1 8rem; min-width: 6rem; }
.counter { font-variant-numeric: tabular-nums; color: var(--muted); }
details.about { margin-top: 0.5rem; font-size: 0.85rem; color: var(--muted); }
.loading, .error { padding: 1rem; border: 1px dashed var(--line); border-radius: 8px; }
.error { color: var(--error-edge); }
@media (prefers-reduced-motion: no-preference) {
  .lane, .obj, .frame, pre > div { transition: background-color 160ms ease, opacity 160ms ease; }
}
`;
