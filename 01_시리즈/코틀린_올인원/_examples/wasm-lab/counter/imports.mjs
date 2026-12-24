// .wasm 파일이 바깥에 무엇을 달라고 하는지 본다. 실행: node imports.mjs <.wasm 파일>
import { readFileSync } from 'node:fs'

// region imports
const file = readFileSync(process.argv[2])
const module = new WebAssembly.Module(file, {
  builtins: ['js-string'], importedStringConstants: "'",
})
for (const { module: place, name } of WebAssembly.Module.imports(module)) {
  console.log(place, name)
}
// endregion
