import en from '../../messages/en.json'
import bn from '../../messages/bn.json'

export const FAQ_SETTING_KEY = 'site.faq'
export interface FaqItem { id: string; question: string; answer: string; questionEn: string; answerEn: string; visible: boolean }
const english = en.contact.faqs as Record<string, string>
const bangla = bn.contact.faqs as Record<string, string>
export const FAQ_DEFAULTS = { items: [1, 2, 3, 4].map(n => ({ id: `faq-${n}`, question: bangla[`q${n}`] ?? '', answer: bangla[`a${n}`] ?? '', questionEn: english[`q${n}`] ?? '', answerEn: english[`a${n}`] ?? '', visible: true })) }

export function faqDrafts(value: unknown): FaqItem[] {
  if (!Array.isArray(value)) return []
  return value.filter(v => v && typeof v === 'object' && !Array.isArray(v)).map((v, index) => {
    const text = (key: string) => typeof v[key] === 'string' ? v[key] : ''
    return { id: text('id') || `faq-${index}`, question: text('question'), answer: text('answer'), questionEn: text('questionEn'), answerEn: text('answerEn'), visible: v.visible !== false }
  })
}

export function faqError(value: unknown): string | undefined {
  const items = faqDrafts(value)
  if (items.length > 50) return 'Add at most 50 questions.'
  if (new Set(items.map(item => item.id)).size !== items.length) return 'Each question must have a unique ID.'
  for (const [i, item] of items.entries()) {
    if (!item.question.trim() || !item.answer.trim()) return `Question ${i + 1} needs a Bangla question and answer.`
    if ([item.question, item.questionEn].some(v => v.length > 500) || [item.answer, item.answerEn].some(v => v.length > 10000)) return `Question ${i + 1} is too long. Use at most 500 characters per question and 10,000 per answer.`
  }
}
