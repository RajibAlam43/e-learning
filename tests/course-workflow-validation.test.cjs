const { test, afterEach } = require('node:test')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const { createRequire } = require('node:module')
const vm = require('node:vm')
const web = path.resolve(__dirname, '../apps/web')
const webRequire = createRequire(path.join(web, 'package.json'))
const ts = webRequire('typescript')
const cache = new Map()
function load(relative) {
  const file = path.join(web, 'src', relative + '.ts')
  if (cache.has(file)) return cache.get(file).exports
  const module = { exports: {} }; cache.set(file, module)
  const js = ts.transpileModule(fs.readFileSync(file, 'utf8'), { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true } }).outputText
  const compiled = vm.runInThisContext(`(function(require,module,exports){${js}\n})`, { filename: file })
  compiled(name => name.startsWith('@/') ? load(name.slice(2)) : webRequire(name), module, module.exports)
  return module.exports
}
const { courseSchema } = load('lib/course-create-schema')
const base = { credits: 3, title: 'Course', slug: 'course', level: 'BEGINNER', language: 'BN', studyMode: 'COHORT_BASED', lessonCount: 0, videoCount: 0, quizCount: 0, liveSessionCount: 0, recordedHoursCount: 0, categoryIds: ['category'] }

test('cohort creation accepts definition fields and rejects every offering-only field', () => {
  assert.equal(courseSchema.safeParse(base).success, true)
  for (const [field, value] of Object.entries({ semesterId: 'semester', timezone: 'Asia/Dhaka', startsAt: '2030-01-01', endsAt: '2030-02-01', enrollmentStartsAt: '2029-12-01', enrollmentEndsAt: '2030-01-01', capacity: 0, priceBdt: 0, isFree: false, accessDurationDays: 180 })) {
    assert.equal(courseSchema.safeParse({ ...base, [field]: value }).success, false, field)
  }
})
test('self-paced creation accepts pricing/access settings, requires core fields and excludes cohort settings', () => {
  const course = { ...base, studyMode: 'SELF_PACED', priceBdt: 500, accessDurationDays: 180 }
  assert.equal(courseSchema.safeParse(course).success, true)
  assert.equal(courseSchema.safeParse({ ...course, isFree: true }).success, false)
  assert.equal(courseSchema.safeParse({ ...course, isFree: true, priceBdt: 0 }).success, true)
  assert.equal(courseSchema.safeParse({ ...course, startsAt: '2030-01-01' }).success, false)
  for (const field of ['title', 'slug', 'credits', 'categoryIds', 'level', 'language', 'studyMode']) {
    const copy = { ...course }; delete copy[field]
    assert.equal(courseSchema.safeParse(copy).success, false, field)
  }
})

const { useStaffErrors } = load('lib/staff-errors')
const { apiClient } = load('lib/api-client')
afterEach(() => { useStaffErrors.getState().clear(); delete global.window })
function staffPage() { global.window = { location: { pathname: '/admin/courses' } } }

test('all protected API failures retain messages, field errors and log references; successful retry resolves them', async () => {
  staffPage()
  apiClient.defaults.adapter = async config => { throw { config, response: { status: 400, headers: { 'x-request-id': 'request-123' }, data: { detail: 'Live class cannot start before the course offering', errors: [{ field: 'startsAt', message: 'Choose a date within the offering' }] } } } }
  await assert.rejects(apiClient.post('/admin/courses/course/live-classes', {}), error => {
    assert.ok(error instanceof Error)
    assert.equal(error.message, 'Live class cannot start before the course offering')
    assert.equal(error.requestId, 'request-123')
    assert.equal(error.fields[0].field, 'startsAt')
    return true
  })
  assert.equal(useStaffErrors.getState().errors.length, 1)
  assert.equal(useStaffErrors.getState().errors[0].message, 'Live class cannot start before the course offering')
  apiClient.defaults.adapter = async config => ({ data: {}, status: 200, statusText: 'OK', headers: {}, config })
  await apiClient.post('/admin/courses/course/live-classes', {})
  assert.equal(useStaffErrors.getState().errors.length, 0)
})
test('connection errors and timeouts explain uncertainty and never invent a server reference', async () => {
  staffPage()
  for (const [code, expected] of [['ERR_NETWORK', /Unable to reach/], ['ETIMEDOUT', /outcome is unconfirmed/]]) {
    apiClient.defaults.adapter = async config => { throw { config, code } }
    await assert.rejects(apiClient.get('/admin/students'), error => { assert.match(error.message, expected); assert.equal(error.requestId, undefined); return true })
  }
})
test('public lookups and student failures never populate a staff error panel', async () => {
  staffPage()
  apiClient.defaults.adapter = async config => { throw { config, response: { status: 404, data: { detail: 'Not found' } } } }
  await assert.rejects(apiClient.get('/public/courses/unused-slug'))
  assert.equal(useStaffErrors.getState().errors.length, 0)
  window.location.pathname = '/student/courses'
  await assert.rejects(apiClient.get('/student/courses/missing'))
  assert.equal(useStaffErrors.getState().errors.length, 0)
})
