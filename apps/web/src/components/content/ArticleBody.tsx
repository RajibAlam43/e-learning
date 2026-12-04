import { Fragment, type ReactNode } from 'react'
import {
  articleStyles,
  safeArticleLink,
  type ArticleDocument,
} from './article-document'
function node(value: ArticleDocument, key: number, depth: number): ReactNode {
  if (depth > 16) return null
  const children = value.content
    ?.slice(0, 5000)
    .map((item, i) => node(item, i, depth + 1))
  const spacing = ['compact', 'normal', 'spacious'].includes(
    value.attrs?.spacing,
  )
    ? value.attrs?.spacing
    : undefined
  switch (value.type) {
    case 'doc':
      return <Fragment key={key}>{children}</Fragment>
    case 'text': {
      let text: ReactNode = value.text ?? ''
      for (const mark of value.marks ?? []) {
        if (mark.type === 'bold') text = <strong>{text}</strong>
        else if (mark.type === 'italic') text = <em>{text}</em>
        else if (mark.type === 'underline') text = <u>{text}</u>
        else if (mark.type === 'strike') text = <s>{text}</s>
        else if (mark.type === 'link') {
          const href = safeArticleLink(mark.attrs?.href)
          if (href)
            text = (
              <a href={href} rel="noopener noreferrer">
                {text}
              </a>
            )
        }
      }
      return <Fragment key={key}>{text}</Fragment>
    }
    case 'paragraph':
      return (
        <p key={key} data-spacing={spacing}>
          {children?.length ? children : <br />}
        </p>
      )
    case 'heading':
      return value.attrs?.level === 3 ? (
        <h3 key={key} data-spacing={spacing}>
          {children}
        </h3>
      ) : (
        <h2 key={key} data-spacing={spacing}>
          {children}
        </h2>
      )
    case 'bulletList':
      return <ul key={key}>{children}</ul>
    case 'orderedList':
      return (
        <ol key={key} start={Number(value.attrs?.start) || 1}>
          {children}
        </ol>
      )
    case 'listItem':
      return <li key={key}>{children}</li>
    case 'blockquote':
      return <blockquote key={key}>{children}</blockquote>
    case 'hardBreak':
      return <br key={key} />
    case 'horizontalRule':
      return <hr key={key} />
    default:
      return null
  }
}
export function ArticleBody({
  document,
}: {
  document?: ArticleDocument | null
}) {
  return (
    <div className={`${articleStyles} break-words [overflow-wrap:anywhere]`}>
      {document ? node(document, 0, 0) : null}
    </div>
  )
}
