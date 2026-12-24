const { defineConfig, globalIgnores } = require('eslint/config');
const expoConfig = require('eslint-config-expo/flat');

module.exports = defineConfig([
  expoConfig,
  {
    files: ['src/**/*.{ts,tsx}'],
    rules: {
      // 패키지 이름으로 불러오면 개발 서버와 테스트가 아이콘 전체를 읽어 크게 느려진다
      '@typescript-eslint/no-restricted-imports': [
        'error',
        {
          paths: [
            {
              name: 'lucide-react-native',
              message: "'lucide-react-native/icons/<이름>'에서 하나씩 불러온다.",
              allowTypeImports: true,
            },
          ],
        },
      ],
    },
  },
  { files: ['jest.setup.js'], languageOptions: { globals: { jest: 'readonly' } } },
  globalIgnores(['.expo/**', 'dist/**', 'android/**', 'ios/**', 'expo-env.d.ts']),
]);
