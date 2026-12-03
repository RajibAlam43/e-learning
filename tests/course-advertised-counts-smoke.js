// Local Next.js on 3024, with an isolated public course fixture for SSR on 18080.
// All browser API calls are intercepted; no hosted data is changed.
// Start: node tests/course-advertised-counts-fixture.cjs
// In apps/web: API_URL=http://127.0.0.1:18080 NEXT_PUBLIC_API_URL=http://127.0.0.1:18080 npm run dev -- --hostname 127.0.0.1 --port 3024
// Run: playwright-cli -s=elearning-all-tests run-code --filename=tests/course-advertised-counts-smoke.js
async page => {
  const origin = 'http://127.0.0.1:3024';
  const id = '11111111-1111-4111-8111-111111111111';
  const categoryId = '22222222-2222-4222-8222-222222222222';
  const semesterId = '33333333-3333-4333-8333-333333333333';
  const initial = { lessonCount: 20, videoCount: 16, quizCount: 4, liveSessionCount: 5, recordedHoursCount: 8 };
  const updated = { lessonCount: 30, videoCount: 24, quizCount: 0, liveSessionCount: 8, recordedHoursCount: 12 };
  const fields = [['lessonCount', 'Lessons'], ['videoCount', 'Videos'], ['quizCount', 'Quizzes'], ['liveSessionCount', 'Live classes'], ['recordedHoursCount', 'Recorded hours']];
  let course = { courseId: id, title: 'Advertised course', slug: 'advertised-course', status: 'DRAFT', credits: 3, sections: [], instructors: [], categories: [], ...initial };
  let created = false;
  const mutations = [], errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('dialog', dialog => dialog.accept());
  const summary = () => ({ ...course, id, averageRating: 4.5, totalReviews: 2, thumbnailUrl: '/images/hero-bg.png' });
  const unreviewed = () => ({ ...summary(), id: categoryId, slug: 'no-reviews', title: 'No reviews course', averageRating: null, totalReviews: 0 });
  await page.route('**/*', async route => {
    const request = route.request(), url = new URL(request.url()), path = url.pathname, method = request.method();
    const reply = (body, status = 200) => route.fulfill({ status, contentType: 'application/json', headers: { 'access-control-allow-origin': origin, 'access-control-allow-credentials': 'true', 'access-control-allow-headers': '*', 'access-control-allow-methods': 'GET,POST,PATCH,OPTIONS' }, body: JSON.stringify(body) });
    if (method === 'OPTIONS') return reply({});
    if (path === '/api/auth/refresh') return reply({ accessToken: 'counts-test-token' });
    if (path === '/me') return reply({ id, fullName: 'Counts Admin', roles: ['ADMIN'] });
    if (request.resourceType() === 'document' || request.headers().rsc || request.headers()['next-router-prefetch']) return route.continue();
    if (path === '/admin/categories') return reply([{ id: categoryId, name: 'Counts', nameEn: 'Counts' }]);
    if (path === '/public/categories') return reply([]);
    if (path === '/admin/semesters') return reply([{ semesterId, name: 'Spring 2030', code: 'SPRING-2030' }]);
    if (path === '/admin/courses' && method === 'POST') {
      const body = JSON.parse(request.postData()); mutations.push({ method, body });
      for (const [field] of fields) if (body[field] !== initial[field]) throw Error('Wrong create total: ' + field);
      course = { ...course, ...body }; created = true; return reply(course);
    }
    if (path === '/admin/courses/' + id) {
      if (method === 'PATCH') { const body = JSON.parse(request.postData()); mutations.push({ method, body }); course = { ...course, ...body }; }
      return reply(course);
    }
    if (path === '/admin/courses') return reply([course]);
    if (path.endsWith('/prerequisites')) return reply({ requiredCourses: [] });
    if (path === '/public/courses/advertised-course') return reply(created ? summary() : { detail: 'Not found' }, created ? 200 : 404);
    if (path === '/public/courses') return reply({ content: [summary(), unreviewed()], page: 0, size: 20, totalElements: 2, totalPages: 1 });
    if (path === '/public/courses/featured') return reply([summary(), unreviewed()]);
    if (path === '/public/collections') return reply({ content: [], totalPages: 0, totalElements: 0 });
    if (path === '/public/stats') return reply({ students: 0, courses: 2, programs: 0, instructors: 0 });
    if (path === '/public/reviews') return reply({ content: [] });
    if (path === '/public/settings' || path === '/admin/instructors' || path.startsWith('/public/faculty') || path === '/public/instructors' || path.endsWith('/reviews') || path === '/student/courses') return reply([]);
    if (url.origin === origin) return route.continue();
    return reply({});
  });
  await page.context().addCookies([{ name: 'session', value: '1', url: origin }, { name: 'locale', value: 'en', url: origin }, { name: 'user_roles', value: encodeURIComponent('["ADMIN"]'), url: origin }]);
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto(origin + '/admin/courses/create');
  await page.getByRole('heading', { name: 'Advertised course totals', exact: true }).waitFor();
  for (const [field, label] of fields) {
    if (await page.getByRole('spinbutton', { name: label, exact: true }).inputValue() !== '0') throw Error('New total must start at zero');
    await page.getByRole('spinbutton', { name: label, exact: true }).fill(String(initial[field]));
  }
  await page.getByPlaceholder('Course title', { exact: true }).fill('Advertised course');
  await page.getByPlaceholder('কোর্সের শিরোনাম', { exact: true }).fill('Advertised course');
  await page.getByRole('checkbox', { name: 'Counts', exact: true }).check();
  await page.getByLabel('Semester', { exact: false }).selectOption(semesterId);
  await page.getByText('✓ Slug is available', { exact: true }).waitFor();
  await page.getByRole('button', { name: 'Create Course', exact: true }).click();
  await page.getByRole('button', { name: 'Edit Course', exact: true }).waitFor();
  await page.getByRole('button', { name: 'Edit Course', exact: true }).click();
  const dialog = page.getByRole('dialog');
  for (const [field, label] of fields) {
    if (await dialog.getByRole('spinbutton', { name: label, exact: true }).inputValue() !== String(initial[field])) throw Error('Editor did not load saved total: ' + field);
    await dialog.getByRole('spinbutton', { name: label, exact: true }).fill(String(updated[field]));
  }
  await page.setViewportSize({ width: 390, height: 844 });
  await page.screenshot({ path: '/tmp/elearning-counts-admin-mobile.png', fullPage: true, animations: 'disabled' });
  await dialog.getByRole('button', { name: 'Save Changes', exact: true }).click();
  await dialog.waitFor({ state: 'hidden' });
  for (const [field] of fields) if (course[field] !== updated[field]) throw Error('Wrong update total: ' + field);
  await page.reload();
  await page.getByRole('button', { name: 'Edit Course', exact: true }).click();
  for (const [field, label] of fields) if (await dialog.getByRole('spinbutton', { name: label, exact: true }).inputValue() !== String(updated[field])) throw Error('Saved total lost after reload: ' + field);
  await dialog.getByRole('button', { name: 'Cancel', exact: true }).click();
  const layouts = [];
  for (const width of [1280, 390]) {
    await page.setViewportSize({ width, height: 900 });
    await page.goto(origin + '/courses');
    const card = page.getByRole('article').filter({ has: page.getByRole('heading', { name: 'Advertised course', exact: true }) });
    for (const text of ['30 lessons', '24 videos', '0 quizzes', '8 live classes']) await card.getByText(text, { exact: true }).waitFor();
    await card.getByRole('img', { name: 'Rated 4.5 out of 5 from 2 reviews', exact: true }).waitFor();
    const empty = page.getByRole('article').filter({ has: page.getByRole('heading', { name: 'No reviews course', exact: true }) });
    if (await empty.getByRole('img', { name: /Rated/ }).count()) throw Error('Unreviewed course has a rating');
    if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth)) throw Error('Catalog overflow at ' + width);
    await page.screenshot({ path: `/tmp/elearning-counts-catalog-${width}.png`, fullPage: true, animations: 'disabled' });
    await page.goto(origin + '/');
    for (const name of ['Courses', 'Special Courses']) {
      const section = page.locator('section').filter({ has: page.getByRole('heading', { name, exact: true }) });
      await section.getByText('24 videos', { exact: true }).first().waitFor();
      await section.getByText('0 quizzes', { exact: true }).first().waitFor();
      await section.getByRole('img', { name: 'Rated 4.5 out of 5 from 2 reviews', exact: true }).waitFor();
    }
    if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth)) throw Error('Homepage overflow at ' + width);
    await page.screenshot({ path: `/tmp/elearning-counts-home-${width}.png`, fullPage: true, animations: 'disabled' });
    await page.goto(origin + '/courses/advertised-course');
    const contents = page.getByRole('list', { name: 'Course content highlights', exact: true });
    for (const name of ['30 lessons', '24 videos', '0 quizzes', '8 live classes']) await contents.getByRole('heading', { name, exact: true }).waitFor();
    await page.getByText('1 lesson available · 1 live class', { exact: true }).waitFor();
    const related = page.getByRole('article').filter({ has: page.getByRole('heading', { name: 'No reviews course', exact: true }) });
    for (const text of ['30 lessons', '24 videos', '0 quizzes', '8 live classes']) await related.getByText(text, { exact: true }).waitFor();
    if (await page.evaluate(() => document.documentElement.scrollWidth > innerWidth)) throw Error('Detail overflow at ' + width);
    await page.screenshot({ path: `/tmp/elearning-counts-detail-${width}.png`, fullPage: true, animations: 'disabled' });
    layouts.push(width);
  }
  if (errors.length) throw Error(errors.join('\n'));
  return { savedTotals: updated, layouts, mutations: mutations.length, publishedRating: 4.5, publishedReviews: 2, browserErrors: errors };
}
