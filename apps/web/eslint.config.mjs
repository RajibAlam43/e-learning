import { defineConfig, globalIgnores } from 'eslint/config'
import nextVitals from 'eslint-config-next/core-web-vitals'
import nextTypeScript from 'eslint-config-next/typescript'

export default defineConfig([
  ...nextVitals,
  ...nextTypeScript,
  globalIgnores([
    "public/pdfjs/**",'.next/**', 'node_modules/**', 'src/types/api.ts', 'next-env.d.ts']),
])
