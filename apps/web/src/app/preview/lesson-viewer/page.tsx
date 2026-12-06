import { notFound } from 'next/navigation'
import LessonViewerPreview from './LessonViewerPreview'

export const dynamic = 'force-dynamic'

export default function Page() {
  if (process.env.CHECKOUT_PREVIEW !== 'true') notFound()
  return <LessonViewerPreview />
}
