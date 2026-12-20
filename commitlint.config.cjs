// Conventional Commits avec scope obligatoire (voir CONTRIBUTING.md §2)
const scopes = ['gateway', 'discovery', 'config', 'auth', 'doctor', 'appointment', 'notification',
  'assistant', 'starter', 'frontend', 'infra', 'contracts', 'docs', 'ci'];

module.exports = {
  extends: ['@commitlint/config-conventional'],
  rules: {
    'type-enum': [2, 'always', ['feat', 'fix', 'refactor', 'test', 'docs', 'ci', 'chore', 'perf', 'revert']],
    'scope-enum': [2, 'always', scopes],
    'scope-empty': [2, 'never'],
    'subject-case': [2, 'always', 'lower-case'],
    'subject-full-stop': [2, 'never', '.'],
    'header-max-length': [2, 'always', 72],
    'body-max-line-length': [1, 'always', 100],
  },
};
