import { createRequire } from 'node:module'
import { cpSync, mkdirSync } from 'node:fs'
import { dirname, join } from 'node:path'

const require = createRequire(import.meta.url)
const pdfPackage = require.resolve('pdfjs-dist/package.json', { paths: [dirname(require.resolve('react-pdf'))] })
const { version } = require(pdfPackage)
const source = dirname(pdfPackage)
const target = join(import.meta.dirname, '../public/pdfjs', version)
mkdirSync(target, { recursive: true })
cpSync(join(source, 'build/pdf.worker.min.mjs'), join(target, 'pdf.worker.min.mjs'))
for (const directory of ['cmaps', 'standard_fonts', 'wasm', 'iccs']) {
  cpSync(join(source, directory), join(target, directory), { recursive: true })
}
