import { test } from 'node:test';
import assert from 'node:assert/strict';
import { displayFileName } from '../engine/file-name.ts';

test('이름이 하나뿐이면 파일 이름만 보인다', () => {
  assert.equal(displayFileName('lab/settings.gradle.kts', ['lab/settings.gradle.kts', 'lab/app/build.gradle.kts']), 'settings.gradle.kts');
});

test('같은 이름이 함께 나오면 폴더까지 보인다', () => {
  const files = ['lab/app/build.gradle.kts', 'lab/calendar/build.gradle.kts'];
  assert.deepEqual(files.map((f) => displayFileName(f, files)), ['app/build.gradle.kts', 'calendar/build.gradle.kts']);
});
