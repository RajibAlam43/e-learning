# Website content management

## About Us and Faculty

`/admin/about` replaces the old admin Faculty screen; `/admin/faculty` redirects there.
The page edits the About Us cover picture and article in Bangla with optional English,
then manages the existing groups and people (directors, advisors, boards and others).
The article uses the same Tiptap editor as blogs and is saved in public `site.about`
settings. The API validates the document and derives the picture URL from its R2 key.

The existing `showOnFaculty` field is retained for compatibility and is now labelled
**Show on About Us page** in the admin editor. Existing group membership, visibility,
ordering and homepage selection are preserved. `/public/about/people` serves these
groups; `/public/faculty` remains an API alias for older clients.

The public `/faculty` page uses `/public/faculty/teachers`: actual public instructor
profiles belonging to active accounts, independent of leadership group membership.
Manage these profiles under Teachers. The card component and instructor profile
pages remain shared with their existing uses. The homepage's featured profiles still
use their independent homepage selection and ordering.

## Blogs

Admin and instructor dashboards share the same Writing/Approvals workspace and
article editor. Articles live at `/blogs/{slug}` and the catalogue at `/blogs`.
The homepage's Your Learning Journey section displays up to three published articles
and links to them, with a View all button linking to the catalogue. No placeholder
teasers are treated as complete articles; publish approved content to populate it.

Authors can set a display author name and a free-text topic tag. The author account
remains the ownership and approval identity regardless of the displayed name. Bangla
content is required for publication; the English article is optional and falls back
to Bangla when absent. Public article dates use `updatedAt`, the last update timestamp.

The open-source Tiptap editor supports selected-text bold, italic and underline,
headings 2/3, bullet and numbered lists, quotations, links, undo/redo, and paragraph
spacing presets. Enter creates a paragraph; Shift+Enter adds an in-paragraph break.
The same structured-document renderer supplies previews and public article bodies.
Documents stay in PostgreSQL; there is no hosted editor/document service.

### Review rules

- Teacher accounts can manage their own articles; admins can manage all articles.
- Saving a draft takes any published article offline and clears prior approval.
- Submit for approval requires a cover picture and a nonempty article.
- A different admin must approve: the author, last editor and submitting account
  cannot approve or request changes to their own submission, including super admins.
- Reviewers can approve and publish, or request changes with an explanatory note.
- Updates and review actions require the current revision. Outdated browser tabs
  cannot overwrite or approve a newer revision.
- Public APIs and homepage teasers expose only published articles. Public article
  responses disable caching; unapproved drafts are not public article pages.

## Deployment

Run the normal migration rollout for `V41__blog_editorial_workflow.sql` before the
new API. This adds the blog table, version tracking and independent-review constraint.
No existing content is deleted or converted into invented blog articles. Article and
About Us cover uploads use the existing public thumbnail bucket under
`thumbnails/articles/`; lesson files and certificates remain private.
