package com.gii.common.entity.content;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gii.common.entity.common.BaseUuidEntity;
import com.gii.common.entity.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@SuperBuilder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "blog_posts")
public class BlogPost extends BaseUuidEntity {
  @Column(nullable = false, length = 250)
  private String title;

  @Column(length = 250)
  private String titleEn;

  @Column(length = 200)
  private String authorName;

  @Column(length = 100)
  private String topicTag;

  @Column(nullable = false, unique = true, length = 250)
  private String slug;

  @Column(length = 1000)
  private String excerpt;

  @Column(length = 1000)
  private String excerptEn;

  @Column(length = 500)
  private String coverObjectKey;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb", nullable = false)
  private Map<String, Object> body;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(columnDefinition = "jsonb")
  private Map<String, Object> bodyEn;

  @Column(nullable = false, length = 30)
  private String status;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "author_id", nullable = false)
  private User author;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "last_editor_id", nullable = false)
  private User lastEditor;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "submitter_id")
  private User submitter;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "reviewer_id")
  private User reviewer;

  @Column(length = 2000)
  private String reviewNote;

  private Instant publishedAt;
  private Instant reviewedAt;
  @Version private long revision;
}
