import { StudentEnrollment } from '@/components/academic/StudentEnrollment'

export default async function EnrollmentPage({ searchParams }: { searchParams: Promise<{ tab?: string; semesterId?: string; courseTemplateId?: string }> }) {
  return <StudentEnrollment {...await searchParams} />
}
