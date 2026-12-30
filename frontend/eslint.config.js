import js from '@eslint/js'
import pluginVue from 'eslint-plugin-vue'
import globals from 'globals'

export default [
  { ignores: ['dist/**', 'node_modules/**', 'public/**'] },
  js.configs.recommended,
  ...pluginVue.configs['flat/essential'],
  {
    languageOptions: {
      globals: { ...globals.browser }
    },
    rules: {
      'no-unused-vars': ['warn', { args: 'none', caughtErrors: 'none' }],
      'vue/multi-word-component-names': 'off',
      // 从 strongly-recommended 中挑选与可维护性相关、不制造纯格式噪音的规则
      'vue/attributes-order': 'warn',
      'vue/require-default-prop': 'warn',
      'vue/require-prop-types': 'warn',
      'vue/no-template-shadow': 'warn',
      'vue/no-v-html': 'off'
    }
  }
]
