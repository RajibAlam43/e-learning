'use client'

import { createContext, useContext } from 'react'

export const StudentPreviewContext = createContext<{ route: string } | null>(null)
export const useStudentPreview = () => useContext(StudentPreviewContext)
