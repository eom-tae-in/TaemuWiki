// 스택에 적힌 자리를 코틀린의 줄로 바꾼다. 실행: node where.mjs <.wasm.map> <0x로 시작하는 자리…>
import { readFileSync } from 'node:fs'
import { SourceMap } from 'node:module'
import { basename } from 'node:path'

// region where
const [mapFile, ...offsets] = process.argv.slice(2)
const map = new SourceMap(JSON.parse(readFileSync(mapFile, 'utf8')))

for (const offset of offsets) {
  const { originalSource, originalLine } = map.findEntry(0, Number(offset))
  console.log(offset, originalSource
    ? `${basename(originalSource)}:${originalLine + 1}`
    : '우리 코드가 아니에요')
}
// endregion
