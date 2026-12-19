# Règles de nommage ESLint pour le front

À ajouter dans `frontend/eslint.config.js` (typescript-eslint) :

```js
{
  rules: {
    '@typescript-eslint/naming-convention': ['error',
      { selector: 'default', format: ['camelCase'] },
      { selector: 'variable', format: ['camelCase', 'UPPER_CASE', 'PascalCase'] }, // PascalCase : composants
      { selector: 'function', format: ['camelCase', 'PascalCase'] },
      { selector: 'typeLike', format: ['PascalCase'] },
      { selector: 'interface', format: ['PascalCase'], custom: { regex: '^I[A-Z]', match: false } },
      { selector: 'objectLiteralProperty', format: null },
      { selector: 'import', format: null },
    ],
    'react/no-danger': 'error',              // pas de dangerouslySetInnerHTML
    'no-console': ['error', { allow: ['warn', 'error'] }],
    'no-restricted-globals': ['error', 'localStorage', 'sessionStorage'], // tokens et données de santé
  },
}
```

Hooks : un hook commence par `use` (règle `react-hooks/rules-of-hooks`).
Fichiers : composants en `PascalCase.tsx`, le reste en `camelCase.ts`, dossiers de feature en `kebab-case`.
