'use client'

import { useEffect, useState } from 'react'
import Image from 'next/image'
import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { X } from 'lucide-react'
import { useAuthStore } from '@/store/auth.store'
import { useCartStore } from '@/store/cart.store'
import { useCartCheckout } from '@/hooks/useCartCheckout'
import { LegalAgreement } from '@/components/auth/LegalAgreement'

export default function CartPage() {
  const t = useTranslations('checkout')
  const tc = useTranslations('cartPage')
  const { items, hasHydrated, removeItem } = useCartStore()
  const user = useAuthStore((s) => s.user)

  const [checkoutMethod, setCheckoutMethod] = useState<'email' | 'phone'>('email')
  const [fullName, setFullName] = useState('')
  const [identifier, setIdentifier] = useState('')
  const [agreedToTerms, setAgreedToTerms] = useState(false)

  useEffect(() => {
    if (user) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setFullName(user.fullName || '')
      setIdentifier(user.email || user.phone || '')
    }
  }, [user])

  const { handleCheckout, processing } = useCartCheckout({ items, fullName, identifier, channel: checkoutMethod, agreedToTerms })

  const knownTotal = items.reduce((sum, item) => sum + (item.priceBdt ?? 0), 0)
  const hasUnknownPrice = items.some((item) => item.priceBdt == null)

  if (!hasHydrated) {
    return <main className="bg-white"><div className="container mx-auto px-5 py-20" /></main>
  }

  if (items.length === 0) {
    return (
      <main className="bg-white">
        <div className="container mx-auto flex flex-col items-center gap-4 px-5 py-20 text-center">
          <h1 className="font-heading text-2xl font-semibold text-[#1c3873]">{tc('emptyTitle')}</h1>
          <p className="font-sans text-base text-[#5e5f5c]">{tc('emptyDescription')}</p>
          <div className="flex gap-3">
            <Link href="/courses" className="inline-flex h-11 items-center justify-center rounded-md border border-[#3b82f64c] bg-white px-5 font-sans text-sm font-semibold text-[#3b82f6] no-underline hover:bg-blue-50">{tc('browseCourses')}</Link>
            <Link href="/programs" className="inline-flex h-11 items-center justify-center rounded-md border border-[#3b82f64c] bg-white px-5 font-sans text-sm font-semibold text-[#3b82f6] no-underline hover:bg-blue-50">{tc('browsePrograms')}</Link>
          </div>
        </div>
      </main>
    )
  }

  return (
    <main className="bg-white">
      <div className="flex flex-col min-[936px]:flex-row">
        {/* Left — checkout form */}
        <div className="flex-1 bg-white flex flex-col items-start py-12 px-[128px] max-[750px]:px-16 max-[675px]:py-[31px] max-[450px]:px-5 gap-6 min-w-0 min-[936px]:min-w-[468px]">
          <h2 className="m-0 self-stretch text-[32px] tracking-[-1px] leading-8 font-medium font-heading text-[#49608f] max-[450px]:text-[19px] max-[450px]:leading-[19px] max-[750px]:text-[26px] max-[750px]:leading-[26px]">
            {t('title')}
          </h2>

          <div className="self-stretch rounded-lg bg-[#e8ebf1] flex items-center justify-center p-1 gap-3 max-[675px]:flex-wrap">
            <button type="button" onClick={() => setCheckoutMethod('email')} className={`flex-1 rounded-[4px] flex items-center justify-center p-2 min-w-[144px] transition-colors duration-200 cursor-pointer text-[14px] leading-[150%] font-sans ${checkoutMethod === 'email' ? 'bg-[#1c3873] text-white hover:bg-[#425e99]' : 'bg-transparent text-[#49608f]'}`}>{t('emailTab')}</button>
            <button type="button" onClick={() => setCheckoutMethod('phone')} className={`flex-1 rounded-[4px] flex items-center justify-center p-2 min-w-[144px] transition-colors duration-200 cursor-pointer text-[14px] leading-[150%] font-sans ${checkoutMethod === 'phone' ? 'bg-[#1c3873] text-white hover:bg-[#425e99]' : 'bg-transparent text-[#49608f]'}`}>{t('phoneTab')}</button>
          </div>

          <section className="self-stretch flex flex-col items-start gap-6 text-[16px] text-[#1b1c1a] font-sans">
            <div className="self-stretch flex flex-col items-start gap-4">
              <div className="self-stretch flex flex-col items-start gap-2">
                <label className="leading-6 font-medium"><span>{t('fullName')} </span><span className="text-[#ef4444]">*</span></label>
                <div className="self-stretch h-[52px] rounded-[4px] border border-[#e5e5e5] overflow-hidden flex items-start pt-[15px] px-[17px] pb-3">
                  <input type="text" aria-label={t('fullName')} value={fullName} onChange={(e) => setFullName(e.target.value)} className="w-full border-none outline-none text-[14px] bg-transparent leading-[150%] text-[#5e5f5c] text-left p-0 font-sans" />
                </div>
              </div>
              <div className="self-stretch flex flex-col items-start gap-2">
                <div className="leading-6 font-medium"><span>{checkoutMethod === 'email' ? t('email') : t('phone')} </span><span className="text-[#ef4444]">*</span></div>
                <div className="self-stretch h-[52px] rounded-[4px] border border-[#e5e5e5] overflow-hidden flex items-start pt-[15px] px-[17px] pb-3">
                  <input type={checkoutMethod === 'email' ? 'email' : 'tel'} aria-label={checkoutMethod === 'email' ? t('email') : t('phone')} value={identifier} onChange={(e) => setIdentifier(e.target.value)} className="w-full border-none outline-none text-[14px] bg-transparent leading-[150%] text-[#5e5f5c] text-left p-0 font-sans" />
                </div>
              </div>
            </div>
            <LegalAgreement checked={agreedToTerms} onChange={setAgreedToTerms} />
          </section>
        </div>

        {/* Right — cart review */}
        <div className="flex-1 bg-[#f5f5f5] flex flex-col items-center py-12 px-[128px] max-[750px]:px-16 max-[675px]:py-[31px] max-[450px]:px-5 gap-6 min-w-0 min-[936px]:min-w-[468px]">
          <h2 className="m-0 self-stretch text-[32px] tracking-[-1px] leading-8 font-medium font-heading text-[#49608f] max-[450px]:text-[19px] max-[450px]:leading-[19px] max-[750px]:text-[26px] max-[750px]:leading-[26px]">{t('reviewCart')}</h2>

          <section className="self-stretch flex flex-col gap-3">
            {items.map((item) => (
              <div key={`${item.itemType}-${item.id}`} className="flex items-center gap-3 rounded-lg bg-white p-4 shadow-[0px_6px_15px_-2px_rgba(16,24,40,0.08)]">
                <div className="relative h-14 w-20 shrink-0 overflow-hidden rounded-md bg-[#e8ebf1]">
                  {item.thumbnailUrl && <Image src={item.thumbnailUrl} alt={item.title} fill className="object-cover" sizes="80px" />}
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate font-heading text-base text-[#1c3873]">{item.title}</p>
                  <p className="font-sans text-sm text-[#917400]">{item.priceBdt != null ? `${item.priceBdt.toLocaleString()} BDT` : tc('priceAtCheckout')}</p>
                </div>
                <button type="button" onClick={() => removeItem(item.itemType, item.id)} aria-label={`${tc('remove')}: ${item.title}`} className="shrink-0 rounded-md p-2 text-[#5e5f5c] hover:bg-[#f5f5f5]"><X className="h-4 w-4" /></button>
              </div>
            ))}
          </section>

          <div className="self-stretch flex flex-col gap-3 text-right">
            <div className="self-stretch flex items-center justify-between gap-5"><span className="leading-[150%] text-[#6b7280]">{t('subtotal')}</span><span className="leading-5 font-semibold text-[#49608f]">{knownTotal.toLocaleString()} BDT{hasUnknownPrice ? '+' : ''}</span></div>
            {hasUnknownPrice && <p className="text-xs text-[#6b7280]">{tc('priceAtCheckoutNote')}</p>}
          </div>

          <div className="self-stretch flex flex-col items-center justify-center gap-2 text-[#5e5f5c]">
            <button type="button" onClick={() => handleCheckout('SSLCOMMERZ')} disabled={processing} className="self-stretch h-11 py-2.5 px-5 rounded-[6px] flex items-center justify-center gap-2 cursor-pointer transition-all duration-200 hover:shadow-lg hover:scale-[1.01] text-[#1d4ed8] bg-white font-sans disabled:opacity-60 disabled:cursor-not-allowed disabled:hover:scale-100" style={{ boxShadow: '0px 1px 0px rgba(255,255,255,0.8) inset, 0px 1px 2px rgba(0,0,0,0.05), 0px 3px 8px rgba(0,0,0,0.08)' }}>
              <Image src="/images/sslcommerz.png" alt="SSL Commerz" width={96} height={24} className="h-6 w-auto" />
              <span className="text-base leading-6 font-semibold">{processing ? t('processing') : t('payWithSSL')}</span>
            </button>
            <button type="button" onClick={() => handleCheckout('BKASH')} disabled={processing} className="self-stretch h-11 py-2.5 px-5 rounded-[6px] flex items-center justify-center gap-2 cursor-pointer transition-all duration-200 hover:shadow-lg hover:scale-[1.01] text-[#e2136e] bg-white font-sans disabled:opacity-60 disabled:cursor-not-allowed disabled:hover:scale-100" style={{ boxShadow: '0px 1px 0px rgba(255,255,255,0.8) inset, 0px 1px 2px rgba(0,0,0,0.05), 0px 3px 8px rgba(0,0,0,0.08)' }}>
              <Image src="/images/bkash.png" alt="bKash" width={96} height={24} className="h-6 w-auto" />
              <span className="text-base leading-6 font-semibold">{processing ? t('processing') : t('payWithBkash')}</span>
            </button>
          </div>

          <div className="self-stretch flex items-center justify-center gap-2">
            <Image src="/images/icon-lock.png" alt="" width={16} height={16} className="h-4 w-4" />
            <span className="text-sm leading-5 font-medium text-[#1b1c1a] font-sans">{t('secureCheckout')}</span>
          </div>
        </div>
      </div>
    </main>
  )
}
