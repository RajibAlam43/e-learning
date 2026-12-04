import { PublicSemesters } from '@/components/academic/PublicSemesters'
export default async function SemesterPage({ params }: { params: Promise<{ id: string }> }) { const { id } = await params; return <PublicSemesters semesterId={id} /> }
