import { redirect } from 'next/navigation'
export default async function WaiversPage({ searchParams }: { searchParams: Promise<{ courseTemplateId?: string }> }) {
 const { courseTemplateId } = await searchParams
 redirect('/student/enrollment?tab=waivers' + (courseTemplateId ? '&courseTemplateId=' + encodeURIComponent(courseTemplateId) : ''))
}
