import assert from 'node:assert/strict';
import { test } from 'node:test';
// @ts-expect-error 타입 선언이 없는 공용 스크립트
import { remarkWikilinks } from '../../scripts/lib/obsidian.mjs';

const text = (value: string) => ({ type: 'text', value });
const code = (value: string) => ({ type: 'inlineCode', value });

function convert(...children: object[]) {
  const tree = { type: 'root', children: [{ type: 'paragraph', children }] };
  remarkWikilinks({ resolve: (target: string) => (target === '준비중' ? { missing: true } : { href: `/${target}/` }) })(tree);
  return (tree.children[0] as { children: object[] }).children;
}

test('위키 링크: 보이는 글자에 `코드`가 섞여도 링크 하나가 된다', () => {
  assert.deepEqual(convert(text('나무는 [[26-03_Job|'), code('Job'), text(']]으로, [[25-01|중단]]도')), [
    text('나무는 '),
    { type: 'link', url: '/26-03_Job/', children: [code('Job')] },
    text('으로, '),
    { type: 'link', url: '/25-01/', children: [text('중단')] },
    text('도'),
  ]);
});

test('위키 링크: 이어지는 두 링크 모두 `코드`가 섞여도 나뉜다', () => {
  assert.deepEqual(convert(text('[[가|'), code('a'), text(' 함수]], [[나|두 '), code('b'), text(']]')), [
    { type: 'link', url: '/가/', children: [code('a'), text(' 함수')] },
    text(', '),
    { type: 'link', url: '/나/', children: [text('두 '), code('b')] },
  ]);
});

test('위키 링크: 아직 없는 노트는 코드 모양을 살려 표시한다', () => {
  assert.deepEqual(convert(text('[[준비중|'), code('a<b>'), text(']]')), [
    { type: 'html', value: '<span class="kai-wikilink kai-wikilink--planned" title="준비 중"><code>a&lt;b&gt;</code></span>' },
  ]);
});
