// .tools/viz/dist(웹 컴포넌트와 장면 데이터)를 사이트의 public/viz로, 파트 폴더의 assets/ 그림을 public/figures로 복사한다. 먼저 npm run viz:build.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const from = path.resolve(here, '../../viz/dist');
const to = path.resolve(here, '../public/viz');
if (!fs.existsSync(path.join(from, 'kt-viz.js'))) {
  console.error('.tools/viz/dist가 없습니다. 먼저 npm run viz:build를 실행하세요.');
  process.exit(1);
}
fs.rmSync(to, { recursive: true, force: true });
fs.cpSync(from, to, { recursive: true });
console.log(`시각화 복사: ${path.relative(process.cwd(), to)}`);

const series = path.resolve(here, '../../..');
const figures = path.resolve(here, '../public/figures');
fs.rmSync(figures, { recursive: true, force: true });
fs.mkdirSync(figures, { recursive: true });
let count = 0;
for (const part of fs.readdirSync(series).filter((d) => /^\d\d_/.test(d))) {
  const assets = path.join(series, part, 'assets');
  if (!fs.existsSync(assets)) continue;
  for (const file of fs.readdirSync(assets)) {
    fs.copyFileSync(path.join(assets, file), path.join(figures, file));
    count++;
  }
}
console.log(`그림 복사: ${count}개`);
