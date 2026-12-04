// Keep these aligned with the learner-only responsive classes in the shells.
// Navigation yields space first; course content remains beside the lesson longer.
export const LEARNING_NAVIGATION_MEDIA_QUERY = '(min-width: 1280px)'
export const LEARNING_CONTENT_MEDIA_QUERY = '(min-width: 960px)'

export function isCourseLearningRoute(pathname: string) {
  return /^\/student\/courses\/[^/]+\/?$/.test(pathname)
    || /^\/(admin|instructor)\/(courses|course-blueprints)\/[^/]+\/preview\/?$/.test(pathname)
}
