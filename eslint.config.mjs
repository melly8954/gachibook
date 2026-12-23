// 공통 패키지와 저장소 스크립트용 설정. 웹과 앱은 각 폴더의 eslint.config가 맡는다.
import js from '@eslint/js';
import globals from 'globals';
import tseslint from 'typescript-eslint';

export default tseslint.config(
  // openapi-typescript 생성 파일
  { ignores: ['packages/api-types/src/schema.ts'] },
  js.configs.recommended,
  tseslint.configs.recommended,
  { files: ['scripts/**/*.mjs'], languageOptions: { globals: globals.node } },
);
