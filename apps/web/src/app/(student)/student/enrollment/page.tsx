import { StudentEnrollment } from '@/components/academic/StudentEnrollment'

export default async function EnrollmentPage({ searchParams }: { searchParams: Promise<{ tab?: string; semesterId?: string; courseTemplateId?: string; programId?: string }> }) {
  return <StudentEnrollment {...await searchParams} />
}
