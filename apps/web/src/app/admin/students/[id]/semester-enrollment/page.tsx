import { StudentAdminNav } from '@/components/admin/shared/StudentAdminNav'
import { SemesterEnrollmentPanel } from '@/components/academic/SemesterEnrollmentPanel'
export default async function SemesterEnrollmentPage({ params }: { params: Promise<{ id: string }> }) { const { id } = await params; return <div className="mx-auto grid max-w-5xl gap-6"><StudentAdminNav userId={id} /><h1 className="font-heading text-3xl text-[#1c3873]">Semester enrollment</h1><SemesterEnrollmentPanel userId={id} /></div> }
