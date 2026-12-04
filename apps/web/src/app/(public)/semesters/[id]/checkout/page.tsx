import { SemesterCheckout } from '@/components/academic/SemesterCheckout'
export default async function SemesterCheckoutPage({ params }: { params: Promise<{ id: string }> }) { const { id } = await params; return <SemesterCheckout key={id} semesterId={id} /> }
