// V39 코틀린 선언이 자바에서 보이는 모습 — 선언 한 줄마다 자바에서 쓰는 이름을 표로 보여준다.
// 이름과 모양은 바이트코드 스냅숏(kotlin-for-java.txt)에 있는지 빌드할 때 확인한다.
import type { SceneData, Scenario, TypesView } from '../../engine/types.ts';
import { codeBlock, hl, read, readSceneYml } from '../lib.ts';

const BOOKS = '_examples/java-interop/src/main/kotlin/interop/books';
const SNAPSHOT = '_examples/platform-jvm/bytecode-snapshots/2.5.0/kotlin-for-java.txt';

interface JavaRow { name: string; call: string; note: string; proof: string; fresh?: boolean }

const snapshot = read(SNAPSHOT);
function table(...rows: JavaRow[]): TypesView {
  for (const row of rows) if (!snapshot.includes(row.proof)) throw new Error(`스냅숏에 없습니다: ${row.proof}`);
  return {
    type: 'types',
    caption: '자바에서 보이는 모습',
    columns: ['코틀린에 적은 것', '자바에서 부르는 법', '까닭'],
    changedLabel: '새로 생김',
    rows: rows.map((row) => ({ name: row.name, type: row.call, note: row.note, changed: row.fresh })),
  };
}

const plainTitle: JavaRow = {
  name: 'fun shortTitle', call: 'TitlesKt.shortTitle(title, 5, "…")', note: '파일 이름 + Kt. 인자를 다 적는다',
  proof: 'shortTitle(java.lang.String, int, java.lang.String)',
};
const overloads = (fresh: boolean): JavaRow[] => [
  { name: 'fun shorten', call: 'BookTitles.shorten(title, 5, "…")', note: '@file:JvmName이 정한 이름', proof: 'shorten(java.lang.String, int, java.lang.String)' },
  { name: '@JvmOverloads', call: 'BookTitles.shorten(title, 5)', note: '맨 뒤를 뺀 것', proof: 'shorten(java.lang.String, int)', fresh },
  { name: '@JvmOverloads', call: 'BookTitles.shorten(title)', note: '뒤의 둘을 뺀 것', proof: 'shorten(java.lang.String)', fresh },
];

function topLevel(): Scenario {
  const plain = codeBlock(`${BOOKS}/Titles.kt`, 'plain');
  const friendly = codeBlock(`${BOOKS}/FriendlyTitles.kt`, 'friendly');
  return {
    id: 'top-level',
    label: '① 최상위 함수와 기본 인자',
    code: [plain, friendly],
    steps: [
      {
        caption: '클래스 밖의 함수예요. 자바에는 그런 것이 없어서 Titles.kt라는 파일 이름으로 TitlesKt 클래스가 생겨요.',
        highlights: [hl(plain, 'fun shortTitle')],
        view: table(plainTitle),
      },
      {
        caption: '자바에는 기본 인자도 없어요. 그래서 5와 "…"를 자바 쪽에서 적어야 해요.',
        highlights: [hl(plain, 'fun shortTitle')],
        view: table({ ...plainTitle, note: '하나만 넘기면 자바가 컴파일하지 않는다' }),
        predict: {
          question: '자바에서 TitlesKt.shortTitle("코틀린 이야기")라고 하나만 넘기면?',
          options: ['기본값이 채워져요', '컴파일되지 않아요'],
          answer: 1,
          explain: '자바에 보이는 메서드는 인자 세 개짜리 하나예요. 기본값은 코틀린 컴파일러만 채워 줘요.',
        },
      },
      {
        caption: '파일 맨 위에 @file:JvmName을 붙이면 클래스 이름이 BookTitles가 돼요. Kt가 사라져요.',
        highlights: [hl(friendly, '@file:JvmName'), hl(friendly, 'fun shorten', 'waiting')],
        view: table(overloads(false)[0]),
      },
      {
        caption: '@JvmOverloads는 뒤에서부터 인자를 뺀 메서드를 둘 더 만들어요. 이제 자바도 제목만 넘길 수 있어요.',
        highlights: [hl(friendly, '@JvmOverloads'), hl(friendly, 'fun shorten', 'waiting')],
        view: table(...overloads(true)),
        predict: {
          question: '가운데의 max만 빼고 shorten(title, "…")로 부를 수 있을까요?',
          options: ['네, 기본값이 있으니까요', '아니요, 뒤에서부터만 빼요'],
          answer: 1,
          explain: '생긴 것은 (String, int)와 (String) 둘이에요. 가운데만 뺀 모양은 만들지 않아요.',
        },
      },
    ],
  };
}

const property = (name: string, call: string, note: string, proof: string): JavaRow => ({ name, call, note, proof });
const title = property('val title', 'book.getTitle()', '필드는 private', 'getTitle()');
const stock = property('var stock', 'getStock(), setStock(3)', 'var라서 둘', 'setStock(int)');
const isNew = property('val isNew', 'book.isNew()', 'is로 시작하면 그대로', 'isNew()');
const constant = property('const val MAX_LOANS', 'Book.MAX_LOANS', '값이 박힌 static 필드', 'static final int MAX_LOANS');
const plainFunction = property('fun plain', 'Book.Companion.plain("코틀린")', 'companion도 객체다', 'interop.books.Book plain(java.lang.String)');
const staticFunction: JavaRow = { name: '@JvmStatic fun of', call: 'Book.of("코틀린")', note: 'Companion.of도 남는다', proof: 'static final interop.books.Book of(java.lang.String)', fresh: true };
const staticField: JavaRow = { name: '@JvmField val EMPTY', call: 'Book.EMPTY', note: '게터 없이 필드', proof: 'static final interop.books.Book EMPTY', fresh: true };

function members(): Scenario {
  const book = codeBlock(`${BOOKS}/Book.kt`, 'book');
  return {
    id: 'members',
    label: '② 프로퍼티와 companion',
    code: [book],
    steps: [
      {
        caption: '프로퍼티는 메서드로 보여요. val은 게터 하나, var는 게터와 세터예요. is로 시작하는 이름은 그대로 써요.',
        highlights: [hl(book, 'class Book')],
        view: table(title, stock, isNew),
      },
      {
        caption: 'companion의 함수예요. companion은 Companion이라는 객체라서 자바에서는 그 이름을 거쳐요.',
        highlights: [hl(book, 'companion object'), hl(book, 'fun plain')],
        view: table(plainFunction),
      },
      {
        caption: '@JvmStatic을 붙이면 Book에 static 메서드가 하나 더 생겨요.',
        highlights: [hl(book, '@JvmStatic'), hl(book, 'fun of')],
        view: table(plainFunction, staticFunction),
        predict: {
          question: '이제 Book.Companion.of("코틀린")은 어떻게 될까요?',
          options: ['없어져서 컴파일되지 않아요', '그대로 쓸 수 있어요'],
          answer: 1,
          explain: '원래 것은 그대로 두고 static 메서드를 더하는 거예요.',
        },
      },
      {
        caption: 'const val과 @JvmField는 필드로 보여요. 괄호 없이 읽어요.',
        highlights: [hl(book, 'const val MAX_LOANS'), hl(book, '@JvmField'), hl(book, 'val EMPTY')],
        view: table(constant, staticField),
      },
    ],
  };
}

export function build(): SceneData {
  const y = readSceneYml('plat-kotlin-from-java');
  return {
    id: y.id,
    code: y.code,
    title: y.title,
    kind: y.kind,
    learningGoal: y.learning_goal.trim(),
    model: y.model,
    modelNote: y.model_note.trim(),
    layers: [{ id: 'platform', label: '플랫폼 (JVM)' }],
    scenarios: [topLevel(), members()],
    verifiedWith: y.verified_with,
    sources: y.sources,
  };
}
