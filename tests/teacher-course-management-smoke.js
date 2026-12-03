// Run isolated SSR fixture: node tests/teacher-course-management-fixture.cjs
// In apps/web: API_URL=http://127.0.0.1:18080 NEXT_PUBLIC_API_URL=http://127.0.0.1:18080 npm run dev -- --hostname 127.0.0.1 --port 3024
// playwright-cli -s=elearning-all-tests run-code --filename=tests/teacher-course-management-smoke.js
async page => {
  const origin = 'http://127.0.0.1:3024';
  const id = '11111111-1111-4111-8111-111111111111';
  const sectionId = '55555555-5555-4555-8555-555555555555';
  const lessonId = '66666666-6666-4666-8666-666666666666';
  const blueprintId = '33333333-3333-4333-8333-333333333333';
  const errors = [], mutations = [], resources = [], announcements = [];
  let course = { courseId: id, courseTemplateId: blueprintId, title: 'Arabic I', titleEn: 'Arabic I', slug: 'arabic-morning', status: 'DRAFT', credits: 3, priceBdt: 1500, studyMode: 'COHORT_BASED', categories: [], instructors: [], lessonCount: 12, videoCount: 8, quizCount: 2, liveSessionCount: 4, recordedHoursCount: 6, sections: [{ sectionId, title: 'Week one', slug: 'week-one', position: 1, status: 'DRAFT', items: [{ itemId: lessonId, itemType: 'LESSON', position: 1, lesson: { lessonId, title: 'First lesson', slug: 'first-lesson', position: 1, status: 'DRAFT', lessonType: 'VIDEO', isFree: false } }] }] };
  page.on('pageerror', error => errors.push(error.message));
  page.on('dialog', dialog => dialog.accept());
  await page.route('**/*', async route => {
    const request = route.request(), url = new URL(request.url()), path = url.pathname, method = request.method();
    const reply = (body, status = 200) => route.fulfill({ status, contentType: 'application/json', headers: { 'access-control-allow-origin': origin, 'access-control-allow-credentials': 'true', 'access-control-allow-headers': '*', 'access-control-allow-methods': 'GET,POST,PATCH,PUT,OPTIONS' }, body: JSON.stringify(body) });
    if (method === 'OPTIONS') return reply({});
    if (path === '/api/auth/refresh') return reply({ accessToken: 'teacher-test-token' });
    if (path === '/me') return reply({ id, fullName: 'Teacher Rahman', roles: ['INSTRUCTOR'] });
    if (request.resourceType() === 'document' || request.headers().rsc || request.headers()['next-router-prefetch']) return route.continue();
    if (path === '/instructor/dashboard') return reply({ assignedCourses: [{ courseId: id, courseName: course.titleEn, courseSlug: 'arabic-morning' }], upcomingLiveClasses: [] });
    if (path === '/admin/courses/' + id) return reply(course);
    if (path === '/instructor/courses/' + id && method === 'PATCH') {
      const body = JSON.parse(request.postData());
      for (const key of ['priceBdt', 'isFree', 'credits', 'semesterId', 'capacity', 'enrollmentStartsAt', 'startsAt', 'studyMode']) if (key in body) throw Error('Teacher editor sent admin field: ' + key);
      mutations.push({ path, method, body }); course = { ...course, ...body }; return reply(course);
    }
    if (path === '/admin/categories') return reply([]);
    if (path === '/admin/lessons/' + lessonId) return reply({ ...course.sections[0].items[0].lesson, sectionId, resources });
    if (path === '/admin/lessons/' + lessonId + '/resources/upload-url') return reply({ uploadUrl: 'http://127.0.0.1:18080/uploads/guide', objectKey: `lesson-resources/${lessonId}/guide-12345678.pdf`, method: 'PUT' });
    if (path === '/uploads/guide' && method === 'PUT') { mutations.push({ path, method }); return reply({}); }
    if (path === '/admin/lessons/' + lessonId + '/resources' && method === 'POST') { const body = JSON.parse(request.postData()); mutations.push({ path, method, body }); const resource = { resourceId: 'resource-id', ...body }; resources.push(resource); return reply(resource); }
    if (path === '/admin/lessons/' + lessonId + '/publish' || path === '/admin/lessons/' + lessonId + '/unpublish') { mutations.push({ path, method }); course.sections[0].items[0].lesson.status = path.endsWith('/unpublish') ? 'DRAFT' : 'PUBLISHED'; return reply({}); }
    if (path === `/instructor/courses/${id}/students`) return reply({ content: [{ studentId: 'student-id', name: 'Amina Student', status: 'ACTIVE', progress: { completionPercentage: 50, completedLessons: 2, totalLessons: 4, completedQuizzes: 1, totalQuizzes: 2, completedLiveClasses: 0, totalLiveClasses: 1 } }], page: 0, totalPages: 1 });
    if (path === `/instructor/courses/${id}/announcements`) {
      if (method === 'POST') { const body = JSON.parse(request.postData()); mutations.push({ path, method, body }); const item = { announcementId: 'announcement-id', createdAt: '2030-01-01T00:00:00Z', ...body }; announcements.unshift(item); return reply(item, 201); }
      return reply({ content: announcements, page: 0, totalPages: 1 });
    }
    // Public program SSR and hydration use the same isolated fixture API.
    if (path.startsWith('/public/')) return route.continue();
    if (url.origin === origin) return route.continue();
    return reply([]);
  });
  await page.context().addCookies([{ name: 'session', value: '1', url: origin }, { name: 'locale', value: 'en', url: origin }, { name: 'user_roles', value: encodeURIComponent('["INSTRUCTOR"]'), url: origin }]);
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto(origin + '/instructor/courses');
  const link = page.getByRole('link').filter({ has: page.getByRole('heading', { name: 'Arabic I', exact: true }) });
  await link.click();
  await page.waitForURL(origin + '/instructor/courses/' + id);
  await page.getByRole('button', { name: 'Edit Course', exact: true }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByRole('spinbutton', { name: 'Lessons', exact: true }).fill('20');
  await dialog.getByPlaceholder('Course title', { exact: true }).fill('Arabic I - Teacher update');
  if (await dialog.getByText('Course credits', { exact: true }).count() || await dialog.getByText('Price (BDT)', { exact: true }).count()) throw Error('Teacher editor exposed academic or price controls');
  await dialog.getByRole('button', { name: 'Save Changes', exact: true }).click();
  await dialog.waitFor({ state: 'hidden' });
  if (course.lessonCount !== 20) throw Error('Teacher count edit was not saved');
  await page.getByRole('tab', { name: 'Curriculum', exact: true }).click();
  const lesson = page.locator('li').filter({ has: page.getByText('First lesson', { exact: true }) });
  await lesson.getByRole('button', { name: 'Publish', exact: true }).click();
  await lesson.getByRole('button', { name: 'Unpublish', exact: true }).click();
  await lesson.getByRole('button', { name: 'Content', exact: true }).click();
  await page.getByRole('heading', { name: 'Lesson content', exact: true }).waitFor();
  await page.locator('input[type="file"]').setInputFiles({ name: 'guide.pdf', mimeType: 'application/pdf', buffer: Buffer.from('%PDF-1.4\n%%EOF') });
  await page.getByText('guide', { exact: true }).waitFor();
  if (resources.length !== 1 || resources[0].resourceType !== 'PDF') throw Error('PDF was not attached');
  await page.getByRole('button', { name: 'Close', exact: true }).click();
  await page.getByRole('tab', { name: 'Students', exact: true }).click();
  await page.getByRole('heading', { name: 'Amina Student', exact: true }).waitFor();
  await page.getByText('50%', { exact: true }).waitFor();
  await page.getByRole('tab', { name: 'Announcements', exact: true }).click();
  await page.getByLabel('Announcement title', { exact: true }).fill('Prepare for next class');
  await page.getByLabel('Message', { exact: true }).fill('Read the attached PDF before our next meeting.');
  await page.getByRole('button', { name: 'Publish announcement', exact: true }).click();
  await page.getByRole('heading', { name: 'Prepare for next class', exact: true }).waitFor();
  if (await page.getByRole('combobox').count()) throw Error('Announcements must already target this offering');
  await page.waitForTimeout(3500);
  for (const width of [1280, 390]) {
    await page.setViewportSize({ width, height: 900 });
    if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth)) throw Error('Teacher layout overflow at ' + width);
    await page.screenshot({ path: `/tmp/gii-teacher-announcements-${width}.png`, fullPage: true, animations: 'disabled' });
  }
  await page.goto(origin + '/programs/blueprint-program');
  await page.getByRole('button', { name: 'Expand: Arabic I', exact: true }).click();
  await page.getByRole('heading', { name: 'Available offerings', exact: true }).waitFor();
  await page.getByText('Teacher Rahman', { exact: true }).first().waitFor();
  await page.getByText('Teacher Karim', { exact: true }).first().waitFor();
  await page.getByText('12 lessons', { exact: true }).waitFor();
  await page.getByRole('button', { name: 'Add to cart: Arabic I · Morning batch', exact: true }).click();
  await page.getByRole('button', { name: 'Add to cart: Arabic I · Evening batch', exact: true }).click();
  const selected = await page.evaluate(() => JSON.parse(localStorage.getItem('lms-cart')).state.items);
  if (selected.length !== 1 || selected[0].id !== '22222222-2222-4222-8222-222222222222') throw Error('Cart must contain the chosen offering, not its blueprint');
  await page.getByRole('button', { name: 'Remove from cart: Arabic I', exact: true }).click();
  if (await page.evaluate(() => JSON.parse(localStorage.getItem('lms-cart')).state.items.length)) throw Error('Clicking the course cart must deselect its offering');
  await page.waitForTimeout(3500);
  for (const width of [1280, 390]) {
    await page.setViewportSize({ width, height: 900 });
    if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth)) throw Error('Program layout overflow at ' + width);
    await page.evaluate(() => { document.documentElement.style.scrollBehavior = 'auto'; window.scrollTo(0, 0) });
    await page.screenshot({ path: `/tmp/gii-program-offerings-${width}.png`, fullPage: true, animations: 'disabled' });
  }
  if (errors.length) throw Error(errors.join('\n'));
  return { mutations: mutations.length, pdfResources: resources.length, announcements: announcements.length, layouts: [1280, 390], errors };
}
