// 시각화 짝·버전 기준선·계획 레지스트리 무결성 검사
import fs from 'node:fs';
import { abs, listNotes, loadDoc, plan, readYaml, REG } from '../lib/repo.mjs';

/** 노트의 viz와 장면의 docs(노트 id)가 서로를 가리키는지 */
export function checkViz() {
  const errors = [];
  const warnings = [];
  const vizPlan = readYaml(`${REG}/viz-plan.yml`).scenes;
  const planIds = new Set(vizPlan.map((s) => s.id));
  const scenes = new Map();
  for (const dir of fs.readdirSync(abs('.tools/viz/scenes'), { withFileTypes: true })) {
    if (!dir.isDirectory()) continue;
    const f = `.tools/viz/scenes/${dir.name}/scene.yml`;
    if (!fs.existsSync(abs(f))) { errors.push(`${f}가 없습니다`); continue; }
    const s = readYaml(f);
    if (s.id !== dir.name) errors.push(`${f} id(${s.id})가 폴더 이름과 다릅니다`);
    const p = vizPlan.find((x) => x.id === s.id);
    if (!p) errors.push(`${f} viz-plan.yml에 없는 장면입니다`);
    else if (p.code !== s.code) errors.push(`${f} code(${s.code})가 계획(${p.code})과 다릅니다`);
    for (const k of ['learning_goal', 'docs', 'data', 'kind']) if (!s[k]) errors.push(`${f} ${k}가 필요합니다`);
    scenes.set(s.id, s);
  }
  const notes = listNotes().map(loadDoc).filter((d) => d.fm);
  const byId = new Map(notes.map((d) => [d.fm.id, d]));
  for (const d of notes) {
    for (const v of d.fm.viz ?? []) {
      const s = scenes.get(v);
      if (!s) { (planIds.has(v) ? warnings : errors).push(`${d.path} 시각화 ${v}가 ${planIds.has(v) ? '아직 만들어지지 않았습니다' : '계획에도 없습니다'}`); continue; }
      if (!s.docs.includes(d.fm.id)) errors.push(`${d.path} 장면 ${v}의 scene.yml docs에 ${d.fm.id}가 없습니다`);
    }
  }
  for (const [id, s] of scenes) {
    for (const noteId of s.docs) {
      const d = byId.get(noteId);
      if (!d) { if (!plan().byId.has(noteId)) errors.push(`.tools/viz/scenes/${id} docs의 ${noteId}가 계획에 없습니다`); continue; }
      if (!(d.fm.viz ?? []).includes(id)) errors.push(`.tools/viz/scenes/${id}가 ${noteId}를 가리키지만 노트의 viz에 ${id}가 없습니다`);
    }
  }
  return { errors, warnings };
}

/** 레지스트리 versions.yml과 _examples/gradle/libs.versions.toml 비교 */
export function checkVersions() {
  const errors = [];
  const v = readYaml(`${REG}/versions.yml`);
  const toml = fs.readFileSync(abs('_examples/gradle/libs.versions.toml'), 'utf8');
  const get = (k) => toml.match(new RegExp(`^${k}\\s*=\\s*"([^"]+)"`, 'm'))?.[1];
  for (const k of ['kotlin', 'kotlinx-coroutines', 'kotlinx-serialization', 'kotlinx-datetime', 'junit', 'jdk']) {
    if (String(v[k]) !== get(k)) errors.push(`버전 불일치 ${k}: versions.yml=${v[k]}, libs.versions.toml=${get(k)}`);
  }
  return { errors, warnings: [] };
}

/** 계획 레지스트리 자체의 무결성 */
export function checkPlan() {
  const errors = [];
  const P = plan();
  const ids = new Set();
  const files = new Set();
  for (const d of P.docs) {
    if (!/^\d\d-\d\d[a-z]?$/.test(d.id)) errors.push(`plan.yml id 형식 오류: ${d.id}`);
    if (ids.has(d.id)) errors.push(`plan.yml id 중복: ${d.id}`);
    if (files.has(d.file)) errors.push(`plan.yml file 중복: ${d.file}`);
    ids.add(d.id);
    files.add(d.file);
    if (!d.file.startsWith(d.id + '_')) errors.push(`plan.yml file이 id로 시작하지 않습니다: ${d.file}`);
    if (/[#^\[\]|\\/:*?"<>]/.test(d.file)) errors.push(`plan.yml file에 쓸 수 없는 문자: ${d.file}`);
    if (!P.partByNN.has(d.id.slice(0, 2))) errors.push(`plan.yml 파트가 parts.yml에 없습니다: ${d.id}`);
  }
  return { errors, warnings: [] };
}
