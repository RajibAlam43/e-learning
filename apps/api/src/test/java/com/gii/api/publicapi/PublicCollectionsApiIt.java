package com.gii.api.publicapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.course.CourseTemplate;
import com.gii.common.enums.CollectionType;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.UserStatus;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

class PublicCollectionsApiIt extends AbstractPublicApiIntegrationTest {

  @Autowired private MockMvc mockMvc;

  @Test
  @Transactional
  void blueprintOnlyMembershipSupportsProgramAndCourseCatalogs() throws Exception {
    var creator = user("Creator", "blueprint-catalog@example.com", UserStatus.ACTIVE);
    final var template =
        courseTemplateRepository.saveAndFlush(
            CourseTemplate.builder().title("Planned Course").build());
    var program =
        collection(
            "Blueprint Program",
            uniqueSlug("blueprint-program"),
            CollectionType.TRACK,
            PublishStatus.PUBLISHED,
            creator,
            Instant.now());
    program.setRequiredCredits(3);
    program.setExpectedDurationMonths(12);
    program.setAccessDurationMonths(24);
    collectionRepository.saveAndFlush(program);
    collectionCourseRepository.saveAndFlush(
        CollectionCourse.builder().collection(program).template(template).position(1).build());

    mockMvc
        .perform(get("/public/collections"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].courseCount").value(1))
        .andExpect(jsonPath("$.content[0].instructorNames").isEmpty());

    var offering =
        Course.builder()
            .template(template)
            .slug(uniqueSlug("planned-course-offering"))
            .createdBy(creator)
            .status(PublishStatus.PUBLISHED)
            .isFeatured(true)
            .featuredPosition(1)
            .featuredAt(Instant.now())
            .publishedAt(Instant.now())
            .build();
    offering.initializeFromBlueprint();
    courseRepository.saveAndFlush(offering);

    mockMvc
        .perform(get("/public/courses"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].programs[0].id").value(program.getId().toString()));
    mockMvc
        .perform(get("/public/courses/featured"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].programs[0].id").value(program.getId().toString()));
    mockMvc
        .perform(get("/public/collections"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].courseCount").value(1));
  }

  @Test
  void creditProgramCountsBlueprintsOnceAndUsesOnlyPublishedLinkedInstructors() throws Exception {
    var creator = user("Creator", "legacy-catalog@example.com", UserStatus.ACTIVE);
    var first =
        course(
            "First Offering",
            uniqueSlug("first-offering"),
            PublishStatus.PUBLISHED,
            creator,
            CourseLevel.BEGINNER,
            CourseLanguage.EN,
            Instant.now());
    var second =
        course(
            "Second Offering",
            uniqueSlug("second-offering"),
            PublishStatus.DRAFT,
            creator,
            CourseLevel.BEGINNER,
            CourseLanguage.EN,
            null);
    second.setTemplate(first.getTemplate());
    courseRepository.saveAndFlush(second);
    attachInstructor(
        first, user("Visible Teacher", "visible-catalog@example.com", UserStatus.ACTIVE));
    attachInstructor(
        second, user("Hidden Teacher", "hidden-catalog@example.com", UserStatus.ACTIVE));
    var program =
        collection(
            "Legacy Program",
            uniqueSlug("legacy-program"),
            CollectionType.TRACK,
            PublishStatus.PUBLISHED,
            creator,
            Instant.now());
    program.setRequiredCredits(3);
    program.setExpectedDurationMonths(12);
    program.setAccessDurationMonths(24);
    collectionRepository.saveAndFlush(program);
    attachCourseToCollection(program, first, 1, true);
    attachCourseToCollection(program, second, 2, true);

    mockMvc
        .perform(get("/public/collections"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].courseCount").value(1))
        .andExpect(jsonPath("$.content[0].instructorNames.length()").value(1))
        .andExpect(jsonPath("$.content[0].instructorNames[0]").value("Visible Teacher"));
  }

  @Test
  void listsPublishedCollectionsAndAppliesTypeFilter() throws Exception {
    var creator = user("Creator", "creator-public-collections@example.com", UserStatus.ACTIVE);
    var instructor = user("Instructor", "inst-public-collections@example.com", UserStatus.ACTIVE);
    var c1 =
        course(
            "Track Course",
            uniqueSlug("track-course"),
            PublishStatus.PUBLISHED,
            creator,
            CourseLevel.BEGINNER,
            CourseLanguage.EN,
            Instant.now());
    attachInstructor(c1, instructor);
    var c2 =
        course(
            "Pack Course",
            uniqueSlug("pack-course"),
            PublishStatus.PUBLISHED,
            creator,
            CourseLevel.BEGINNER,
            CourseLanguage.EN,
            Instant.now());
    attachInstructor(c2, instructor);

    var track =
        collection(
            "Java Track",
            uniqueSlug("java-track"),
            CollectionType.TRACK,
            PublishStatus.PUBLISHED,
            creator,
            Instant.now());
    attachCourseToCollection(track, c1, 1, true);

    var pack =
        collection(
            "Toolkit Pack",
            uniqueSlug("toolkit-pack"),
            CollectionType.PACK,
            PublishStatus.PUBLISHED,
            creator,
            Instant.now());
    attachCourseToCollection(pack, c2, 1, true);

    collection(
        "Hidden Draft",
        uniqueSlug("hidden-draft"),
        CollectionType.TRACK,
        PublishStatus.DRAFT,
        creator,
        null);

    mockMvc
        .perform(get("/public/collections"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2));

    mockMvc
        .perform(get("/public/collections").param("type", "TRACK"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].title").value("Java Track"));
  }

  @Test
  void collectionDetailsOmitsUnpublishedCourses() throws Exception {
    var creator = user("Creator", "creator-public-collections-2@example.com", UserStatus.ACTIVE);
    var published =
        course(
            "Published In Collection",
            uniqueSlug("published-in-collection"),
            PublishStatus.PUBLISHED,
            creator,
            CourseLevel.BEGINNER,
            CourseLanguage.EN,
            Instant.now());
    var draft =
        course(
            "Draft In Collection",
            uniqueSlug("draft-in-collection"),
            PublishStatus.DRAFT,
            creator,
            CourseLevel.BEGINNER,
            CourseLanguage.EN,
            Instant.now());

    var collection =
        collection(
            "Backend Pack",
            uniqueSlug("backend-pack"),
            CollectionType.PACK,
            PublishStatus.PUBLISHED,
            creator,
            Instant.now());
    attachCourseToCollection(collection, published, 1, true);
    attachCourseToCollection(collection, draft, 2, true);

    mockMvc
        .perform(get("/public/collections/{slug}", collection.getSlug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Backend Pack"))
        .andExpect(jsonPath("$.courseCount").value(1))
        .andExpect(jsonPath("$.courses.length()").value(1))
        .andExpect(jsonPath("$.courses[0].title").value("Published In Collection"));
  }

  @Test
  void collectionDetailsShouldDefaultToBanglaAndSwitchToEnglish() throws Exception {
    var creator = user("Creator", "creator-localized-collection@example.com", UserStatus.ACTIVE);
    var collection =
        collection(
            "বাংলা সংগ্রহ",
            uniqueSlug("localized-collection"),
            CollectionType.PACK,
            PublishStatus.PUBLISHED,
            creator,
            Instant.now());
    collection.setTitleEn("English Collection");
    collection.setShortDescription("বাংলা সংক্ষিপ্ত বিবরণ");
    collection.setShortDescriptionEn("English short description");
    collectionRepository.saveAndFlush(collection);

    mockMvc
        .perform(get("/public/collections/{slug}", collection.getSlug()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("বাংলা সংগ্রহ"))
        .andExpect(jsonPath("$.shortDescription").value("বাংলা সংক্ষিপ্ত বিবরণ"));

    mockMvc
        .perform(
            get("/public/collections/{slug}", collection.getSlug())
                .param("lang", "en")
                .header("Accept-Language", "bn-BD"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("English Collection"))
        .andExpect(jsonPath("$.shortDescription").value("English short description"));

    mockMvc
        .perform(
            get("/public/collections/{slug}", collection.getSlug())
                .param("lang", "bn")
                .header("Accept-Language", "en"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("বাংলা সংগ্রহ"));

    collection.setTitleEn(null);
    collectionRepository.saveAndFlush(collection);
    mockMvc
        .perform(
            get("/public/collections/{slug}", collection.getSlug()).header("Accept-Language", "en"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("বাংলা সংগ্রহ"));
  }
}
