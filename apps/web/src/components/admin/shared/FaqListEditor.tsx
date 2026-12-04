'use client'

import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { faqDrafts, type FaqItem } from '@/config/faq-settings'

export function FaqListEditor({ value, onChange, disabled }: { value: unknown; onChange: (items: FaqItem[]) => void; disabled?: boolean }) {
  const items = faqDrafts(value)
  const update = (index: number, changes: Partial<FaqItem>) => onChange(items.map((item, at) => at === index ? { ...item, ...changes } : item))
  const move = (index: number, offset: number) => {
    const next = [...items]
    const current = next[index]
    const neighbor = next[index + offset]
    if (!current || !neighbor) return
    next[index] = neighbor
    next[index + offset] = current
    onChange(next)
  }
  const icon = 'inline-flex h-11 w-11 items-center justify-center rounded-md text-[#1c3873] hover:bg-blue-50 disabled:opacity-40'
  return <fieldset disabled={disabled} className="grid min-w-0 gap-5">
    <p className="max-w-prose text-sm leading-6 text-slate-600">Edit the questions shown on the Contact page. Bangla is required; English is optional and falls back to Bangla. Turn off Show on website to hide a question. Nothing changes publicly until you save.</p>
    {items.length === 0 && <p className="text-sm text-slate-600">No questions. The FAQ section stays hidden until you add and save a visible question.</p>}
    {items.map((item, index) => <fieldset key={item.id} className="grid min-w-0 gap-4 border-t border-slate-200 pt-4">
      <legend className="font-semibold text-[#1c3873]">Question {index + 1}</legend>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <label className="flex min-h-11 items-center gap-2 text-sm"><input type="checkbox" checked={item.visible} onChange={e => update(index, { visible: e.target.checked })} className="h-4 w-4 accent-[#1c3873]" />Show on website</label>
        <div className="flex gap-1">
          <button type="button" aria-label={`Move question ${index + 1} up`} disabled={index === 0 || disabled} onClick={() => move(index, -1)} className={icon}><ArrowUp className="h-4 w-4" /></button>
          <button type="button" aria-label={`Move question ${index + 1} down`} disabled={index === items.length - 1 || disabled} onClick={() => move(index, 1)} className={icon}><ArrowDown className="h-4 w-4" /></button>
          <button type="button" aria-label={`Delete question ${index + 1}`} onClick={() => onChange(items.filter((_, at) => at !== index))} className={`${icon} text-red-700 hover:bg-red-50`}><Trash2 className="h-4 w-4" /></button>
        </div>
      </div>
      <div className="grid min-w-0 gap-4 md:grid-cols-2">
        {(['question', 'questionEn', 'answer', 'answerEn'] as const).map(key => <label key={key} className="grid min-w-0 gap-2 text-sm font-medium text-[#344054]">{key.startsWith('question') ? 'Question' : 'Answer'} — {key.endsWith('En') ? 'English (optional)' : 'Bangla'}
          <textarea lang={key.endsWith('En') ? 'en' : 'bn'} dir="auto" rows={key.startsWith('question') ? 2 : 5} required={!key.endsWith('En')} maxLength={key.startsWith('question') ? 500 : 10000} value={item[key]} onChange={e => update(index, { [key]: e.target.value })} className="min-w-0 rounded-lg border border-slate-300 bg-white p-3 text-base font-normal leading-6" />
        </label>)}
      </div>
    </fieldset>)}
    <button type="button" disabled={disabled || items.length >= 50} onClick={() => onChange([...items, { id: crypto.randomUUID(), question: '', questionEn: '', answer: '', answerEn: '', visible: true }])} className="inline-flex min-h-11 w-fit items-center gap-2 rounded-lg border border-slate-300 px-3 text-sm font-semibold text-[#1c3873] disabled:opacity-50"><Plus className="h-4 w-4" />Add question</button>
  </fieldset>
}
