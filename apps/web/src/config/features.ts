// Public UI flags are embedded by Next.js at build time. Only literal "true" enables them.
export const features = {
  googleSignIn: process.env.NEXT_PUBLIC_ENABLE_GOOGLE_SIGN_IN === 'true',
  bkash: process.env.NEXT_PUBLIC_ENABLE_BKASH === 'true',
  zoom: process.env.NEXT_PUBLIC_ENABLE_ZOOM === 'true',
}

export const checkoutProviders: ('SSLCOMMERZ' | 'BKASH')[] = features.bkash
  ? ['SSLCOMMERZ', 'BKASH'] : ['SSLCOMMERZ']

export const liveClassProviders: { value: 'ZOOM' | 'GOOGLE_MEET' | 'TEAMS' | 'OTHER'; label: string }[] = [
  ...(features.zoom ? [{ value: 'ZOOM' as const, label: 'Zoom' }] : []),
  { value: 'GOOGLE_MEET', label: 'Google Meet' },
  { value: 'TEAMS', label: 'Microsoft Teams' },
  { value: 'OTHER', label: 'Other' },
]
