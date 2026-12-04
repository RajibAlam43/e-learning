'use client'
import { useState } from 'react'
import { Extension } from '@tiptap/core'
import { EditorContent, useEditor } from '@tiptap/react'
import StarterKit from '@tiptap/starter-kit'
import {
  Bold,
  Italic,
  Underline,
  List,
  ListOrdered,
  Link,
  Undo2,
  Redo2,
  Quote,
} from 'lucide-react'
import {
  articleStyles,
  emptyArticle,
  safeArticleLink,
  type ArticleDocument,
} from './article-document'
const Spacing = Extension.create({
  name: 'articleSpacing',
  addGlobalAttributes() {
    return [
      {
        types: ['paragraph', 'heading'],
        attributes: {
          spacing: {
            default: 'normal',
            parseHTML: (element) =>
              element.getAttribute('data-spacing') || 'normal',
            renderHTML: (attrs) => ({ 'data-spacing': attrs.spacing }),
          },
        },
      },
    ]
  },
})
export function ArticleEditor({
  value,
  onChange,
  label,
}: {
  value: ArticleDocument
  onChange: (doc: ArticleDocument) => void
  label: string
}) {
  const [linkOpen, setLinkOpen] = useState(false),
    [url, setUrl] = useState(''),
    [error, setError] = useState('')
  const editor = useEditor({
    extensions: [
      StarterKit.configure({
        heading: { levels: [2, 3] },
        code: false,
        codeBlock: false,
        link: {
          openOnClick: false,
          protocols: ['http', 'https', 'mailto'],
          autolink: false,
        },
      }),
      Spacing,
    ],
    content: value ?? emptyArticle(),
    immediatelyRender: false,
    shouldRerenderOnTransaction: true,
    editorProps: {
      attributes: {
        role: 'textbox',
        'aria-label': label,
        'aria-multiline': 'true',
        class: `${articleStyles} min-h-[280px] px-4 py-2 outline-none`,
      },
    },
    onUpdate: ({ editor: current }) => onChange(current.getJSON()),
  })
  const button =
    'grid h-10 w-10 shrink-0 place-items-center rounded text-[#1c3873] hover:bg-[#e8effc] aria-pressed:bg-[#dce7fa] focus-visible:outline-2 disabled:opacity-40'
  if (!editor)
    return (
      <div
        className="min-h-[320px] animate-pulse rounded-lg bg-slate-100"
        aria-busy="true"
      />
    )
  return (
    <div className="min-w-0 overflow-hidden rounded-lg border border-slate-300 bg-white focus-within:border-[#8bace4]">
      <div
        role="toolbar"
        aria-label={`${label} formatting`}
        className="flex flex-wrap items-center gap-1 border-b border-slate-200 bg-slate-50 p-2"
      >
        <select
          aria-label={`${label} text style`}
          className="h-10 rounded border border-slate-300 bg-white px-2 text-sm"
          value={
            editor.isActive('heading', { level: 2 })
              ? 'h2'
              : editor.isActive('heading', { level: 3 })
                ? 'h3'
                : 'p'
          }
          onChange={(e) =>
            e.target.value === 'p'
              ? editor.chain().focus().setParagraph().run()
              : editor
                  .chain()
                  .focus()
                  .toggleHeading({ level: e.target.value === 'h2' ? 2 : 3 })
                  .run()
          }
        >
          <option value="p">Paragraph</option>
          <option value="h2">Heading 2</option>
          <option value="h3">Heading 3</option>
        </select>
        <button
          type="button"
          aria-label="Bold"
          aria-pressed={editor.isActive('bold')}
          className={button}
          onClick={() => editor.chain().focus().toggleBold().run()}
        >
          <Bold size={18} />
        </button>
        <button
          type="button"
          aria-label="Italic"
          aria-pressed={editor.isActive('italic')}
          className={button}
          onClick={() => editor.chain().focus().toggleItalic().run()}
        >
          <Italic size={18} />
        </button>
        <button
          type="button"
          aria-label="Underline"
          aria-pressed={editor.isActive('underline')}
          className={button}
          onClick={() => editor.chain().focus().toggleUnderline().run()}
        >
          <Underline size={18} />
        </button>
        <button
          type="button"
          aria-label="Bullet list"
          aria-pressed={editor.isActive('bulletList')}
          className={button}
          onClick={() => editor.chain().focus().toggleBulletList().run()}
        >
          <List size={18} />
        </button>
        <button
          type="button"
          aria-label="Numbered list"
          aria-pressed={editor.isActive('orderedList')}
          className={button}
          onClick={() => editor.chain().focus().toggleOrderedList().run()}
        >
          <ListOrdered size={18} />
        </button>
        <button
          type="button"
          aria-label="Quote"
          aria-pressed={editor.isActive('blockquote')}
          className={button}
          onClick={() => editor.chain().focus().toggleBlockquote().run()}
        >
          <Quote size={18} />
        </button>
        <button
          type="button"
          aria-label="Insert link"
          aria-pressed={linkOpen}
          className={button}
          onClick={() => {
            setUrl(editor.getAttributes('link').href ?? '')
            setLinkOpen(!linkOpen)
          }}
        >
          <Link size={18} />
        </button>
        <select
          aria-label={`${label} paragraph spacing`}
          className="h-10 rounded border border-slate-300 bg-white px-2 text-sm"
          value={
            editor.getAttributes(
              editor.isActive('heading') ? 'heading' : 'paragraph',
            ).spacing ?? 'normal'
          }
          onChange={(e) =>
            editor
              .chain()
              .focus()
              .updateAttributes(
                editor.isActive('heading') ? 'heading' : 'paragraph',
                { spacing: e.target.value },
              )
              .run()
          }
        >
          <option value="compact">Compact spacing</option>
          <option value="normal">Normal spacing</option>
          <option value="spacious">Spacious spacing</option>
        </select>
        <button
          type="button"
          aria-label="Undo"
          className={button}
          disabled={!editor.can().undo()}
          onClick={() => editor.chain().focus().undo().run()}
        >
          <Undo2 size={18} />
        </button>
        <button
          type="button"
          aria-label="Redo"
          className={button}
          disabled={!editor.can().redo()}
          onClick={() => editor.chain().focus().redo().run()}
        >
          <Redo2 size={18} />
        </button>
      </div>
      {linkOpen && (
        <div className="flex flex-wrap gap-2 border-b p-3">
          <input
            aria-label="Link URL"
            type="url"
            value={url}
            onChange={(e) => setUrl(e.target.value)}
            placeholder="https://"
            className="h-10 min-w-0 flex-1 rounded border px-2 text-sm"
          />
          <button
            type="button"
            className="rounded border px-3 text-sm"
            onClick={() => {
              const href = safeArticleLink(url)
              if (!href) {
                setError('Enter a valid http, https or mailto link.')
                return
              }
              editor
                .chain()
                .focus()
                .extendMarkRange('link')
                .setLink({ href })
                .run()
              setLinkOpen(false)
              setError('')
            }}
          >
            Apply link
          </button>
          <button
            type="button"
            className="rounded border px-3 text-sm"
            onClick={() => {
              editor.chain().focus().unsetLink().run()
              setLinkOpen(false)
            }}
          >
            Remove link
          </button>
          {error && (
            <p role="alert" className="w-full text-sm text-red-700">
              {error}
            </p>
          )}
        </div>
      )}
      <EditorContent editor={editor} />
    </div>
  )
}
