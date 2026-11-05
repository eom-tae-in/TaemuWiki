// 노트 모음: 시리즈 폴더(01_시리즈/코틀린_올인원)의 홈·파트 노트·실습을 그대로 읽는다 (ADR-0007).
// 주소는 파일 이름의 번호로 정한다: 11-04_스마트_캐스트.md → /11-04/
import { defineCollection } from 'astro:content';
import { glob } from 'astro/loaders';
import { docsSchema } from '@astrojs/starlight/schema';
// @ts-ignore — 같은 저장소의 ESM 도우미
import { ROOT, PATTERNS, idFor } from '../plugins/notes.mjs';

export const collections = {
  docs: defineCollection({
    loader: glob({ pattern: PATTERNS, base: ROOT, generateId: ({ entry }) => idFor(entry) }),
    schema: docsSchema(),
  }),
};
