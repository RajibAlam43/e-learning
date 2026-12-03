// Isolated SSR fixtures for teacher-course-management-smoke.js. No database or hosted APIs.
const http = require('node:http');
const id = '11111111-1111-4111-8111-111111111111';
const secondId = '22222222-2222-4222-8222-222222222222';
const blueprintId = '33333333-3333-4333-8333-333333333333';
const program = {
  id: '44444444-4444-4444-8444-444444444444', title: 'Islamic Studies Diploma', slug: 'blueprint-program', collectionType: 'DIPLOMA', description: 'A program with a choice of course offerings.', priceBdt: 3000, courseCount: 1,
  courses: [{ id: blueprintId, courseTemplateId: blueprintId, title: 'Arabic I', description: 'The advertised course definition.', credits: 3, isMandatory: true, position: 1, available: true, lessonCount: 12, videoCount: 8, quizCount: 2, liveSessionCount: 4, recordedHoursCount: 6,
    offerings: [
      { courseId: id, title: 'Arabic I · Morning batch', slug: 'arabic-morning', priceBdt: 1500, studyMode: 'COHORT_BASED', startsAt: '2030-01-01T00:00:00Z', endsAt: '2030-06-30T00:00:00Z', timezone: 'Asia/Dhaka', enrollable: true, instructorNames: ['Teacher Rahman'], classTimes: [{ startsAt: '2030-01-07T03:00:00Z', endsAt: '2030-01-07T04:00:00Z' }] },
      { courseId: secondId, title: 'Arabic I · Evening batch', slug: 'arabic-evening', priceBdt: 1800, studyMode: 'COHORT_BASED', startsAt: '2030-01-01T00:00:00Z', endsAt: '2030-06-30T00:00:00Z', timezone: 'Asia/Dhaka', enrollable: true, instructorNames: ['Teacher Karim'], classTimes: [{ startsAt: '2030-01-07T13:00:00Z', endsAt: '2030-01-07T14:00:00Z' }] },
    ] }],
};
http.createServer((req, res) => {
  const path = req.url.split('?')[0];
  let body = [];
  if (path === '/public/collections/blueprint-program') body = program;
  else if (path === '/public/collections') body = { content: [program], totalPages: 1, totalElements: 1 };
  else if (path.startsWith('/public/courses/')) body = { id, title: 'Arabic offering', slug: path.split('/').at(-1), studyMode: 'COHORT_BASED', credits: 3, sections: [], instructors: [], lessonCount: 12, quizCount: 2, liveSessionCount: 4 };
  else if (path === '/public/courses') body = { content: [], totalElements: 0, totalPages: 0 };
  res.setHeader('Content-Type', 'application/json'); res.end(JSON.stringify(body));
}).listen(18080, '127.0.0.1', () => console.log('Teacher management SSR fixture on 18080'));
