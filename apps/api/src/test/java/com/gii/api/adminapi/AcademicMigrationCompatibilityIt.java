package com.gii.api.adminapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gii.api.testsupport.SharedPostgresContainer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Rehearse the actual pre-academic upgrade against an owned, disposable database. */
@Tag("integration")
class AcademicMigrationCompatibilityIt {
  private static final List<String> TABLES =
      List.of(
          "users",
          "course_templates",
          "course_offerings",
          "collections",
          "collection_courses",
          "orders",
          "order_items",
          "order_item_courses",
          "enrollments",
          "collection_enrollments",
          "certificates");
  private static final String ADDED_COLUMNS =
      "ARRAY['credits','semester_id','required_credits',"
          + "'elective_credit_limit','expected_duration_months','access_duration_months',"
          + "'program_snapshot','program_access_managed','independent_access_available',"
          + "'independent_access_expires_at','term_label','outcomes','outcomes_en',"
          + "'requirements','requirements_en','featured_instructor_ids',"
          + "'lesson_count','video_count','semester_course_limit','semester_credit_limit',"
          + "'curriculum_semester','preferred_program_id','onboarding_pending',"
          + "'coverage_program_enrollment_id','coverage_semester_enrollment_id',"
          + "'coverage_credits','checkout_position']";

  @Test
  void realUpgradePreservesHistoryAndReadOnlyReviewNeverAwardsHistoricalCredits() throws Exception {
    final var db = SharedPostgresContainer.INSTANCE;
    final var name =
        "academic_migration_" + UUID.randomUUID().toString().replace("-", "") + "_test";
    final var url = db.getJdbcUrl().substring(0, db.getJdbcUrl().lastIndexOf('/') + 1) + name;
    try (var maintenance =
        DriverManager.getConnection(db.getJdbcUrl(), db.getUsername(), db.getPassword())) {
      try (var command = maintenance.createStatement()) {
        command.execute("CREATE DATABASE " + name);
      }
      try {
        Flyway.configure()
            .dataSource(url, db.getUsername(), db.getPassword())
            .locations("classpath:db/migration")
            .target("23")
            .load()
            .migrate();
        try (var connection =
            DriverManager.getConnection(url, db.getUsername(), db.getPassword())) {
          try (var fixture = getClass().getResourceAsStream("/fixtures/academics-v23.sql");
              var statement = connection.createStatement()) {
            statement.execute(new String(fixture.readAllBytes(), StandardCharsets.UTF_8));
          }
          final var before = snapshot(connection);
          final var flyway =
              Flyway.configure()
                  .dataSource(url, db.getUsername(), db.getPassword())
                  .locations("classpath:db/migration")
                  .load();
          Flyway.configure()
              .dataSource(url, db.getUsername(), db.getPassword())
              .locations("classpath:db/migration")
              .target("37")
              .load()
              .migrate();
          try (var fixture = getClass().getResourceAsStream("/fixtures/offering-content-v37.sql");
              var statement = connection.createStatement()) {
            statement.execute(new String(fixture.readAllBytes(), StandardCharsets.UTF_8));
          }
          flyway.migrate();
          flyway.validate();
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM lesson_progress p JOIN lessons l ON l.id=p.l"
                          + "esson_id JOIN course_sections s ON s.id=l.section_id JOIN enrollm"
                          + "ents e ON e.id=p.enrollment_id WHERE s.course_offering_id=e.cours"
                          + "e_offering_id"))
              .isEqualTo("2");
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM quiz_attempts a JOIN quizzes q ON q.id=a.qui"
                          + "z_id JOIN course_sections s ON s.id=q.section_id JOIN enrollments"
                          + " e ON e.id=a.enrollment_id WHERE s.course_offering_id=e.course_of"
                          + "fering_id AND a.score_pct=100 AND a.passed"))
              .isEqualTo("2");
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM quiz_attempt_answers a JOIN quiz_questions q"
                          + " ON q.id=a.question_id JOIN quiz_choices c ON c.id=a.choice_id JO"
                          + "IN quiz_attempts t ON t.id=a.attempt_id WHERE q.quiz_id=t.quiz_id"
                          + " AND c.question_id=q.id AND c.is_correct"))
              .isEqualTo("2");
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM live_classes l JOIN live_class_slots slot ON"
                          + " slot.id=l.live_class_slot_id JOIN course_sections s ON s.id=slot"
                          + ".section_id WHERE s.course_offering_id=l.course_offering_id AND l"
                          + ".status='COMPLETED'"))
              .isEqualTo("1");
          assertThat(query(connection, "SELECT count(DISTINCT p.lesson_id) FROM lesson_progress p"))
              .isEqualTo("2");
          try (var statement = connection.createStatement()) {
            statement.execute(
                "UPDATE course_templates SET preview_lesson_id=NULL WHERE id='0000"
                    + "0000-0000-0000-0000-000000000011'");
          }
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM collection_courses cc JOIN "
                          + "course_offerings c ON cc.linked_course_offering_id=c.id "
                          + "WHERE cc.course_template_id=c.course_template_id"))
              .isEqualTo(query(connection, "SELECT count(*) FROM collection_courses"));
          assertThat(query(connection, "SELECT count(*) FROM users WHERE onboarding_pending"))
              .isEqualTo("0");
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM collection_courses WHERE curriculum_semester<>1"))
              .isEqualTo("0");
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM orders WHERE preferred_program_id IS NOT NULL"))
              .isEqualTo("0");
          assertThat(
                  query(
                      connection,
                      "SELECT count(*) FROM order_items WHERE"
                          + " coverage_program_enrollment_id IS NOT NULL"
                          + " OR coverage_semester_enrollment_id IS NOT NULL"
                          + " OR coverage_credits IS NOT NULL OR checkout_position IS NOT NULL"))
              .isEqualTo("0");
          assertThat(snapshot(connection)).isEqualTo(before);
          assertThat(query(connection, "SELECT count(*) FROM academic_achievements"))
              .isEqualTo("0");
          assertThat(query(connection, "SELECT count(*) FROM program_course_registrations"))
              .isEqualTo("0");
          final var json = new ObjectMapper();
          final var paid =
              json.readTree(
                  query(
                      connection,
                      "SELECT program_snapshot::text FROM collection_enrollments "
                          + "WHERE source_order_item_id IS NOT NULL"));
          assertThat(paid.path("requiredCredits").isNull()).isTrue();
          assertThat(paid.path("courses").get(0).path("courseId").asText())
              .isEqualTo("00000000-0000-0000-0000-000000000021");
          final var manual =
              json.readTree(
                  query(
                      connection,
                      "SELECT program_snapshot::text FROM collection_enrollments "
                          + "WHERE source_order_item_id IS NULL"));
          assertThat(manual.path("courses").get(0).path("courseId").asText())
              .isEqualTo("00000000-0000-0000-0000-000000000022");
          assertThatThrownBy(
                  () -> {
                    try (var statement = connection.createStatement()) {
                      statement.execute(
                          "UPDATE collection_enrollments SET program_snapshot='{}'::jsonb");
                    }
                  })
              .hasMessageContaining("Purchased program requirements are immutable");
          final var review = runReview(connection);
          assertThat(review.path("transaction_read_only").asText()).isEqualTo("on");
          assertThat(review.path("historical_backfill_applied").asBoolean()).isFalse();
          assertThat(review.path("historical_credit_candidates").size()).isEqualTo(1);
          assertThat(
                  review
                      .path("historical_credit_candidates")
                      .get(0)
                      .path("completed_cohorts")
                      .asInt())
              .isEqualTo(2);
          assertThat(
                  review
                      .path("review_counts")
                      .path("purchased_courses_missing_from_snapshot")
                      .asInt())
              .isZero();
          try (var statement = connection.createStatement()) {
            statement.execute(
                "UPDATE course_templates SET preview_lesson_id=NULL WHERE id='0000"
                    + "0000-0000-0000-0000-000000000011'");
          }
          assertThat(snapshot(connection)).isEqualTo(before);
          assertThat(query(connection, "SELECT count(*) FROM academic_achievements"))
              .isEqualTo("0");
          assertThat(flyway.migrate().migrationsExecuted).isZero();
        }
      } finally {
        try (var command = maintenance.createStatement()) {
          command.execute("DROP DATABASE " + name + " WITH (FORCE)");
        }
      }
    }
  }

  private Map<String, List<String>> snapshot(Connection connection) throws Exception {
    final var result = new LinkedHashMap<String, List<String>>();
    for (String table : TABLES) {
      final var rows = new java.util.ArrayList<String>();
      try (var statement = connection.createStatement();
          var rs =
              statement.executeQuery(
                  "SELECT (to_jsonb(t) - "
                      + ADDED_COLUMNS
                      + " - ARRAY['weekly_timetable','semester_course_ids']"
                      + (table.equals("course_templates")
                          ? " - ARRAY['slug','study_mode','status','managed_workflow']"
                          : "")
                      + (table.equals("collection_courses")
                          ? " - ARRAY['linked_course_offering_id','course_template_id']"
                          : "")
                      + (table.equals("course_offerings")
                          ? " - ARRAY['title','title_en','thumbnail_object_key','youtube_video"
                              + "_id','short_description','short_description_en','description','de"
                              + "scription_en','highlights','highlights_en','course_outcomes','cou"
                              + "rse_outcomes_en','requirements','requirements_en','prerequisites'"
                              + ",'prerequisites_en','level','language','lesson_count','video_coun"
                              + "t','live_session_count','quiz_count','recorded_hours_count','prev"
                              + "iew_lesson_id','estimated_duration_minutes','target_audience','ta"
                              + "rget_audience_en']"
                          : "")
                      + ")::text FROM "
                      + table
                      + " t ORDER BY 1")) {
        while (rs.next()) {
          rows.add(rs.getString(1));
        }
      }
      result.put(table, rows);
    }
    return result;
  }

  private String query(Connection connection, String sql) throws Exception {
    try (var statement = connection.createStatement();
        var rs = statement.executeQuery(sql)) {
      rs.next();
      return rs.getString(1);
    }
  }

  private com.fasterxml.jackson.databind.JsonNode runReview(Connection connection)
      throws Exception {
    String result = null;
    try (var statement = connection.createStatement()) {
      boolean hasResult =
          statement.execute(
              Files.readString(Path.of("../../deploy/db/academic-migration-review.sql")));
      while (true) {
        if (hasResult) {
          try (var rows = statement.getResultSet()) {
            if (rows.next()) {
              result = rows.getString(1);
            }
          }
        } else if (statement.getUpdateCount() == -1) {
          break;
        }
        hasResult = statement.getMoreResults();
      }
    }
    return new ObjectMapper().readTree(result);
  }
}
