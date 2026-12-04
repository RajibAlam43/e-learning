CREATE TABLE blog_posts (
 id uuid PRIMARY KEY,
 title varchar(250) NOT NULL,
 title_en varchar(250),
 author_name varchar(200),
 topic_tag varchar(100),
 slug varchar(250) NOT NULL UNIQUE,
 excerpt varchar(1000),
 excerpt_en varchar(1000),
 cover_object_key varchar(500),
 body jsonb NOT NULL,
 body_en jsonb,
 status varchar(30) NOT NULL DEFAULT 'DRAFT',
 author_id uuid NOT NULL REFERENCES users(id),
 last_editor_id uuid NOT NULL REFERENCES users(id),
 submitter_id uuid REFERENCES users(id),
 reviewer_id uuid REFERENCES users(id),
 review_note varchar(2000),
 published_at timestamptz,
 reviewed_at timestamptz,
 revision bigint NOT NULL DEFAULT 0,
 created_at timestamptz NOT NULL,
 updated_at timestamptz NOT NULL,
 CONSTRAINT blog_status CHECK (status IN ('DRAFT','PENDING_REVIEW','CHANGES_REQUESTED','PUBLISHED')),
 CONSTRAINT blog_independent_approval CHECK (status <> 'PUBLISHED' OR
  (reviewer_id IS NOT NULL AND submitter_id IS NOT NULL AND published_at IS NOT NULL
   AND reviewer_id <> author_id AND reviewer_id <> last_editor_id AND reviewer_id <> submitter_id))
);
CREATE INDEX blog_public_order ON blog_posts (published_at DESC, id) WHERE status = 'PUBLISHED';
CREATE INDEX blog_author_order ON blog_posts (author_id, updated_at DESC);
