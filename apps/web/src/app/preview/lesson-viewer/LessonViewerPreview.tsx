'use client'

import { useState } from 'react'
import LessonOverviewSection from '@/components/student/course/LessonOverviewSection'
import { StudentPreviewContext } from '@/components/student/course/StudentPreviewContext'

const labels = ['Video 1', 'Video 2', 'PDF lesson']

export default function LessonViewerPreview() {
  const [selected, setSelected] = useState(0)
  const pdf = selected === 2
  return <main className="mx-auto w-full max-w-5xl px-5 py-6">
    <nav aria-label="Preview lessons" className="mb-6 flex flex-wrap gap-2">
      {labels.map((label, index) => <button key={label} type="button" onClick={() => setSelected(index)} aria-pressed={selected === index} className={`min-h-11 rounded-lg border px-4 text-sm font-medium ${selected === index ? 'border-[#1c3873] bg-[#1c3873] text-white' : 'border-slate-300 bg-white text-[#1c3873]'}`}>{label}</button>)}
    </nav>
    <StudentPreviewContext.Provider value={{ route: '/preview/lesson-viewer' }}>
      <LessonOverviewSection
        course={{ courseName: 'Sample lessons', sections: [] }}
        lesson={{ lessonId: `preview-${selected}`, title: labels[selected], lessonType: pdf ? 'PDF' : 'VIDEO', isAccessible: true, resources: pdf ? [] : [{ resourceId: `video-notes-${selected}`, title: `${labels[selected]} notes`, resourceType: 'PDF', purpose: 'SUPPLEMENTARY', viewUrl: '/preview/lesson-viewer/notes.pdf', downloadUrl: '/preview/lesson-viewer/notes.pdf?download=1' }], primaryResource: pdf ? { resourceId: 'preview-notes', title: 'Lesson notes', resourceType: 'PDF', viewUrl: '/preview/lesson-viewer/notes.pdf', downloadUrl: '/preview/lesson-viewer/notes.pdf?download=1' } : undefined }}
        playback={pdf ? undefined : { provider: 'MUX', playbackMode: 'HLS', playbackUrl: `https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4?lesson=${selected}` }}
        isLoading={false} isMarkingComplete={false} onMarkComplete={() => {}} courseContent={null} showContentTab={false}
      />
    </StudentPreviewContext.Provider>
  </main>
}
