/** Keep a playing native video playing through iOS/standard fullscreen exit. */
export function keepPlaybackOnFullscreenExit(video: HTMLVideoElement) {
  let fullscreen = false
  let playing = !video.paused
  let pauseTimer: ReturnType<typeof setTimeout> | undefined
  let frame: number | undefined
  const clearPause = () => { clearTimeout(pauseTimer); pauseTimer = undefined }
  const onPlay = () => { clearPause(); playing = true }
  const onPause = () => {
    clearPause()
    // Native iOS may dispatch pause immediately before its fullscreen-exit event.
    if (fullscreen) pauseTimer = setTimeout(() => { playing = false }, 200)
    else playing = false
  }
  const enter = () => { fullscreen = true; playing = !video.paused }
  const exit = () => {
    if (!fullscreen) return
    fullscreen = false
    clearPause()
    const resume = playing && !video.ended
    frame = requestAnimationFrame(() => {
      if (resume && video.isConnected && !video.ended && !video.error && document.visibilityState === 'visible' && video.paused) {
        void video.play().catch(() => { /* Browser playback permissions still apply. */ })
      }
    })
  }
  const change = () => {
    const element = document.fullscreenElement
    if (element && (element === video || element.contains(video))) enter()
    else exit()
  }
  video.addEventListener('playing', onPlay)
  video.addEventListener('pause', onPause)
  video.addEventListener('webkitbeginfullscreen', enter)
  video.addEventListener('webkitendfullscreen', exit)
  document.addEventListener('fullscreenchange', change)
  return () => {
    clearPause()
    if (frame !== undefined) cancelAnimationFrame(frame)
    video.removeEventListener('playing', onPlay)
    video.removeEventListener('pause', onPause)
    video.removeEventListener('webkitbeginfullscreen', enter)
    video.removeEventListener('webkitendfullscreen', exit)
    document.removeEventListener('fullscreenchange', change)
  }
}
