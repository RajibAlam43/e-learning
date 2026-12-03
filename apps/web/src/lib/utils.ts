import { clsx, type ClassValue } from "clsx"
import { twMerge } from "tailwind-merge"

export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}

// Deviates from Figma: the chip reused the raw program title, which always ends in its
// collection type (e.g. "...Track"/"...Pack"/"...Diploma"/"...Degree"). The badge now
// strips that trailing word for display only; the underlying title is left untouched.
const COLLECTION_TYPE_SUFFIXES = ['track', 'pack', 'diploma', 'degree']

export function stripProgramTypeSuffix(title: string): string {
  const words = title.trim().split(/\s+/)
  if (words.length <= 1) return title
  const last = words[words.length - 1]?.toLowerCase() ?? ''
  if (!COLLECTION_TYPE_SUFFIXES.includes(last)) return title
  return words.slice(0, -1).join(' ')
}
