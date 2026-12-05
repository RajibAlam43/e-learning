import { Checkout } from '@/components/public/Checkout'
export default async function SemesterCheckoutPage({ params, searchParams }: { params: Promise<{ id: string }>; searchParams: Promise<{ programId?: string }> }) {
  const { id } = await params
  const { programId } = await searchParams
  return <Checkout purchase={{ semesterId: id, programId }} />
}
