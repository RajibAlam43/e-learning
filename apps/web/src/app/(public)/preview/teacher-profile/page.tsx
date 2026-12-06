import { notFound } from 'next/navigation'
import { ExpertInstructor } from '@/components/public/ExpertInstructor'

export const dynamic = 'force-dynamic'

export default function TeacherProfilePreview() {
  if (process.env.CHECKOUT_PREVIEW !== 'true') notFound()

  return <main className="bg-white">
    <header className="container mx-auto px-5 pt-8">
      <h1 className="font-heading text-3xl text-[#1c3873]">Quran Studies</h1>
      <p className="mt-2 text-sm text-slate-600">Sample photo and teacher details for preview.</p>
    </header>
    <ExpertInstructor instructors={[{
      id: 'teacher-profile-preview',
      fullName: 'Sample Teacher',
      avatarUrl: '/images/instructor.png',
      credentials: 'MA in Islamic Studies',
      yearsExperience: 12,
      shortBio: 'Teaches Quran, Tajweed, and foundational Islamic studies. His lessons combine clear explanations with guided practice, helping students understand the material and apply it with confidence.',
    }]} />
  </main>
}
