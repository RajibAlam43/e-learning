// Isolated SSR data for course-advertised-counts-smoke.js; never connects to a database.
const http = require('node:http');
const course = { id: '11111111-1111-4111-8111-111111111111', title: 'Advertised course', slug: 'advertised-course', shortDescription: 'A complete planned course, released gradually for each cohort.', description: 'Study at your own pace with structured lessons and live classes.', priceBdt: 1500, studyMode: 'SELF_PACED', level: 'BEGINNER', language: 'EN', credits: 3, lessonCount: 30, videoCount: 24, quizCount: 0, liveSessionCount: 8, recordedHoursCount: 12, averageRating: 4.5, totalReviews: 2, instructors: [], categories: [], sections: [{ id: 'section', title: 'Available curriculum', position: 1, items: [{ itemId: 'lesson', itemType: 'LESSON', position: 1, lesson: { id: 'lesson', title: 'First released lesson', lessonType: 'VIDEO', isPreviewFree: false } }, { itemId: 'live', itemType: 'LIVE_CLASS', position: 2, liveClass: { id: 'live', title: 'Upcoming workshop', scheduled: false } }, { itemId: 'quiz', itemType: 'QUIZ', position: 3, quiz: { id: 'quiz', title: 'Published quiz', questionCount: 3 } }] }] };
http.createServer((req, res) => {
  res.setHeader('Content-Type', 'application/json');
  const path = req.url.split('?')[0];
  let body = [];
  if (path === '/public/courses/advertised-course') body = course;
  else if (path === '/public/courses') body = { content: [course], page: 0, size: 20, totalPages: 1, totalElements: 1 };
  else if (path === '/public/collections') body = { content: [], totalPages: 0, totalElements: 0 };
  res.end(JSON.stringify(body));
}).listen(18080, '127.0.0.1', () => console.log('Isolated SSR fixture API on 18080'));
