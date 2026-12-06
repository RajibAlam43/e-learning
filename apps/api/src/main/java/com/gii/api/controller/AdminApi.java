package com.gii.api.controller;

import com.gii.api.model.request.admin.AssignInstructorToCourseRequest;
import com.gii.api.model.request.admin.CreateCategoryRequest;
import com.gii.api.model.request.admin.CreateCollectionRequest;
import com.gii.api.model.request.admin.CreateCourseRequest;
import com.gii.api.model.request.admin.CreateInstructorRequest;
import com.gii.api.model.request.admin.CreateLessonResourceRequest;
import com.gii.api.model.request.admin.CreateLessonResourceUploadRequest;
import com.gii.api.model.request.admin.CreateLessonVideoUploadRequest;
import com.gii.api.model.request.admin.CreateLiveClassItemRequest;
import com.gii.api.model.request.admin.CreateMediaAssetRequest;
import com.gii.api.model.request.admin.CreateQuizRequest;
import com.gii.api.model.request.admin.CreateSectionRequest;
import com.gii.api.model.request.admin.CreateThumbnailUploadRequest;
import com.gii.api.model.request.admin.FeatureCourseRequest;
import com.gii.api.model.request.admin.ReorderCourseStructureRequest;
import com.gii.api.model.request.admin.RepeatCourseRequest;
import com.gii.api.model.request.admin.RevokeCertificateRequest;
import com.gii.api.model.request.admin.ScheduleExternalLiveClassRequest;
import com.gii.api.model.request.admin.ScheduleLiveClassRequest;
import com.gii.api.model.request.admin.SetCollectionCoursesRequest;
import com.gii.api.model.request.admin.UpdateCategoryRequest;
import com.gii.api.model.request.admin.UpdateCollectionRequest;
import com.gii.api.model.request.admin.UpdateCourseRequest;
import com.gii.api.model.request.admin.UpdateInstructorRequest;
import com.gii.api.model.request.admin.UpdateLessonResourceRequest;
import com.gii.api.model.request.admin.UpdateMediaAssetRequest;
import com.gii.api.model.request.admin.UpdateOrderRequest;
import com.gii.api.model.request.admin.UpdateQuizRequest;
import com.gii.api.model.request.admin.UpdateSectionRequest;
import com.gii.api.model.request.admin.UpdateSupportTicketRequest;
import com.gii.api.model.request.admin.UpsertAppSettingRequest;
import com.gii.api.model.request.lesson.CreateLessonRequest;
import com.gii.api.model.request.lesson.UpdateLessonRequest;
import com.gii.api.model.response.admin.AdminAppSettingResponse;
import com.gii.api.model.response.admin.AdminCategoryResponse;
import com.gii.api.model.response.admin.AdminCollectionDetailResponse;
import com.gii.api.model.response.admin.AdminCollectionSummaryResponse;
import com.gii.api.model.response.admin.AdminCourseDetailResponse;
import com.gii.api.model.response.admin.AdminCourseReviewResponse;
import com.gii.api.model.response.admin.AdminCourseSectionResponse;
import com.gii.api.model.response.admin.AdminCourseSummaryResponse;
import com.gii.api.model.response.admin.AdminInstructorDetailResponse;
import com.gii.api.model.response.admin.AdminInstructorSummaryResponse;
import com.gii.api.model.response.admin.AdminLessonDetailResponse;
import com.gii.api.model.response.admin.AdminLessonResourceResponse;
import com.gii.api.model.response.admin.AdminLiveClassDetailResponse;
import com.gii.api.model.response.admin.AdminLiveClassItemResponse;
import com.gii.api.model.response.admin.AdminLiveClassSummaryResponse;
import com.gii.api.model.response.admin.AdminMediaAssetResponse;
import com.gii.api.model.response.admin.AdminOrderDetailResponse;
import com.gii.api.model.response.admin.AdminOrderSummaryResponse;
import com.gii.api.model.response.admin.AdminQuizDetailResponse;
import com.gii.api.model.response.admin.AdminSupportTicketResponse;
import com.gii.api.model.response.admin.LessonResourceUploadResponse;
import com.gii.api.model.response.admin.LessonVideoUploadResponse;
import com.gii.api.model.response.admin.ThumbnailUploadResponse;
import com.gii.api.model.response.lesson.ResourceDownloadUrlResponse;
import com.gii.common.enums.LiveClassStatus;
import com.gii.common.enums.ReviewStatus;
import com.gii.common.enums.SupportTicketStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Admin", description = "Admin course, instructor, quiz, and order management")
@SecurityRequirement(name = "bearerAuth")
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')") // Ensure only users with ADMIN role can access these endpoints
public interface AdminApi {

  @PostMapping("/thumbnails/upload-url")
  @Operation(summary = "Create a direct R2 thumbnail upload URL")
  @PreAuthorize("@courseContentAccessService.thumbnail(#request, authentication)")
  ResponseEntity<ThumbnailUploadResponse> createThumbnailUpload(
      @Valid @RequestBody CreateThumbnailUploadRequest request);

  // ===== CATEGORY MANAGEMENT =====
  @GetMapping("/categories")
  @Operation(summary = "List all categories")
  @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','INSTRUCTOR')")
  ResponseEntity<List<AdminCategoryResponse>> listCategories();

  @PostMapping("/categories")
  @Operation(summary = "Create category")
  ResponseEntity<AdminCategoryResponse> createCategory(
      @Valid @RequestBody CreateCategoryRequest request);

  @PatchMapping("/categories/{categoryId}")
  @Operation(summary = "Update category")
  ResponseEntity<AdminCategoryResponse> updateCategory(
      @PathVariable UUID categoryId, @Valid @RequestBody UpdateCategoryRequest request);

  @DeleteMapping("/categories/{categoryId}")
  @Operation(summary = "Delete an unused category")
  ResponseEntity<Void> deleteCategory(@PathVariable UUID categoryId);

  // ===== REVIEW MANAGEMENT =====
  @GetMapping("/reviews")
  @Operation(summary = "List course reviews")
  ResponseEntity<List<AdminCourseReviewResponse>> listCourseReviews(
      @RequestParam(required = false) ReviewStatus status);

  @PostMapping("/reviews/{reviewId}/publish")
  @Operation(summary = "Publish course review")
  ResponseEntity<Void> publishCourseReview(@PathVariable UUID reviewId);

  @PostMapping("/reviews/{reviewId}/unpublish")
  @Operation(summary = "Unpublish course review")
  ResponseEntity<Void> unpublishCourseReview(@PathVariable UUID reviewId);

  @DeleteMapping("/reviews/{reviewId}")
  @Operation(summary = "Delete course review")
  ResponseEntity<Void> deleteCourseReview(@PathVariable UUID reviewId);

  // ===== SUPPORT TICKET MANAGEMENT =====
  @GetMapping("/support/tickets")
  @Operation(summary = "List support tickets")
  ResponseEntity<List<AdminSupportTicketResponse>> listSupportTickets(
      @RequestParam(required = false) SupportTicketStatus status);

  @GetMapping("/support/tickets/{ticketId}")
  @Operation(summary = "Get support ticket")
  ResponseEntity<AdminSupportTicketResponse> getSupportTicket(@PathVariable UUID ticketId);

  @PatchMapping("/support/tickets/{ticketId}")
  @Operation(summary = "Close or reopen support ticket")
  ResponseEntity<AdminSupportTicketResponse> updateSupportTicket(
      @PathVariable UUID ticketId, @Valid @RequestBody UpdateSupportTicketRequest request);

  // ===== COLLECTION MANAGEMENT =====
  @GetMapping("/collections")
  @Operation(summary = "List all collections")
  ResponseEntity<List<AdminCollectionSummaryResponse>> listCollections();

  @PostMapping("/collections")
  @Operation(summary = "Create collection")
  ResponseEntity<AdminCollectionDetailResponse> createCollection(
      @RequestBody @Valid CreateCollectionRequest request, Authentication authentication);

  @GetMapping("/collections/{collectionId}")
  @Operation(summary = "Get collection details")
  ResponseEntity<AdminCollectionDetailResponse> getCollection(@PathVariable UUID collectionId);

  @PatchMapping("/collections/{collectionId}")
  @Operation(summary = "Update collection")
  ResponseEntity<AdminCollectionDetailResponse> updateCollection(
      @PathVariable UUID collectionId, @Valid @RequestBody UpdateCollectionRequest request);

  @PostMapping("/collections/{collectionId}/publish")
  @Operation(summary = "Publish collection")
  ResponseEntity<Void> publishCollection(@PathVariable UUID collectionId);

  @PostMapping("/collections/{collectionId}/unpublish")
  @Operation(summary = "Unpublish collection")
  ResponseEntity<Void> unpublishCollection(@PathVariable UUID collectionId);

  @PostMapping("/collections/{collectionId}/courses")
  @Operation(summary = "Replace collection courses and ordering")
  ResponseEntity<AdminCollectionDetailResponse> setCollectionCourses(
      @PathVariable UUID collectionId, @Valid @RequestBody SetCollectionCoursesRequest request);

  // ===== COURSE MANAGEMENT =====
  @GetMapping("/courses")
  @Operation(summary = "List all courses")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Courses retrieved"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Insufficient permissions")
      })
  ResponseEntity<List<AdminCourseSummaryResponse>> listCourses();

  @PostMapping("/courses")
  @Operation(summary = "Create new course")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Course created",
            content = @Content(schema = @Schema(implementation = AdminCourseDetailResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid course data"),
        @ApiResponse(responseCode = "401", description = "Unauthorized")
      })
  ResponseEntity<AdminCourseDetailResponse> createCourse(
      @RequestBody @Valid CreateCourseRequest request, Authentication authentication);

  @PostMapping("/courses/{courseId}/repeat")
  @Operation(
      summary = "Create another run of a course",
      description = "Creates a new course ID that reuses the selected course curriculum.")
  ResponseEntity<AdminCourseDetailResponse> repeatCourse(
      @PathVariable UUID courseId,
      @RequestBody @Valid RepeatCourseRequest request,
      Authentication authentication);

  @PostMapping("/courses/{courseId}/live-classes")
  @Operation(summary = "Add an unscheduled live class to course curriculum")
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminLiveClassItemResponse> createLiveClassItem(
      @PathVariable UUID courseId, @RequestBody @Valid CreateLiveClassItemRequest request);

  @DeleteMapping("/courses/{courseId}/live-classes/{liveClassItemId}")
  @Operation(
      summary = "Remove an unused or cancelled live class item from the shared curriculum",
      description =
          "Scheduled meetings must be cancelled first. Ongoing/completed meetings "
              + "cannot be removed. Cancelled/failed meeting history is preserved.")
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<Void> removeLiveClassItem(
      @PathVariable UUID courseId, @PathVariable UUID liveClassItemId);

  @GetMapping("/courses/{courseId}/live-classes/{liveClassItemId}")
  @Operation(summary = "Read a live class curriculum item for editing")
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminLiveClassItemResponse> getLiveClassItem(
      @PathVariable UUID courseId, @PathVariable UUID liveClassItemId);

  @PutMapping("/courses/{courseId}/live-classes/{liveClassItemId}")
  @Operation(summary = "Edit live class curriculum metadata and position")
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminLiveClassItemResponse> updateLiveClassItem(
      @PathVariable UUID courseId,
      @PathVariable UUID liveClassItemId,
      @RequestBody @Valid CreateLiveClassItemRequest request);

  @PostMapping("/courses/{courseId}/live-classes/{liveClassId}/schedule")
  @Operation(summary = "Schedule a course live class")
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminLiveClassDetailResponse> scheduleLiveClass(
      @PathVariable UUID courseId,
      @PathVariable UUID liveClassId,
      @RequestBody @Valid ScheduleLiveClassRequest request);

  @PostMapping("/courses/{courseId}/live-classes/{liveClassId}/schedule-with-url")
  @Operation(
      summary = "Schedule a course live class with an external URL",
      description = "Schedules an existing curriculum item without provisioning a meeting API.")
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminLiveClassDetailResponse> scheduleExternalLiveClass(
      @PathVariable UUID courseId,
      @PathVariable UUID liveClassId,
      @RequestBody @Valid ScheduleExternalLiveClassRequest request);

  @GetMapping("/courses/{courseId}")
  @Operation(summary = "Get full course details")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Course retrieved",
            content = @Content(schema = @Schema(implementation = AdminCourseDetailResponse.class))),
        @ApiResponse(responseCode = "404", description = "Course not found")
      })
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminCourseDetailResponse> getCourse(@PathVariable UUID courseId);

  @PatchMapping("/courses/{courseId}")
  @Operation(summary = "Update course")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Course updated",
            content = @Content(schema = @Schema(implementation = AdminCourseDetailResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input"),
        @ApiResponse(responseCode = "404", description = "Course not found")
      })
  ResponseEntity<AdminCourseDetailResponse> updateCourse(
      @PathVariable UUID courseId, @Valid @RequestBody UpdateCourseRequest request);

  @PostMapping("/courses/{courseId}/publish")
  @Operation(summary = "Publish course")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Course published"),
        @ApiResponse(
            responseCode = "400",
            description = "Cannot publish - missing required fields"),
        @ApiResponse(responseCode = "404", description = "Course not found")
      })
  ResponseEntity<Void> publishCourse(@PathVariable UUID courseId);

  @PostMapping("/courses/{courseId}/unpublish")
  @Operation(summary = "Unpublish course")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Course unpublished"),
        @ApiResponse(responseCode = "404", description = "Course not found")
      })
  ResponseEntity<Void> unpublishCourse(@PathVariable UUID courseId);

  @PostMapping("/courses/{courseId}/feature")
  @Operation(summary = "Feature a published course")
  ResponseEntity<AdminCourseDetailResponse> featureCourse(
      @PathVariable UUID courseId, @Valid @RequestBody FeatureCourseRequest request);

  @PostMapping("/courses/{courseId}/unfeature")
  @Operation(summary = "Remove course from featured courses")
  ResponseEntity<Void> unfeatureCourse(@PathVariable UUID courseId);

  // ===== APPLICATION SETTINGS =====
  @GetMapping("/settings")
  @Operation(summary = "List application settings")
  ResponseEntity<List<AdminAppSettingResponse>> listSettings();

  @GetMapping("/settings/{key}")
  @Operation(summary = "Get application setting")
  ResponseEntity<AdminAppSettingResponse> getSetting(@PathVariable String key);

  @PutMapping("/settings/{key}")
  @Operation(summary = "Create or replace application setting")
  ResponseEntity<AdminAppSettingResponse> upsertSetting(
      @PathVariable String key, @Valid @RequestBody UpsertAppSettingRequest request);

  @DeleteMapping("/settings/{key}")
  @Operation(summary = "Delete application setting")
  ResponseEntity<Void> deleteSetting(@PathVariable String key);

  // ===== SECTION MANAGEMENT =====
  @PostMapping("/courses/{courseId}/sections")
  @Operation(summary = "Create course section")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Section created"),
        @ApiResponse(responseCode = "404", description = "Course not found")
      })
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<AdminCourseSectionResponse> createSection(
      @PathVariable UUID courseId, @Valid @RequestBody CreateSectionRequest request);

  @PatchMapping("/sections/{sectionId}")
  @Operation(summary = "Update section")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Section updated"),
        @ApiResponse(responseCode = "404", description = "Section not found")
      })
  @PreAuthorize("@courseContentAccessService.section(#sectionId, authentication)")
  ResponseEntity<AdminCourseSectionResponse> updateSection(
      @PathVariable UUID sectionId, @Valid @RequestBody UpdateSectionRequest request);

  @PostMapping("/sections/{sectionId}/publish")
  @Operation(summary = "Publish section")
  @PreAuthorize("@courseContentAccessService.section(#sectionId, authentication)")
  ResponseEntity<Void> publishSection(@PathVariable UUID sectionId);

  @PostMapping("/sections/{sectionId}/unpublish")
  @Operation(summary = "Unpublish section")
  @PreAuthorize("@courseContentAccessService.section(#sectionId, authentication)")
  ResponseEntity<Void> unpublishSection(@PathVariable UUID sectionId);

  @DeleteMapping("/sections/{sectionId}")
  @Operation(summary = "Delete section")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "204", description = "Section deleted"),
        @ApiResponse(responseCode = "404", description = "Section not found")
      })
  @PreAuthorize("@courseContentAccessService.section(#sectionId, authentication)")
  ResponseEntity<Void> deleteSection(@PathVariable UUID sectionId);

  // ===== LESSON MANAGEMENT =====
  @PostMapping("/sections/{sectionId}/lessons")
  @Operation(summary = "Create lesson")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Lesson created"),
        @ApiResponse(responseCode = "404", description = "Section not found")
      })
  @PreAuthorize("@courseContentAccessService.section(#sectionId, authentication)")
  ResponseEntity<AdminLessonDetailResponse> createLesson(
      @PathVariable UUID sectionId, @Valid @RequestBody CreateLessonRequest request);

  @GetMapping("/lessons/{lessonId}")
  @Operation(summary = "Get lesson details including media and resources")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<AdminLessonDetailResponse> getLesson(@PathVariable UUID lessonId);

  @PatchMapping("/lessons/{lessonId}")
  @Operation(summary = "Update lesson")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Lesson updated"),
        @ApiResponse(responseCode = "404", description = "Lesson not found")
      })
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<AdminLessonDetailResponse> updateLesson(
      @PathVariable UUID lessonId, @Valid @RequestBody UpdateLessonRequest request);

  @PostMapping("/lessons/{lessonId}/publish")
  @Operation(summary = "Publish lesson")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<Void> publishLesson(@PathVariable UUID lessonId);

  @PostMapping("/lessons/{lessonId}/unpublish")
  @Operation(summary = "Unpublish lesson")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<Void> unpublishLesson(@PathVariable UUID lessonId);

  @DeleteMapping("/lessons/{lessonId}")
  @Operation(summary = "Delete lesson")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "204", description = "Lesson deleted"),
        @ApiResponse(responseCode = "404", description = "Lesson not found")
      })
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<Void> deleteLesson(@PathVariable UUID lessonId);

  @PostMapping("/lessons/{lessonId}/resources/upload-url")
  @Operation(summary = "Create direct R2 upload URL for lesson resource")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<LessonResourceUploadResponse> createLessonResourceUpload(
      @PathVariable UUID lessonId, @Valid @RequestBody CreateLessonResourceUploadRequest request);

  @PostMapping("/lessons/{lessonId}/video/upload-url")
  @Operation(summary = "Create direct Mux upload URL for lesson video")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<LessonVideoUploadResponse> createLessonVideoUpload(
      @PathVariable UUID lessonId, @Valid @RequestBody CreateLessonVideoUploadRequest request);

  @PostMapping("/lessons/{lessonId}/resources")
  @Operation(summary = "Create lesson resource metadata")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<AdminLessonResourceResponse> createLessonResource(
      @PathVariable UUID lessonId, @Valid @RequestBody CreateLessonResourceRequest request);

  @GetMapping("/lesson-resources/{resourceId}/download-url")
  @Operation(summary = "Create an admin download URL for a lesson resource")
  @PreAuthorize("@courseContentAccessService.resource(#resourceId, authentication)")
  ResponseEntity<ResourceDownloadUrlResponse> getLessonResourceDownloadUrl(
      @PathVariable UUID resourceId);

  @PatchMapping("/lesson-resources/{resourceId}")
  @Operation(summary = "Update lesson resource")
  @PreAuthorize("@courseContentAccessService.resource(#resourceId, authentication)")
  ResponseEntity<AdminLessonResourceResponse> updateLessonResource(
      @PathVariable UUID resourceId, @Valid @RequestBody UpdateLessonResourceRequest request);

  @DeleteMapping("/lesson-resources/{resourceId}")
  @Operation(summary = "Delete lesson resource metadata")
  @PreAuthorize("@courseContentAccessService.resource(#resourceId, authentication)")
  ResponseEntity<Void> deleteLessonResource(@PathVariable UUID resourceId);

  @PostMapping("/courses/{courseId}/structure/reorder")
  @Operation(summary = "Reorder course structure")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Structure reordered"),
        @ApiResponse(responseCode = "400", description = "Invalid reorder data")
      })
  @PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
  ResponseEntity<Void> reorderCourseStructure(
      @PathVariable UUID courseId, @Valid @RequestBody ReorderCourseStructureRequest request);

  // ===== MEDIA ASSET MANAGEMENT =====
  @DeleteMapping("/lessons/{lessonId}/video")
  @Operation(summary = "Remove the lesson video and pending video upload attachments")
  @PreAuthorize("@courseContentAccessService.lesson(#lessonId, authentication)")
  ResponseEntity<Void> removeLessonVideo(@PathVariable UUID lessonId);

  @PostMapping("/media-assets")
  @Operation(summary = "Create media asset")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Media asset created"),
        @ApiResponse(responseCode = "404", description = "Lesson not found")
      })
  @PreAuthorize("@courseContentAccessService.lesson(#request.lessonId(), authentication)")
  ResponseEntity<AdminMediaAssetResponse> createMediaAsset(
      @Valid @RequestBody CreateMediaAssetRequest request);

  @PatchMapping("/media-assets/{mediaAssetId}")
  @Operation(summary = "Update media asset")
  @ApiResponses(
      value = {
        @ApiResponse(
            responseCode = "200",
            description = "Media asset updated",
            content = @Content(schema = @Schema(implementation = AdminMediaAssetResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input"),
        @ApiResponse(responseCode = "404", description = "Media asset not found")
      })
  @PreAuthorize("@courseContentAccessService.media(#mediaAssetId, authentication)")
  ResponseEntity<AdminMediaAssetResponse> updateMediaAsset(
      @PathVariable UUID mediaAssetId, @RequestBody UpdateMediaAssetRequest request);

  // ===== INSTRUCTOR MANAGEMENT =====
  @GetMapping("/instructors")
  @Operation(summary = "List instructors")
  ResponseEntity<List<AdminInstructorSummaryResponse>> listInstructors();

  @GetMapping("/instructors/{instructorId}")
  @Operation(summary = "Get instructor profile for editing")
  ResponseEntity<AdminInstructorDetailResponse> getInstructor(@PathVariable UUID instructorId);

  @PostMapping("/instructors")
  @Operation(summary = "Create instructor")
  ResponseEntity<AdminInstructorDetailResponse> createInstructor(
      @Valid @RequestBody CreateInstructorRequest request);

  @PatchMapping("/instructors/{instructorId}")
  @Operation(summary = "Update instructor")
  ResponseEntity<AdminInstructorDetailResponse> updateInstructor(
      @PathVariable UUID instructorId, @Valid @RequestBody UpdateInstructorRequest request);

  @DeleteMapping("/instructors/{instructorId}")
  @Operation(summary = "Remove instructor capability while preserving user account")
  ResponseEntity<Void> deleteInstructor(@PathVariable UUID instructorId);

  @PostMapping("/courses/{courseId}/instructors")
  @Operation(summary = "Assign instructor to course")
  ResponseEntity<Void> assignInstructorToCourse(
      @PathVariable UUID courseId, @Valid @RequestBody AssignInstructorToCourseRequest request);

  // ===== LIVE CLASS MANAGEMENT =====
  @GetMapping("/live-classes")
  @Operation(summary = "List all live classes")
  @ApiResponses(
      value = {
        @ApiResponse(responseCode = "200", description = "Live classes retrieved"),
        @ApiResponse(responseCode = "401", description = "Unauthorized"),
        @ApiResponse(responseCode = "403", description = "Insufficient permissions")
      })
  ResponseEntity<Page<AdminLiveClassSummaryResponse>> listLiveClasses(
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int size,
      @RequestParam(required = false) List<LiveClassStatus> status);

  // ===== QUIZ MANAGEMENT =====
  @PostMapping("/sections/{sectionId}/quizzes")
  @Operation(summary = "Create quiz")
  @PreAuthorize("@courseContentAccessService.section(#sectionId, authentication)")
  ResponseEntity<AdminQuizDetailResponse> createQuiz(
      @PathVariable UUID sectionId, @Valid @RequestBody CreateQuizRequest request);

  @PatchMapping("/quizzes/{quizId}")
  @Operation(summary = "Update quiz")
  @PreAuthorize("@courseContentAccessService.quiz(#quizId, authentication)")
  ResponseEntity<AdminQuizDetailResponse> updateQuiz(
      @PathVariable UUID quizId, @Valid @RequestBody UpdateQuizRequest request);

  @GetMapping("/quizzes/{quizId}")
  @Operation(summary = "Read quiz settings, questions and answer choices for editing")
  @PreAuthorize("@courseContentAccessService.quiz(#quizId, authentication)")
  ResponseEntity<AdminQuizDetailResponse> getQuiz(@PathVariable UUID quizId);

  @PostMapping("/quizzes/{quizId}/publish")
  @Operation(summary = "Publish quiz")
  @PreAuthorize("@courseContentAccessService.quiz(#quizId, authentication)")
  ResponseEntity<Void> publishQuiz(@PathVariable UUID quizId);

  @PostMapping("/quizzes/{quizId}/unpublish")
  @Operation(summary = "Unpublish quiz")
  @PreAuthorize("@courseContentAccessService.quiz(#quizId, authentication)")
  ResponseEntity<Void> unpublishQuiz(@PathVariable UUID quizId);

  @DeleteMapping("/quizzes/{quizId}")
  @Operation(summary = "Delete quiz when no student attempts exist")
  @PreAuthorize("@courseContentAccessService.quiz(#quizId, authentication)")
  ResponseEntity<Void> deleteQuiz(@PathVariable UUID quizId);

  // ===== ORDER MANAGEMENT =====
  @GetMapping("/orders")
  @Operation(summary = "List orders")
  ResponseEntity<List<AdminOrderSummaryResponse>> listOrders();

  @GetMapping("/orders/{orderId}")
  @Operation(summary = "Get order details")
  ResponseEntity<AdminOrderDetailResponse> getOrder(@PathVariable UUID orderId);

  @PatchMapping("/orders/{orderId}")
  @Operation(summary = "Update order")
  ResponseEntity<AdminOrderDetailResponse> updateOrder(
      @PathVariable UUID orderId, @Valid @RequestBody UpdateOrderRequest request);

  @PostMapping("/certificates/{certificateId}/revoke")
  @Operation(summary = "Revoke an issued certificate")
  ResponseEntity<Void> revokeCertificate(
      @PathVariable UUID certificateId,
      @Valid @RequestBody RevokeCertificateRequest request,
      Authentication authentication);

  @PostMapping("/certificates/{certificateId}/reinstate")
  @Operation(summary = "Reinstate certificate")
  ResponseEntity<Void> reinstateCertificate(@PathVariable UUID certificateId);
}
