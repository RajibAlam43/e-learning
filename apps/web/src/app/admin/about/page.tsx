import Link from 'next/link'
import { AboutEditor } from '@/components/content/AboutEditor'
import { FacultyAdmin } from '@/components/admin/faculty/FacultyAdmin'
export default function Page() {
  return (
    <div className="mx-auto grid max-w-5xl gap-8 pb-8">
      <header className="flex flex-wrap items-center justify-between gap-4">
        <h1 className="font-heading text-3xl text-[#1c3873]">About Us</h1>
        <Link
          href="/about"
          className="rounded border bg-white px-4 py-2 text-sm text-[#1c3873]"
        >
          View About Us page
        </Link>
      </header>
      <AboutEditor />
      <FacultyAdmin />
    </div>
  )
}
