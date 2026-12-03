import type { Metadata } from 'next'
import { NextIntlClientProvider } from 'next-intl'
import { getLocale, getMessages } from 'next-intl/server'
import { Providers } from '@/providers'
import { APP_CONFIG } from '@/config/app.config'
import { FloatingWhatsAppButton } from '@/components/shared/FloatingWhatsAppButton'
import { ReloadScrollReset } from '@/components/shared/ReloadScrollReset'
import './globals.css'

export const metadata: Metadata = {
  title: {
    default: APP_CONFIG.name,
    template: `%s | ${APP_CONFIG.name}`,
  },
  description: APP_CONFIG.description,
  metadataBase: new URL(APP_CONFIG.url),
  openGraph: {
    type: 'website',
    siteName: APP_CONFIG.name,
    locale: 'bn_BD',
    title: APP_CONFIG.name,
    description: APP_CONFIG.description,
    images: [
      {
        url: '/images/hero-bg.png',
        width: 1440,
        height: 897,
        alt: APP_CONFIG.name,
      },
    ],
  },
  twitter: {
    card: 'summary_large_image',
    title: APP_CONFIG.name,
    description: APP_CONFIG.description,
    images: ['/images/hero-bg.png'],
  },
  robots: {
    index: true,
    follow: true,
  },
}

export default async function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode
}>) {
  const locale = await getLocale()
  const messages = await getMessages()

  return (
    <html lang={locale} className="h-full antialiased" data-scroll-behavior="smooth">
      <body className="min-h-full flex flex-col bg-background text-foreground">
        <NextIntlClientProvider messages={messages}>
          <Providers><ReloadScrollReset />{children}<FloatingWhatsAppButton /></Providers>
        </NextIntlClientProvider>
      </body>
    </html>
  )
}
