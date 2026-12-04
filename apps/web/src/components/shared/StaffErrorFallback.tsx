'use client'
import { useEffect } from 'react'
import { useTranslations } from 'next-intl'
import { reportStaffError } from '@/lib/staff-errors'
export default function StaffErrorFallback({error,reset}:{error:Error & {digest?:string};reset:()=>void}) {
  const t=useTranslations('staffErrors')
  useEffect(()=>{ reportStaffError({message:error.message||t('unexpected'),code:'PAGE_ERROR',status:0,requestId:error.digest,path:window.location.pathname}); console.error('Staff page error',error.digest,error) },[error,t])
  return <div role='alert' className='grid justify-items-start gap-4 py-8'><p>{t('unexpected')}</p><button type='button' onClick={reset} className='min-h-11 rounded-md bg-[#1c3873] px-5 text-sm font-medium text-white'>{t('retry')}</button></div>
}
