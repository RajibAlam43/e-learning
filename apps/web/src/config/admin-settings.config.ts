import { FAQ_SETTING_KEY, FAQ_DEFAULTS, faqDrafts, faqError, type FaqItem } from './faq-settings'
import { HOMEPAGE_DEFAULTS, HOMEPAGE_SETTING_KEY, partnerDrafts, validPublicUrl, type HomepagePartner } from './homepage-settings'
import { Building2, FileText, Globe2, Mail, Search, Share2 } from 'lucide-react'

export type SettingsGroup = 'general' | 'contact' | 'social' | 'seo' | 'legal' | 'homepage' | 'faq'
export type SettingsValue = string | boolean | HomepagePartner[] | FaqItem[]
export type SettingsValues = Record<string, SettingsValue>

export interface FieldDefinition {
  name: string
  label: string
  type?: 'text' | 'email' | 'tel' | 'url' | 'textarea' | 'toggle' | 'partners' | 'faq'
  placeholder?: string
  required?: boolean
}

export interface GroupDefinition {
  id: SettingsGroup
  key: string
  label: string
  description: string
  icon: typeof Globe2
  fields: FieldDefinition[]
  defaults: SettingsValues
}

export const GROUPS: GroupDefinition[] = [
  {
    id: 'homepage', key: HOMEPAGE_SETTING_KEY, label: 'Homepage', icon: Globe2,
    description: 'Homepage stat-card visibility and partner logos',
    defaults: HOMEPAGE_DEFAULTS,
    fields: [
      { name: 'showCoursesCount', label: 'Show Courses count', type: 'toggle' },
      { name: 'showStudentsCount', label: 'Show Students count', type: 'toggle' },
      { name: 'showScholarsCount', label: 'Show Scholars count', type: 'toggle' },
      { name: 'showDiplomasCount', label: 'Show Diplomas count', type: 'toggle' },
      { name: 'partners', label: 'Partners', type: 'partners' },
    ],
  },

  {
    id: 'general',
    key: 'site.general',
    label: 'General',
    description: 'Institute identity and regional preferences',
    icon: Building2,
    defaults: {
      instituteName: 'Global Islamic Institute',
      instituteNameBn: '',
      shortName: 'GII',
      tagline: '',
      taglineBn: '',
      timezone: 'Asia/Dhaka',
      currency: 'BDT',
    },
    fields: [
      { name: 'instituteName', label: 'Institute name', required: true },
      { name: 'instituteNameBn', label: 'Institute name (Bangla)' },
      { name: 'shortName', label: 'Short name', required: true },
      { name: 'tagline', label: 'Tagline', type: 'textarea' },
      { name: 'taglineBn', label: 'Tagline (Bangla)', type: 'textarea' },
      { name: 'timezone', label: 'Timezone', required: true },
      { name: 'currency', label: 'Currency', required: true },
    ],
  },
  {
    id: 'contact',
    key: 'site.contact',
    label: 'Contact',
    description: 'Public contact and office information. Fill in any fields you need; the others are optional.',
    icon: Mail,
    defaults: {
      primaryEmail: '',
      supportEmail: '',
      primaryPhone: '',
      whatsappNumber: '',
      addressDhaka: '',
      addressLondon: '',
      officeHours: '',
      mapUrl: '',
    },
    fields: [
      { name: 'primaryEmail', label: 'Primary email', type: 'email' },
      { name: 'supportEmail', label: 'Support email', type: 'email' },
      { name: 'primaryPhone', label: 'Primary phone', type: 'tel' },
      { name: 'whatsappNumber', label: 'WhatsApp number', type: 'tel' },
      { name: 'addressDhaka', label: 'Dhaka office address', type: 'textarea' },
      { name: 'addressLondon', label: 'London office address', type: 'textarea' },
      { name: 'officeHours', label: 'Office hours' },
      { name: 'mapUrl', label: 'Map URL', type: 'url' },
    ],
  },
  {
    id: 'faq', key: FAQ_SETTING_KEY, label: 'FAQs', description: 'Questions and answers on the public Contact page', icon: FileText,
    defaults: FAQ_DEFAULTS, fields: [{ name: 'items', label: 'Frequently Asked Questions', type: 'faq' }],
  },
  {
    id: 'social',
    key: 'site.social',
    label: 'Social links',
    description: 'Official social media destinations',
    icon: Share2,
    defaults: {
      facebookUrl: '',
      instagramUrl: '',
      youtubeUrl: '',
      linkedinUrl: '',
      whatsappUrl: '',
      telegramUrl: '',
    },
    fields: [
      { name: 'facebookUrl', label: 'Facebook URL', type: 'url' },
      { name: 'instagramUrl', label: 'Instagram URL', type: 'url' },
      { name: 'youtubeUrl', label: 'YouTube URL', type: 'url' },
      { name: 'linkedinUrl', label: 'LinkedIn URL', type: 'url' },
      { name: 'whatsappUrl', label: 'WhatsApp URL', type: 'url' },
      { name: 'telegramUrl', label: 'Telegram URL', type: 'url' },
    ],
  },
  {
    id: 'seo',
    key: 'site.seo',
    label: 'SEO',
    description: 'Default search and sharing metadata',
    icon: Search,
    defaults: {
      defaultTitle: '',
      defaultDescription: '',
      defaultKeywords: '',
      canonicalUrl: '',
      socialImageUrl: '',
      googleSiteVerification: '',
    },
    fields: [
      { name: 'defaultTitle', label: 'Default page title', required: true },
      { name: 'defaultDescription', label: 'Default meta description', type: 'textarea', required: true },
      { name: 'defaultKeywords', label: 'Default keywords' },
      { name: 'canonicalUrl', label: 'Canonical website URL', type: 'url' },
      { name: 'socialImageUrl', label: 'Social sharing image URL', type: 'url' },
      { name: 'googleSiteVerification', label: 'Google site verification' },
    ],
  },
  {
    id: 'legal',
    key: 'site.legal',
    label: 'Legal',
    description: 'Public policy and legal document links',
    icon: FileText,
    defaults: {
      privacyPolicyUrl: '',
      termsUrl: '',
      refundPolicyUrl: '',
      cookiePolicyUrl: '',
      copyrightText: '',
    },
    fields: [
      { name: 'privacyPolicyUrl', label: 'Privacy policy URL', type: 'url' },
      { name: 'termsUrl', label: 'Terms and conditions URL', type: 'url' },
      { name: 'refundPolicyUrl', label: 'Refund policy URL', type: 'url' },
      { name: 'cookiePolicyUrl', label: 'Cookie policy URL', type: 'url' },
      { name: 'copyrightText', label: 'Copyright text' },
    ],
  },
]

export function valueObject(value: unknown): SettingsValues {
  if (!value || Array.isArray(value) || typeof value !== 'object') return {}
  const scalarValues = Object.fromEntries(
    Object.entries(value).filter((entry): entry is [string, string | boolean] =>
      typeof entry[1] === 'string' || typeof entry[1] === 'boolean',
    ),
  )
  const partners = (value as Record<string, unknown>).partners
  const items = (value as Record<string, unknown>).items
  return { ...scalarValues, ...(Array.isArray(partners) ? { partners: partnerDrafts(partners) } : {}), ...(Array.isArray(items) ? { items: faqDrafts(items) } : {}) }
}

export function validateGroup(group: GroupDefinition, values: SettingsValues) {
  const errors: Record<string, string> = {}
  for (const field of group.fields) {
    if (field.type === 'faq') {
      const message = faqError(values[field.name])
      if (message) errors[field.name] = message
      continue
    }
    if (field.type === 'toggle') {
      if (typeof values[field.name] !== 'boolean') errors[field.name] = 'Choose on or off'
      continue
    }
    if (field.type === 'partners') {
      const partners = partnerDrafts(values[field.name])
      if (partners.length > 50) errors[field.name] = 'Add at most 50 partners'
      partners.forEach((p, index) => {
        if (!p.name.trim() || !validPublicUrl(p.logoUrl.trim(), true) || (p.websiteUrl.trim() && !validPublicUrl(p.websiteUrl.trim()))) errors[field.name] = `Partner ${index + 1} needs a name, a public logo URL and a valid optional HTTPS website URL`
      })
      continue
    }
    const value = String(values[field.name] ?? '').trim()
    if (field.required && !value) errors[field.name] = `${field.label} is required`
    if (value && field.type === 'email' && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value)) {
      errors[field.name] = 'Enter a valid email address'
    }
    if (value && field.type === 'url') {
      try {
        const url = new URL(value)
        if (!['http:', 'https:'].includes(url.protocol)) throw new Error()
      } catch {
        errors[field.name] = 'Enter a complete http or https URL'
      }
    }
  }
  return errors
}
