'use client'

import { usePublicSettings } from './useSettings'

export function usePublicContact() {
  const query = usePublicSettings()
  const value = query.data?.find(setting => setting.key === 'site.contact')?.value
  const contact = value && typeof value === 'object' && !Array.isArray(value) ? value : {}
  const text = (key: string) => typeof contact[key] === 'string' ? contact[key].trim() : ''
  return { primaryEmail: text('primaryEmail'), supportEmail: text('supportEmail'), primaryPhone: text('primaryPhone'), officeHours: text('officeHours'), addressDhaka: text('addressDhaka'), addressLondon: text('addressLondon'), mapUrl: text('mapUrl') }
}
