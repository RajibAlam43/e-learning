import assert from 'node:assert/strict'
import { test } from 'node:test'
import { keepPlaybackOnFullscreenExit } from '../apps/web/src/lib/video-fullscreen.ts'

async function scenario(run) {
  const prior = { document: globalThis.document, requestAnimationFrame: globalThis.requestAnimationFrame, cancelAnimationFrame: globalThis.cancelAnimationFrame }
  const document = Object.assign(new EventTarget(), { visibilityState: 'visible', fullscreenElement: null })
  const frames = []
  globalThis.document = document
  globalThis.requestAnimationFrame = fn => (frames.push(fn), frames.length)
  globalThis.cancelAnimationFrame = id => { frames[id - 1] = null }
  const video = Object.assign(new EventTarget(), { paused: false, ended: false, error: null, isConnected: true, plays: 0,
    play() { this.plays++; this.paused = false; return Promise.resolve() } })
  const stop = keepPlaybackOnFullscreenExit(video)
  const dispatch = name => video.dispatchEvent(new Event(name))
  const flush = () => { while (frames.length) frames.shift()?.() }
  try { await run({ video, document, dispatch, flush, stop }) }
  finally { stop(); Object.assign(globalThis, prior) }
}

test('a playing iPhone video resumes when native fullscreen exit pauses it', () => scenario(({ video, dispatch, flush }) => {
  dispatch('webkitbeginfullscreen'); video.paused = true; dispatch('pause'); dispatch('webkitendfullscreen'); flush()
  assert.equal(video.plays, 1)
}))
test('a deliberately paused video stays paused after fullscreen exit', () => scenario(async ({ video, dispatch, flush }) => {
  dispatch('webkitbeginfullscreen'); video.paused = true; dispatch('pause')
  await new Promise(resolve => setTimeout(resolve, 220))
  dispatch('webkitendfullscreen'); flush(); assert.equal(video.plays, 0)
}))
test('standard fullscreen exit also preserves playback', () => scenario(({ video, document, flush }) => {
  document.fullscreenElement = video; document.dispatchEvent(new Event('fullscreenchange'))
  document.fullscreenElement = null; document.dispatchEvent(new Event('fullscreenchange'))
  video.paused = true; flush(); assert.equal(video.plays, 1)
}))
test('ended videos and background tabs never restart on exit', () => scenario(({ video, document, dispatch, flush }) => {
  dispatch('webkitbeginfullscreen'); video.ended = true; video.paused = true; dispatch('webkitendfullscreen'); flush()
  assert.equal(video.plays, 0)
  video.ended = false; video.paused = false; dispatch('webkitbeginfullscreen')
  document.visibilityState = 'hidden'; video.paused = true; dispatch('webkitendfullscreen'); flush()
  assert.equal(video.plays, 0)
}))
test('unmounting removes fullscreen handlers and pending playback', () => scenario(({ video, dispatch, flush, stop }) => {
  dispatch('webkitbeginfullscreen'); video.paused = true; dispatch('webkitendfullscreen'); stop(); flush()
  assert.equal(video.plays, 0)
}))
