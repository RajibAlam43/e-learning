import { Checkout } from '@/components/public/Checkout'
import type { Purchase } from '@/services/checkout.service'

export const metadata = { title: 'Checkout', robots: { index: false, follow: false } }

export default async function CheckoutPage({ searchParams }: { searchParams: Promise<{ courseId?: string; collectionId?: string; semesterId?: string; programId?: string }> }) {
  const params = await searchParams
  let purchase: Purchase | undefined
  if (params.semesterId) purchase = { semesterId: params.semesterId, programId: params.programId }
  else if (params.collectionId) purchase = { items: [{ itemType: 'COLLECTION', collectionId: params.collectionId }] }
  else if (params.courseId) purchase = { items: [{ itemType: 'COURSE', courseId: params.courseId }] }
  return <Checkout purchase={purchase} />
}
