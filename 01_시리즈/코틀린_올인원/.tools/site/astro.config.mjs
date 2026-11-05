// 학습 사이트 설정 (ADR-0001, ADR-0007). 원본은 Obsidian 노트(시리즈 폴더)이고, 사이트는 그것을 읽어 렌더링만 한다.
// GitHub Pages 주소: https://eom-tae-in.github.io/TaemuWiki/kotlin/  (SITE_BASE로 바꿀 수 있음)
import { defineConfig } from 'astro/config';
import starlight from '@astrojs/starlight';
import { unified } from '@astrojs/markdown-remark';
import path from 'node:path';
import remarkKai from './plugins/remark-kai.mjs';
import { notes, idFor, ROOT, BASE } from './plugins/notes.mjs';

// 사이드바: 노트가 있는 파트만, 영역별로 묶는다. 계획만 있는 노트는 본문 링크에서 "준비 중"으로 보인다.
function sidebar() {
  const { files, parts } = notes();
  const ids = new Set(files.map(idFor));
  const groups = [];
  let area = null;
  for (const p of parts) {
    const inPart = files.filter((f) => f.startsWith(`${p.nn}_`)).map(idFor).sort();
    if (!inPart.length) continue;
    if (p.area !== area) {
      area = p.area;
      groups.push({ label: area.replace(/_/g, ' '), items: [] });
    }
    const label = `${p.nn}. ${p.name.replace(/_/g, ' ')}`;
    groups.at(-1).items.push(p.nn === '00' ? { label, items: inPart.map((slug) => ({ slug })) } : { label, collapsed: false, items: inPart.map((slug) => ({ slug })) });
  }
  const practice = [...ids].filter((i) => i.startsWith('practice/') || i.startsWith('solutions/')).sort();
  if (practice.length) groups.push({ label: '실습', collapsed: true, items: practice.map((slug) => ({ slug })) });
  return [{ slug: 'index' }, ...groups];
}

export default defineConfig({
  site: 'https://eom-tae-in.github.io',
  base: BASE,
  trailingSlash: 'always',
  markdown: {
    processor: unified({ remarkPlugins: [remarkKai] }),
  },
  integrations: [
    starlight({
      title: '코틀린 올인원',
      description: '비전공자도 따라올 수 있게, 숙련자도 깊이 확인할 수 있게 — 코틀린 언어와 생태계 학습 노트 (TaemuWiki)',
      defaultLocale: 'root',
      locales: { root: { label: '한국어', lang: 'ko' } },
      markdown: { processedDirs: [ROOT] },
      customCss: ['./src/styles/kai.css'],
      head: [{ tag: 'script', attrs: { type: 'module', src: `${BASE}/viz/kt-viz.js` } }],
      social: [{ icon: 'github', label: 'GitHub', href: 'https://github.com/eom-tae-in/TaemuWiki' }],
      sidebar: sidebar(),
    }),
  ],
  vite: { server: { fs: { allow: [path.resolve(ROOT)] } } },
});
