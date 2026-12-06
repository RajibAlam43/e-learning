'use client'

import { checkoutProviders } from '@/config/features'

import { useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocale, useTranslations } from 'next-intl'
import { useRouter } from 'next/navigation'
import Image from 'next/image'
import Link from 'next/link'
import { ArrowLeft, LockKeyhole, X } from 'lucide-react'
import { useAuthStore } from '@/store/auth.store'
import { useCartStore } from '@/store/cart.store'
import { checkoutService } from '@/services/checkout.service'
import type { Purchase } from '@/services/checkout.service'
import { paymentService } from '@/services/payment.service'
import { InlineAuthentication } from '@/components/auth/InlineAuthentication'
import { EnrollmentCoverageNote } from '@/components/academic/EnrollmentCoverageNote'
import { LegalAgreement } from '@/components/auth/LegalAgreement'

export function Checkout({ purchase: supplied }: { purchase?: Purchase }) {
  const t = useTranslations('purchase')
  const locale = useLocale()
  const router = useRouter()
  const client = useQueryClient()
  const { user, isSessionReady } = useAuthStore()
  const cart = useCartStore()
  const [agreed, setAgreed] = useState(false)
  const [busy, setBusy] = useState(false)
  const [provider, setProvider] = useState<'SSLCOMMERZ' | 'BKASH'>('SSLCOMMERZ')
  const [error, setError] = useState('')
  const flight = useRef(false)
  const purchase: Purchase = supplied ?? { items: cart.items.map(item => item.itemType === 'COURSE' ? { itemType: 'COURSE', courseId: item.id } : { itemType: 'COLLECTION', collectionId: item.id }) }
  const valid = !!purchase.semesterId || !!purchase.items?.length
  const ready = !!supplied || cart.hasHydrated
  const quote = useQuery({ queryKey: ['checkout-quote', purchase, isSessionReady ? user?.id ?? 'guest' : 'guest'], queryFn: () => checkoutService.quote(purchase, isSessionReady && !!user), enabled: ready && valid, staleTime: 0, retry: false })
  const setup = useQuery({ queryKey: ['account-setup', user?.id], queryFn: checkoutService.setup, enabled: isSessionReady && !!user, retry: false })
  const data = quote.data
  const coursesOnly = !!data && data.items.length > 0 && data.items.every(item => item.itemType === 'COURSE')
  const issues = [...(data?.errors ?? []), ...(data?.items.filter(item => item.error).map(item => `${item.title}: ${item.error}`) ?? [])]
  const coveredAmount = data?.items.filter(item => item.coverage?.type === 'PROGRAM' || item.coverage?.type === 'SEMESTER').reduce((sum, item) => sum + item.discountAmount, 0) ?? 0
  const purchaseDiscount = (data?.totalDiscount ?? 0) - coveredAmount
  const authenticatedQuote = !!user && !!data?.personalized
  const canPay = isSessionReady && !!user && setup.data?.complete && authenticatedQuote && !!data && !quote.isFetching && !issues.length && agreed && !busy
  const money = (amount: number) => `${new Intl.NumberFormat(locale, { maximumFractionDigits: 2 }).format(amount)} BDT`

  function goBack() {
    if (window.history.length > 1) { router.back(); return }
    const item = data?.items[0]
    router.push(purchase.semesterId ? '/student/enrollment' : item?.slug ? `${item.itemType === 'COLLECTION' ? '/programs' : '/courses'}/${item.slug}` : '/courses')
  }

  function keepSelectedCourses() {
    for (const item of data?.items ?? []) {
      if (item.itemType !== 'COURSE') continue
      cart.addItem({ itemType: 'COURSE', id: item.id, title: item.title, slug: item.slug ?? '', priceBdt: item.originalPrice, thumbnailUrl: item.thumbnailUrl })
    }
  }

  async function pay(provider: 'BKASH' | 'SSLCOMMERZ') {
    if (!canPay || flight.current || !data) return
    flight.current = true; setBusy(true); setError('')
    let leaving = false
    try {
      const order = await checkoutService.create(purchase, data.totalAmount)
      if (!order.orderId) throw new Error(t('checkoutFailed'))
      try { sessionStorage.setItem('checkout-purchase', JSON.stringify({ orderId: order.orderId, items: purchase.items ?? [] })) } catch { /* Cart persistence is optional. */ }
      if (order.status === 'PAID') { router.push(`/payment/result?orderId=${encodeURIComponent(order.orderId)}`); leaving = true; return }
      const response = await paymentService.initiatePayment(order.orderId, { provider })
      const target = response.redirectUrl || response.paymentUrl
      if (!target) throw new Error(t('checkoutFailed'))
      const url = new URL(target, window.location.origin)
      if (url.protocol !== 'https:' && !(url.protocol === 'http:' && url.origin === window.location.origin)) throw new Error(t('checkoutFailed'))
      window.location.assign(url.toString()); leaving = true
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : t('checkoutFailed'))
      await client.invalidateQueries({ queryKey: ['checkout-quote'] })
    } finally { if (!leaving) { flight.current = false; setBusy(false) } }
  }

  return <main className="bg-white text-[#1b1c1a]">
    <div className="mx-auto max-w-3xl px-5 py-8 sm:px-8 sm:py-12">
      <header>
        <button type="button" onClick={goBack} className="mb-4 inline-flex min-h-11 items-center gap-2 text-sm font-medium text-[#80674a] transition-colors hover:text-[#1c3873]"><ArrowLeft className="h-4 w-4" />{t('back')}</button>
        <h1 className="font-heading text-3xl font-medium text-[#1c3873]">{t('checkoutTitle')}</h1>
      </header>
      <aside aria-label={t('summary')} className="mt-7 min-w-0 rounded-lg bg-[#f5f5f5] px-5 py-6 sm:px-8">
        <h2 className="font-heading text-2xl font-medium text-[#49608f]">{t('summary')}</h2>
        {!ready || quote.isPending && valid ? <p role="status" className="mt-6 text-sm text-[#5e5f5c]">{t('pricing')}</p> : !valid ? <div className="mt-6 grid gap-4"><p>{t('emptyCart')}</p><Link href="/courses" className="inline-flex min-h-11 items-center text-[#1c3873] underline">{t('browse')}</Link></div> : quote.isError ? <div role="alert" className="mt-6 grid gap-3 text-sm text-red-800"><p>{quote.error.message}</p>{!supplied && <p>{t('separatePurchases')}</p>}<button type="button" onClick={() => quote.refetch()} className="min-h-11 justify-self-start underline">{t('retry')}</button>{!supplied && cart.items.map(item => <button key={item.id} type="button" onClick={() => cart.removeItem(item.itemType, item.id)} className="min-h-11 text-left underline">{t('removeNamed', { title: item.title })}</button>)}</div> : data && <>
          <ul className="mt-6 divide-y divide-[#e5e7eb] rounded-lg bg-white px-5">{data.items.map(item => <li key={item.id} className="flex items-start gap-4 py-5">
            {item.thumbnailUrl && <div className="relative h-16 w-20 shrink-0 overflow-hidden rounded-sm"><Image src={item.thumbnailUrl} fill sizes="80px" className="object-cover" alt="" /></div>}
            <div className="min-w-0 flex-1"><p className="font-heading text-lg text-[#1c3873]">{item.title}</p><p className="mt-1 text-xs text-[#5e5f5c]">{t(item.itemType === 'SEMESTER' ? 'semesterPurchase' : item.itemType === 'COLLECTION' ? 'programPurchase' : 'coursePurchase')}</p><p className="mt-3 font-semibold text-[#80674a]">{money(item.finalPrice)}</p>{item.coverage?.type !== 'PAYMENT' && <EnrollmentCoverageNote coverage={item.coverage} price={item.finalPrice} />}{item.discountAmount > 0 && !item.coverage?.enrollmentId && <p className="mt-1 text-xs text-[#5e5f5c]">{t('previousCreditDiscount', { amount: money(item.discountAmount) })}</p>}</div>
            {!supplied && <button type="button" aria-label={t('removeNamed', { title: item.title })} onClick={() => cart.removeItem(item.itemType === 'COLLECTION' ? 'COLLECTION' : 'COURSE', item.id)} disabled={busy} className="flex h-11 w-11 shrink-0 items-center justify-center rounded-md text-[#5e5f5c] hover:bg-[#f5f9ff]"><X className="h-4 w-4" /></button>}
          </li>)}</ul>
          <dl className="mt-6 grid gap-4 border-b border-[#d4d4d4] pb-6 text-sm"><div className="flex justify-between gap-3"><dt className="text-[#5e5f5c]">{t('subtotal')}</dt><dd className="font-semibold text-[#49608f]">{money(data.subtotal)}</dd></div>{coveredAmount > 0 && <div className="flex justify-between gap-3"><dt className="text-[#5e5f5c]">{t('enrollmentCoverage')}</dt><dd className="font-semibold text-[#49608f]">−{money(coveredAmount)}</dd></div>}{purchaseDiscount > 0 && <div className="flex justify-between gap-3"><dt className="text-[#5e5f5c]">{t('discount')}</dt><dd className="font-semibold text-[#49608f]">−{money(purchaseDiscount)}</dd></div>}<div className="flex justify-between gap-3 text-lg font-semibold text-[#1c3873]"><dt>{t('total')}</dt><dd>{money(data.totalAmount)}</dd></div></dl>
          {quote.isFetching && <p role="status" className="mt-3 text-sm text-[#5e5f5c]">{t('pricing')}</p>}
        </>}
        <p className="mt-7 flex items-center gap-2 text-xs text-[#5e5f5c]"><LockKeyhole className="h-4 w-4" />{t('securePayment')}</p>
      </aside>
      {coursesOnly && <Link href="/courses" onClick={event => { if (busy) event.preventDefault(); else keepSelectedCourses() }} aria-disabled={busy} className="mt-5 inline-flex min-h-11 items-center justify-center rounded-md bg-[#1c3873] px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-[#152b59] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1c3873] aria-disabled:pointer-events-none aria-disabled:opacity-50">{t('addMoreCourses')}</Link>}
      <section className="min-w-0 py-8 sm:py-10">
        <div className="grid gap-3" aria-live="polite">
          {issues.length > 0 && <div role="alert" className="rounded-md bg-red-50 p-4 text-sm leading-6 text-red-800"><p className="font-semibold">{t('resolveAccess')}</p><ul className="mt-2 list-disc space-y-2 pl-5">{data?.errors.map(issue => <li key={issue}>{issue}</li>)}{data?.items.filter(item => item.error).map(item => <li key={item.id}>{item.title}: {item.accessUrl ? item.error?.replace(/ Open My (Courses|Programs)\.$/, '') : item.error}{item.accessUrl && <> <Link className="underline underline-offset-4" href={item.accessUrl.startsWith('/student/courses') ? '/student/courses' : item.accessUrl}>{t(item.accessUrl.startsWith('/student/courses') ? 'openMyCourses' : 'openMyPrograms')}</Link></>}</li>)}</ul></div>}
          {data?.personalized && purchaseDiscount > 0 && <p role="status" className="rounded-md bg-[#e8ebf1] p-4 text-sm leading-6 text-[#1c3873]">{t('discountApplied', { amount: money(purchaseDiscount) })}</p>}
          {error && <p role="alert" className="rounded-md bg-red-50 p-4 text-sm text-red-800">{error}</p>}
        </div>
        <div className="mt-7"><InlineAuthentication embedded /></div>
        {user && setup.data?.complete && <section className="mt-8 grid gap-5 border-t border-[#e5e7eb] pt-6">
          <h2 className="font-heading text-xl text-[#1c3873]">{t('reviewAndPay')}</h2>
          <LegalAgreement checked={agreed} onChange={setAgreed} disabled={busy} />
          {data && data.totalAmount > 0 && checkoutProviders.length > 1 && <fieldset className="flex flex-wrap gap-4" disabled={busy}>
            <legend className="sr-only">{t('paymentMethod')}</legend>
            {checkoutProviders.map(option => <label key={option} className="flex min-h-11 items-center gap-2 text-sm text-[#1c3873]">
              <input type="radio" name="payment-provider" value={option} checked={provider === option} onChange={() => setProvider(option)} className="h-4 w-4 accent-[#1c3873]" />
              {option === 'BKASH' ? 'bKash' : 'SSLCommerz'}
            </label>)}
          </fieldset>}
          <button type="button" disabled={!canPay} onClick={() => void pay(data?.totalAmount === 0 ? 'SSLCOMMERZ' : provider)} className="btn-blue-gradient flex min-h-12 items-center justify-center gap-3 rounded-md px-4 py-3 text-base font-semibold text-white transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1c3873] disabled:cursor-not-allowed disabled:opacity-50">{busy ? t('processing') : t('enrollNow')}</button>
        </section>}
      </section>
    </div>
  </main>
}
