import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { runInNewContext } from 'node:vm'
import React from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import ts from 'typescript'

const source = ts.transpileModule(readFileSync(new URL('../src/components/student/course/LessonOverviewSection.tsx', import.meta.url), 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS, jsx: ts.JsxEmit.ReactJSX, esModuleInterop: true },
}).outputText
const resource = { resourceId: 'notes', title: 'Lesson notes', resourceType: 'PDF', viewUrl: 'https://files.test/view', downloadUrl: 'https://files.test/download' }

function render({ selectedResource = null, lessonType = 'VIDEO', onResourceChange = () => {} } = {}) {
  const exports = {}
  const leaf = name => function TestLeaf() { return React.createElement('div', { 'data-component': name }) }
  runInNewContext(source, { exports, require: name => {
    if (name === 'react') return { useState: () => [selectedResource ? { lessonId: 'lesson', resource: selectedResource } : null, value => onResourceChange(value?.resource ?? null)] }
    if (name === 'react/jsx-runtime') return requireRuntime
    if (name === 'next-intl') return { useTranslations: () => key => key }
    if (name === 'lucide-react') return Object.fromEntries(['CircleCheck', 'Check', 'Download', 'FileImage', 'FileText', 'Loader2'].map(key => [key, () => null]))
    if (name.endsWith('StudentPreviewContext')) return { useStudentPreview: () => null }
    if (name.endsWith('LessonResourcePanel')) return { LessonResourcePanel: leaf('resource-panel') }
    if (name.endsWith('LessonResourceReader')) return { LessonResourceReader: leaf('reader') }
    if (name.endsWith('LearningTabs')) return { LearningTabs: leaf('tabs') }
    if (name.endsWith('Breadcrumb')) return { Breadcrumb: () => null }
    return leaf(name.endsWith('VideoPlayer') ? 'video' : 'info')
  } })
  const tree = exports.default({ course: {}, lesson: { lessonId: 'lesson', lessonType, resources: [resource], primaryResource: lessonType === 'PDF' ? resource : undefined }, selectedResource, onResourceChange })
  return { tree, html: renderToStaticMarkup(tree) }
}

// Reuse the same React element implementation as the renderer.
const requireRuntime = await import('react/jsx-runtime')

function find(tree, predicate) {
  if (!tree || typeof tree !== 'object') return undefined
  if (predicate(tree)) return tree
  return React.Children.toArray(tree.props?.children).map(child => find(child, predicate)).find(Boolean)
}

test('video resources start as a compact list with separate view and download actions', () => {
  let selected
  const { tree, html } = render({ onResourceChange: value => { selected = value } })
  assert(html.includes('data-component="video"'))
  assert(!html.includes('data-component="reader"'))
  assert(!html.includes('data-component="resource-panel"'))
  assert(html.includes('href="https://files.test/download"'))
  find(tree, element => element.type === 'button' && element.props['aria-label'] === 'viewFile').props.onClick()
  assert.equal(selected, resource)
})

test('an opened mobile resource keeps the video and renders a single panel', () => {
  const { html } = render({ selectedResource: resource })
  assert.equal(html.match(/data-component="resource-panel"/g)?.length, 1)
  assert(html.includes('data-component="video"'))
  assert(html.includes('sticky top-0'))
})

test('resource preview stays below the video and PDF-only lessons retain their reader', () => {
  const opened = render({ selectedResource: resource }).html
  assert(opened.indexOf('data-component="video"') < opened.indexOf('data-component="resource-panel"'))
  assert(!opened.includes('<aside'))
  const pdf = render({ lessonType: 'PDF' }).html
  assert(pdf.includes('data-component="reader"'))
  assert(!pdf.includes('data-component="video"'))
})
