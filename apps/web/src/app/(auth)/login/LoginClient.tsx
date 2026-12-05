'use client'

import { Suspense, useCallback } from 'react'
import { useRouter, useSearchParams } from 'next/navigation'
import { AuthShell } from '@/components/auth/AuthShell'
import { InlineAuthentication } from '@/components/auth/InlineAuthentication'
import { useAuthStore } from '@/store/auth.store'
import { safeRedirectPath } from '@/lib/navigation'

function LoginForm() {
  const router = useRouter()
  const params = useSearchParams()
  const ready = useCallback(() => {
    const user = useAuthStore.getState().user
    const redirect = safeRedirectPath(params.get('redirect'))
    const destination = redirect ?? (user?.roles.some(role => role === 'ADMIN' || role === 'SUPER_ADMIN') ? '/admin/dashboard' : user?.roles.some(role => role === 'INSTRUCTOR' || role === 'TEACHER') ? '/instructor/dashboard' : '/student/dashboard')
    router.replace(destination)
  }, [params, router])
  return <AuthShell showFooter={false}><InlineAuthentication onReady={ready} /></AuthShell>
}

export default function LoginClient() {
  return <Suspense><LoginForm /></Suspense>
}
