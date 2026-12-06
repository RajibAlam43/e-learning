type Locale = 'en' | 'bn'

export function resolveInitialLocale(
  savedLocale: string | undefined,
  country: string | null,
  acceptLanguage: string | null,
): Locale {
  if (savedLocale === 'en' || savedLocale === 'bn') return savedLocale

  const countryCode = country?.trim().toUpperCase()
  // Cloudflare uses XX for unknown countries and T1 for Tor traffic.
  if (countryCode && /^[A-Z]{2}$/.test(countryCode) && countryCode !== 'XX') {
    return countryCode === 'BD' ? 'bn' : 'en'
  }

  const preferred = (acceptLanguage ?? '').split(',').map(entry => {
    const [tag = '', ...parameters] = entry.trim().split(';')
    const locale = tag.toLowerCase().split('-')[0]
    const quality = parameters.find(parameter => /^\s*q\s*=/i.test(parameter))
    const weight = quality === undefined ? 1 : Number(quality.split('=')[1]?.trim())
    return { locale, weight }
  }).filter(({ locale, weight }) =>
    (locale === 'en' || locale === 'bn') && Number.isFinite(weight) && weight > 0 && weight <= 1,
  ).sort((a, b) => b.weight - a.weight)[0]

  return preferred?.locale === 'en' ? 'en' : 'bn'
}
