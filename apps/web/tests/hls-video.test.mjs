import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import { runInNewContext } from 'node:vm'
import ts from 'typescript'

const hook = ts.transpileModule(readFileSync(new URL('../src/hooks/useHlsVideo.ts', import.meta.url), 'utf8'), {
  compilerOptions: { module: ts.ModuleKind.CommonJS, esModuleInterop: true },
}).outputText

const chrome = 'Mozilla/5.0 AppleWebKit/537.36 Chrome/147.0.0.0 Safari/537.36'
const safari = 'Mozilla/5.0 AppleWebKit/605.1.15 Version/26.0 Safari/605.1.15'
const iosChrome = 'Mozilla/5.0 (iPhone) AppleWebKit/605.1.15 CriOS/147.0 Mobile/15E148 Safari/604.1'
const manifest = 'https://stream.mux.com/lesson.m3u8?token=signed-token'

function mount({ userAgent = chrome, nativeSupport = 'maybe', mseSupport = true, src = manifest } = {}) {
  const effects = []
  const players = []
  const errors = []
  let refCount = 0
  const video = Object.assign(new EventTarget(), {
    src: '', currentTime: 0, paused: true, ended: false,
    canPlayType: () => nativeSupport,
    removeAttribute: () => { video.src = '' },
    pause: () => { video.paused = true },
    load: () => {},
  })
  class Hls {
    static Events = { ERROR: 'error' }
    static isSupported = () => mseSupport
    constructor() { players.push(this) }
    on() {}
    loadSource(source) { this.source = source }
    attachMedia(media) { this.media = media }
    destroy() { this.destroyed = true }
  }
  const exports = {}
  runInNewContext(hook, {
    exports, URL, navigator: { userAgent }, window: { location: { href: 'https://example.test/' } },
    require: (name) => {
      if (name === 'hls.js') return Hls
      if (name === '@/lib/video-fullscreen') return { keepPlaybackOnFullscreenExit: () => () => {} }
      if (name === 'react') return {
        useRef: (value) => ({ current: refCount++ === 0 ? video : value }),
        useEffect: (effect) => effects.push(effect),
      }
      throw new Error(`Unexpected import: ${name}`)
    },
  })
  exports.useHlsVideo(src, (error) => errors.push(error))
  const cleanups = effects.map((effect) => effect())
  return { video, players, errors, unmount: () => cleanups.forEach((cleanup) => cleanup?.()) }
}

test('Chrome reporting native HLS support uses HLS.js and preserves the signed URL', () => {
  const { video, players, unmount } = mount()
  assert.equal(video.src, '')
  assert.equal(players.length, 1)
  assert.equal(players[0].source, manifest)
  assert.equal(players[0].media, video)
  video.paused = false
  unmount()
  assert.equal(video.paused, true)
  assert.equal(players[0].destroyed, true)
})

test('Safari and iOS browsers retain native playback', () => {
  for (const userAgent of [safari, iosChrome]) {
    const { video, players, unmount } = mount({ userAgent })
    assert.equal(video.src, manifest)
    assert.equal(players.length, 0)
    video.paused = false
    unmount()
    assert.equal(video.paused, true)
    assert.equal(video.src, '')
  }
})

test('native playback remains available without MSE and direct files bypass HLS.js', () => {
  const fallback = mount({ mseSupport: false })
  assert.equal(fallback.video.src, manifest)
  assert.equal(fallback.players.length, 0)
  fallback.unmount()
  const direct = mount({ src: 'https://example.test/video.mp4' })
  assert.equal(direct.video.src, 'https://example.test/video.mp4')
  assert.equal(direct.players.length, 0)
  direct.unmount()
})

test('browsers without native HLS use HLS.js or report unavailable playback', () => {
  const mse = mount({ nativeSupport: '' })
  assert.equal(mse.players.length, 1)
  mse.unmount()
  const unsupported = mount({ nativeSupport: '', mseSupport: false })
  assert.equal(unsupported.players.length, 0)
  assert.equal(unsupported.errors[0].code, 'HLS_NO_PLAYBACK_SUPPORT')
  unsupported.unmount()
})
