import type { Metadata } from 'next'
import { generatePageMetadata } from '@/config/seo.config'
import ProgramsClient from './ProgramsClient'

export const metadata: Metadata = generatePageMetadata('programs')

export default function ProgramsPage() {
  return <ProgramsClient />
}
