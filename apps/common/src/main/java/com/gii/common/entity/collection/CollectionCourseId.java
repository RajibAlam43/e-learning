package com.gii.common.entity.collection;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@EqualsAndHashCode
@Embeddable
public class CollectionCourseId implements Serializable {

  @Column(name = "collection_id", nullable = false)
  private UUID collectionId;

  // Historical membership key: an offering UUID for legacy rows, a template UUID for planned
  // courses.
  // The actual relationships live on CollectionCourse, not on this primary-key column.
  @Column(name = "course_offering_id", nullable = false)
  private UUID courseOfferingId;
}
