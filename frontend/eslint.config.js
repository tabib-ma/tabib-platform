import js from '@eslint/js';
import globals from 'globals';
import reactHooks from 'eslint-plugin-react-hooks';
import reactRefresh from 'eslint-plugin-react-refresh';
import tseslint from 'typescript-eslint';

// Règles de nommage du front : CONTRIBUTING.md §4 (composants en PascalCase, hooks en useX).
export default tseslint.config(
  { ignores: ['dist', 'coverage', 'src/shared/api/generated'] },
  {
    extends: [js.configs.recommended, ...tseslint.configs.strict],
    files: ['**/*.{ts,tsx}'],
    languageOptions: { ecmaVersion: 2023, globals: globals.browser },
    plugins: { 'react-hooks': reactHooks, 'react-refresh': reactRefresh },
    rules: {
      ...reactHooks.configs.recommended.rules,
      'react-refresh/only-export-components': ['warn', { allowConstantExport: true }],
      'no-console': 'error',
      // Sécurité (doc §10) : pas de HTML brut, pas de jeton stocké dans le navigateur.
      'no-restricted-syntax': [
        'error',
        { selector: "JSXAttribute[name.name='dangerouslySetInnerHTML']", message: 'HTML brut interdit (XSS).' },
        { selector: "MemberExpression[object.name='localStorage']", message: 'Aucun jeton dans localStorage : access token en mémoire, refresh token en cookie HttpOnly.' },
        { selector: "MemberExpression[object.name='sessionStorage']", message: 'Aucun jeton dans sessionStorage.' },
      ],
      '@typescript-eslint/naming-convention': [
        'error',
        { selector: 'typeLike', format: ['PascalCase'] },
        { selector: 'variable', modifiers: ['const'], format: ['camelCase', 'PascalCase', 'UPPER_CASE'] },
        { selector: 'function', format: ['camelCase', 'PascalCase'] },
      ],
    },
  },
);
