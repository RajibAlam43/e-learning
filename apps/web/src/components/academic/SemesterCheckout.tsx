'use client'

import { checkoutProviders } from '@/config/features'

import Link from 'next/link'
import { useRef, useState } from 'react'
import { useRouter } from 'next/navigation'
import { useTranslations } from 'next-intl'
import { LegalAgreement } from '@/components/auth/LegalAgreement'
import { useAuthStore } from '@/store/auth.store'
import { useInitiatePayment } from '@/hooks/usePayment'
import { paymentService } from '@/services/payment.service'
import { semesterEnrollmentService, usePublicSemesters, useSemesterEnrollments } from '@/services/semester-enrollment.service'

export function SemesterCheckout({ semesterId }: { semesterId: string }) {
  const t = useTranslations('enrollment')
  const router = useRouter()
  const { user, isSessionReady, sessionError } = useAuthStore()
  const semesters = usePublicSemesters()
  const mine = useSemesterEnrollments(undefined, isSessionReady && !!user?.roles.includes('STUDENT'))
  const semester = semesters.data?.find(item => item.semesterId === semesterId)
  const owned = mine.data?.some(item => item.active && item.semester.semesterId === semesterId)
  const initiation = useInitiatePayment()
  const [agreed, setAgreed] = useState(false)
  const [processing, setProcessing] = useState(false)
  const [error, setError] = useState('')
  const inFlight = useRef(false)
  const existing = useRef<{ userId: string; orderId: string } | null>(null)
  async function pay(provider: 'BKASH' | 'SSLCOMMERZ') {
    if (inFlight.current || !isSessionReady || !user || !semester?.registrationOpen) return
    if (!agreed) { setError(t('termsRequired')); return }
    inFlight.current = true; setProcessing(true); setError('')
    let leaving = false
    try {
      const previous = existing.current?.userId === user.id ? existing.current.orderId : undefined
      const order = previous ? await paymentService.getOrderStatus(previous) : await semesterEnrollmentService.order(semesterId)
      if (!order.orderId) throw new Error(t('saveError'))
      existing.current = { userId: user.id, orderId: order.orderId }
      if (order.status === 'PAID') { router.push(`/payment/result?orderId=${encodeURIComponent(order.orderId)}`); leaving = true; return }
      const response = await initiation.mutateAsync({ orderId: order.orderId, provider })
      const target = response.redirectUrl || response.paymentUrl
      if (!target) throw new Error(t('saveError'))
      const url = new URL(target, window.location.origin)
      if (url.protocol !== 'https:' && !(url.protocol === 'http:' && url.origin === window.location.origin)) throw new Error(t('saveError'))
      window.location.assign(url.toString()); leaving = true
    } catch (cause) { setError(cause instanceof Error ? cause.message : t('saveError')) }
    finally { if (!leaving) { inFlight.current = false; setProcessing(false) } }
  }
  return <main className="min-h-screen bg-[#f4f9ff] px-5 py-10 md:py-16"><div className="mx-auto grid max-w-xl gap-6">
    <header><h1 className="font-heading text-3xl text-[#1c3873]">{t('checkoutTitle')}</h1><p className="mt-3 text-sm leading-6 text-slate-600">{t('checkoutIntro')}</p></header>
    {semesters.isLoading ? <p role="status">{t('loading')}</p> : semesters.isError ? <p role="alert">{t('loadError')} <button className="underline" onClick={() => semesters.refetch()}>{t('retry')}</button></p> : !semester ? <p role="status">{t('semesterUnavailable')}</p> : <section className="grid gap-5 rounded-xl bg-white p-5 sm:p-7">
      <h2 className="font-heading text-2xl text-[#1c3873]">{semester.name}</h2><p className="text-sm text-slate-600">{t('allowance', { count: semester.creditLimit ?? 18 })}</p><p className="text-2xl font-semibold text-[#1c3873]">{semester.enrollmentPriceBdt?.toLocaleString()} BDT</p><p className="text-sm leading-6 text-slate-600">{t('normalAccess')}</p>
      {!isSessionReady ? <p role="status">{sessionError ? t('loadError') : t('loading')}{sessionError && <button className="ml-2 underline" onClick={() => window.dispatchEvent(new Event('auth-session-retry'))}>{t('retry')}</button>}</p> : !user ? <><p>{t('loginRequired')}</p><Link href={`/login?redirect=${encodeURIComponent(`/semesters/${semesterId}/checkout`)}`} className="rounded-lg bg-[#1c3873] p-3 text-center text-white">{t('enrollSemester')}</Link></> : !user.roles.includes('STUDENT') ? <p role="alert">{t('studentAccountRequired')}</p> : mine.isLoading ? <p role="status">{t('loading')}</p> : mine.isError ? <p role="alert">{t('loadError')} <button className="underline" onClick={() => mine.refetch()}>{t('retry')}</button></p> : owned ? <Link className="rounded-lg bg-[#1c3873] p-3 text-center text-white" href={`/student/enrollment?semesterId=${semesterId}`}>{t('startSelecting')}</Link> : !semester.registrationOpen ? <p>{t('selectionWindow')}</p> : <>
        <LegalAgreement checked={agreed} onChange={setAgreed} disabled={processing} />
        {error && <p role="alert" className="break-words text-sm text-red-700">{error}</p>}
        <div className={`grid gap-3 ${semester.enrollmentPriceBdt === 0 || checkoutProviders.length < 2 ? '' : 'sm:grid-cols-2'}`}>{(semester.enrollmentPriceBdt === 0 ? ['SSLCOMMERZ'] as const : checkoutProviders).map(provider => <button key={provider} disabled={processing || !agreed} onClick={() => pay(provider)} className="min-h-11 rounded-lg bg-[#1c3873] px-4 py-3 text-sm font-semibold text-white disabled:opacity-50">{processing ? t('processing') : semester.enrollmentPriceBdt === 0 ? t('enrollSemester') : t('pay', { provider: provider === 'BKASH' ? 'bKash' : 'SSLCommerz' })}</button>)}</div>
      </>}
    </section>}
  </div></main>
}
