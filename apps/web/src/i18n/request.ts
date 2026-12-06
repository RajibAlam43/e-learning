import { getRequestConfig } from 'next-intl/server'
import { cookies, headers } from 'next/headers'
import en from '../../messages/en.json'
import bn from '../../messages/bn.json'
import { resolveInitialLocale } from '@/lib/initial-locale'

// Catalogs are imported statically rather than via `import(\`...${locale}.json\`)`.
// A template-literal import compiles to a dynamic-context module, which the dev
// server does not reliably invalidate — editing a catalog left the running
// process serving the previously-parsed messages and throwing MISSING_MESSAGE.
const MESSAGES = { en, bn } as const

export default getRequestConfig(async () => {
  const cookieStore = await cookies()
  const requestHeaders = await headers()
  const locale = resolveInitialLocale(
    cookieStore.get('locale')?.value,
    requestHeaders.get('cf-ipcountry'),
    requestHeaders.get('accept-language'),
  )

  return {
    locale,
    messages: MESSAGES[locale],
  }
})
