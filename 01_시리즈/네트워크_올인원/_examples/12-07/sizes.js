// 사용: node sizes.js 파일   같은 파일을 여러 방법으로 줄여 크기와 시간을 보여 줘요
const z = require('zlib'), fs = require('fs');
const raw = fs.readFileSync(process.argv[2]);
const C = z.constants, br = q => ({ params: { [C.BROTLI_PARAM_QUALITY]: q } });
const zs = l => ({ params: { [C.ZSTD_c_compressionLevel]: l } });
const ways = {
  'gzip 1': b => z.gzipSync(b, { level: 1 }), 'gzip 6': b => z.gzipSync(b, { level: 6 }),
  'gzip 9': b => z.gzipSync(b, { level: 9 }),
  'zstd 3': b => z.zstdCompressSync(b, zs(3)), 'zstd 19': b => z.zstdCompressSync(b, zs(19)),
  'br 4': b => z.brotliCompressSync(b, br(4)), 'br 11': b => z.brotliCompressSync(b, br(11)),
};
console.log('원본'.padEnd(8), raw.length);
for (const [name, f] of Object.entries(ways)) {
  for (let i = 0; i < 5; i++) f(raw);                       // 몸풀기
  const t = process.hrtime.bigint(), n = 20; let out;
  for (let i = 0; i < n; i++) out = f(raw);
  const ms = Number(process.hrtime.bigint() - t) / 1e6 / n;
  console.log(name.padEnd(8), out.length, (raw.length / out.length).toFixed(1) + '배', ms.toFixed(2) + 'ms');
}
