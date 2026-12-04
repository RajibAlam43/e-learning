# Lesson progress and timed quizzes

A lesson's completion check can be toggled off through the course-scoped progress
endpoint with `completed: false`. Omitted completion values do not change the check;
video-position saves therefore cannot mark a lesson incomplete. Previously awarded
course/program completion, academic credits and certificates remain valid.

The course-content scroller initially reveals the current lesson. Its own scroll
position survives lesson/tab changes, without scrolling the video or overriding a
student who has begun browsing. The phone floating navigation has no extra profile
shortcut. The WhatsApp button uses the configured number/URL, with +8801811200115
as its fallback; it sits above floating dashboard navigation.

Quizzes retain the admin-configured attempt limit (default three). Repeated starts
resume an unfinished attempt rather than consuming another attempt. Selected
answers are saved to the API as drafts and can be resumed on another device. The
server checks enrollment, question/choice ownership and its deadline on every save.
Late requests cannot insert or change answers.

At timeout the server grades the saved answers normally, with unanswered questions
worth zero. History, quiz content, result and new-attempt requests close expired
attempts even if the original browser was closed. The finish endpoint is idempotent;
a new attempt remains available until the limit is reached. Question-by-question
answers and explanations are withheld by the API until the final attempt finishes.
The best passing result and previously awarded completion remain sticky.

Course creation accepts selected `prerequisiteCourseIds` atomically. These link to
other course definitions: every selected course must be completed in any batch or
covered by an approved credit waiver. Preparation notes are descriptive text and do
not enforce enrollment. Programs use the label Requirements for their public text.

Contact settings are public institute-wide information. Any subset can be saved;
empty contact fields are optional and omitted from the public contact banner.

Admin Settings → FAQs manages the bilingual Contact-page questions. Questions can
be added, removed, reordered or hidden, and changes are published only on save.
The editor initially contains the same safe defaults shown publicly. Saved empty
lists or lists with every question hidden remove the public FAQ section. English
content is optional and falls back to Bangla. Hidden questions are omitted by the
public API as well as the UI. Text, unique item IDs, visibility and list lengths
are validated server-side; no new database migration is required.
