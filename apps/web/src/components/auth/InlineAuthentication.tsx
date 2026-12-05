'use client'

import { useEffect, useRef, useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { Eye, EyeOff, Mail, CheckCircle2 } from 'lucide-react'
import { useAuthStore } from '@/store/auth.store'
import { useSessionActions } from '@/hooks/useAuth'
import { authService } from '@/services/auth.service'
import { checkoutService } from '@/services/checkout.service'
import type { AccountEntry } from '@/services/checkout.service'
import type { AuthResponse } from '@/types'
import { normalizeAuthUser } from '@/lib/auth-user'
import { features } from '@/config/features'
import { startGoogleSignIn } from '@/lib/google-signin'
import { LegalAgreement } from './LegalAgreement'

const input = 'h-12 w-full min-w-0 rounded-sm border border-[#d4d4d4] bg-white px-3 text-base text-[#1b1c1a] outline-none transition-colors focus:border-[#1c3873] focus:ring-2 focus:ring-[#1c3873]/15 disabled:opacity-60'
const primary = 'btn-blue-gradient flex min-h-11 w-full items-center justify-center rounded-md px-5 py-3 text-base font-semibold text-white transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1c3873] disabled:cursor-not-allowed disabled:opacity-50'

export function InlineAuthentication({ onReady, embedded = false }: { onReady?: () => void; embedded?: boolean }) {
  const t = useTranslations('purchase')
  const { user, isSessionReady, sessionError } = useAuthStore()
  const session = useSessionActions()
  const client = useQueryClient()
  const [identifier, setIdentifier] = useState('')
  const [entry, setEntry] = useState<AccountEntry>()
  const [step, setStep] = useState<'identifier' | 'password' | 'verify' | 'reset'>('identifier')
  const [password, setPassword] = useState('')
  const [code, setCode] = useState('')
  const [name, setName] = useState<string>()
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [agreed, setAgreed] = useState(false)
  const [cooldown, setCooldown] = useState(0)
  const flight = useRef(false)
  const delivered = useRef<string | null>(null)
  const google = useRef<AbortController | null>(null)
  const setup = useQuery({ queryKey: ['account-setup', user?.id], queryFn: checkoutService.setup, enabled: isSessionReady && !!user, retry: false })
  useEffect(() => () => google.current?.abort(), [])
  useEffect(() => {
    if (!cooldown) return
    const timer = setTimeout(() => setCooldown(value => value - 1), 1000)
    return () => clearTimeout(timer)
  }, [cooldown])
  useEffect(() => {
    if (user && setup.data?.complete && delivered.current !== user.id) {
      delivered.current = user.id
      onReady?.()
    }
  }, [user, setup.data?.complete, onReady])

  async function run(work: () => Promise<void>) {
    if (flight.current) return
    flight.current = true; setBusy(true); setError('')
    try { await work() }
    catch (cause) { setError(cause instanceof Error ? cause.message : t('authFailed')) }
    finally { flight.current = false; setBusy(false) }
  }
  async function authenticate(work: () => Promise<AuthResponse>) {
    const context = await session.begin()
    const response = await work()
    const profile = session.accept(response, context)
    if (!profile && response.isVerified === false) { setStep('verify'); setCooldown(30); return }
    if (!profile) throw new Error(t('authFailed'))
    await client.invalidateQueries({ queryKey: ['account-setup'] })
  }
  async function submit() {
    if (user) {
      if (setup.data?.needsPassword && (!/\p{L}/u.test(password) || !/\d/.test(password) || password.length < 8)) throw new Error(t('passwordRule'))
      if (!embedded && !agreed) throw new Error(t('termsRequired'))
      const result = await checkoutService.complete((name ?? setup.data?.fullName ?? user.fullName).trim(), password || undefined)
      const profile = normalizeAuthUser(await authService.getMe())
      if (profile) useAuthStore.getState().setUser(profile)
      client.setQueryData(['account-setup', user.id], result)
      return
    }
    if (step === 'identifier') {
      const result = await checkoutService.start(identifier.trim())
      setEntry(result); setStep(result.nextStep === 'PASSWORD' ? 'password' : 'verify')
      setPassword(''); setCode(''); if (result.nextStep === 'VERIFY') setCooldown(30)
    } else if (entry && step === 'password') {
      await authenticate(() => authService.login({ channel: entry.channel, identifier: entry.identifier, password }))
    } else if (entry && step === 'verify') {
      await authenticate(() => authService.verifyCode({ channel: entry.channel, identifier: entry.identifier, purpose: entry.purpose, code }))
    } else if (entry && step === 'reset') {
      await authenticate(() => authService.resetPassword({ channel: entry.channel, identifier: entry.identifier, code, newPassword: password }))
    }
  }

  if (!isSessionReady) return <div role="status" className="text-sm text-[#5e5f5c]">{sessionError ? <>{t('sessionError')} <button type="button" onClick={() => window.dispatchEvent(new Event('auth-session-retry'))} className="min-h-11 underline">{t('retry')}</button></> : t('loading')}</div>
  if (user && setup.isPending) return <p role="status" className="text-sm text-[#5e5f5c]">{t('loading')}</p>
  if (user && setup.isError) return <div role="alert"><p>{setup.error.message}</p><button type="button" className={primary} onClick={() => setup.refetch()}>{t('retry')}</button></div>
  if (user && setup.data?.complete) return <div className="flex items-start gap-3 text-sm text-[#1c3873]"><CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0" /><div><p className="font-semibold">{t('signedIn', { name: user.fullName || setup.data.fullName })}</p><p className="mt-1 text-[#5e5f5c]">{t('accountReady')}</p></div></div>

  const showPassword = step === 'password' || step === 'reset' || !!user && setup.data?.needsPassword
  return <form onSubmit={event => { event.preventDefault(); void run(submit) }} className="grid w-full gap-5" aria-busy={busy}>
    <div><h2 className="font-heading text-2xl font-semibold leading-8 text-[#1c3873]">{t(user ? 'finishProfile' : step === 'identifier' ? 'continueTitle' : step === 'password' ? 'welcomeBack' : step === 'reset' ? 'resetTitle' : 'verifyTitle')}</h2><p className="mt-2 text-sm leading-6 text-[#5e5f5c]">{t(user ? 'profileIntro' : step === 'identifier' ? 'authIntro' : step === 'password' ? 'passwordIntro' : 'codeIntro')}</p></div>
    {error && <p role="alert" className="rounded-md bg-red-50 px-4 py-3 text-sm text-red-800">{error}</p>}
    {!user && <div className="grid gap-2"><label htmlFor="account-identifier" className="text-sm font-semibold text-[#1b1c1a]">{t('identifier')}</label><div className="relative"><Mail aria-hidden className="absolute left-3 top-3.5 h-5 w-5 text-[#667085]" /><input id="account-identifier" type="text" autoComplete="username" autoCapitalize="none" spellCheck={false} required value={entry?.identifier ?? identifier} disabled={busy || step !== 'identifier'} onChange={e => setIdentifier(e.target.value)} placeholder={t('identifierPlaceholder')} className={`${input} pl-10`} /></div>{step !== 'identifier' && <button type="button" disabled={busy} onClick={() => { setStep('identifier'); setEntry(undefined); setCode(''); setPassword(''); setError('') }} className="min-h-11 justify-self-start text-sm font-medium text-[#1c3873] underline underline-offset-4">{t('changeIdentifier')}</button>}</div>}
    {user && <label className="grid gap-2 text-sm font-semibold text-[#1b1c1a]">{t('fullName')}<input required autoComplete="name" maxLength={200} value={name ?? setup.data?.fullName ?? user.fullName} onChange={e => setName(e.target.value)} disabled={busy} className={input} /></label>}
    {!user && (step === 'verify' || step === 'reset') && <div className="grid gap-2"><label htmlFor="account-code" className="text-sm font-semibold text-[#1b1c1a]">{t('verificationCode')}</label><input id="account-code" required inputMode="numeric" autoComplete="one-time-code" pattern="[0-9০-৯]{6}" maxLength={6} value={code} onChange={e => setCode(e.target.value.replace(/[০-৯]/g, c => String(c.charCodeAt(0) - 0x09e6)))} disabled={busy} className={`${input} tracking-[0.2em]`} /><button type="button" disabled={busy || cooldown > 0} onClick={() => void run(async () => { if (!entry) return; if (step === 'reset') await authService.forgotPassword({ channel: entry.channel, identifier: entry.identifier }); else await checkoutService.start(entry.identifier); setCooldown(30) })} className="min-h-11 justify-self-start text-sm text-[#1c3873] underline disabled:opacity-50">{cooldown ? t('resendIn', { seconds: cooldown }) : t('resend')}</button></div>}
    {showPassword && <div className="grid gap-2"><label htmlFor="account-password" className="text-sm font-semibold text-[#1b1c1a]">{t(user || step === 'reset' ? 'newPassword' : 'password')}</label><div className="relative"><input id="account-password" required type={show ? 'text' : 'password'} autoComplete={user || step === 'reset' ? 'new-password' : 'current-password'} value={password} onChange={e => setPassword(e.target.value)} disabled={busy} className={`${input} pr-12`} /><button type="button" aria-label={t(show ? 'hidePassword' : 'showPassword')} onClick={() => setShow(value => !value)} className="absolute right-0 top-0 flex h-12 w-12 items-center justify-center text-[#667085]">{show ? <EyeOff className="h-5 w-5" /> : <Eye className="h-5 w-5" />}</button></div>{(user || step === 'reset') && <p className="text-xs text-[#5e5f5c]">{t('passwordRule')}</p>}{!user && step === 'password' && <button type="button" disabled={busy} onClick={() => void run(async () => { if (!entry) return; await authService.forgotPassword({ channel: entry.channel, identifier: entry.identifier }); setStep('reset'); setPassword(''); setCode(''); setCooldown(30) })} className="min-h-11 justify-self-start text-sm text-[#1c3873] underline">{t('forgotPassword')}</button>}</div>}
    {user && !embedded && <LegalAgreement checked={agreed} onChange={setAgreed} disabled={busy} />}
    <button type="submit" disabled={busy || !user && step === 'identifier' && !identifier.trim()} className={primary}>{busy ? t('processing') : t(user ? 'saveProfile' : step === 'verify' ? 'verifyContinue' : step === 'password' ? 'signIn' : step === 'reset' ? 'resetContinue' : 'continue')}</button>
    {!user && step === 'identifier' && features.googleSignIn && <button type="button" disabled={busy} onClick={() => { google.current?.abort(); const controller = new AbortController(); google.current = controller; void run(async () => { await startGoogleSignIn(credential => { void run(async () => authenticate(() => authService.google({ credential }))) }, controller.signal) }) }} className="min-h-11 rounded-md border border-[#d4d4d4] bg-white px-5 py-3 text-sm font-semibold text-[#1c3873] transition-colors hover:bg-[#f5f9ff] disabled:opacity-50">{t('google')}</button>}
  </form>
}
