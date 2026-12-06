'use client'

import { keepPlaybackOnFullscreenExit } from '@/lib/video-fullscreen'
import { useEffect, useRef } from 'react'
import Hls from 'hls.js'
import type { ErrorData } from 'hls.js'

const HLS_MIME = 'application/vnd.apple.mpegurl'

export interface VideoLoadError {
  /** Where the failure originated. */
  source: 'native' | 'hls.js'
  /** Machine-readable reason (hls.js details or MediaError code). */
  code: string
  /** HTTP status when the failure was a network response. */
  status?: number
}

const NATIVE_ERROR_NAMES: Record<number, string> = {
  1: 'MEDIA_ERR_ABORTED',
  2: 'MEDIA_ERR_NETWORK',
  3: 'MEDIA_ERR_DECODE',
  4: 'MEDIA_ERR_SRC_NOT_SUPPORTED',
}

/**
 * Chromium may advertise native HLS support yet fail to play a valid manifest.
 * Prefer hls.js there; keep native playback for Safari/iOS and direct files.
 *
 * The hook owns the src: the <video> element must NOT set a src attribute.
 * Failures are reported through `onError` — element errors (native path) and
 * fatal hls.js errors (manifest/segment fetch, MSE issues).
 *
 * hls.js is imported statically on purpose: it is required for the platform's
 * core feature (Mux lessons) and a failed dynamic import previously degraded
 * to an unplayable native manifest.
 */
export function useHlsVideo(src: string | undefined, onError?: (error: VideoLoadError) => void) {
  const videoRef = useRef<HTMLVideoElement>(null)
  const previous = useRef<{ source: string; position: number; playing: boolean } | null>(null)
  // Keep the callback fresh without re-running the playback effect on every render.
  const onErrorRef = useRef(onError)
  useEffect(() => {
    onErrorRef.current = onError
  }, [onError])

  useEffect(() => {
    const video = videoRef.current
    if (!video || !src) return

    let source = src
    try {
      const url = new URL(src, window.location.href)
      source = url.origin + url.pathname
    } catch { /* Invalid media URLs are reported by the video element. */ }
    const resume = () => {
      const saved = previous.current
      if (!saved || saved.source !== source) return
      if (saved.position > 0 && saved.position < video.duration) video.currentTime = saved.position
      if (saved.playing) void video.play().catch(() => {})
      previous.current = null
    }
    video.addEventListener('loadedmetadata', resume, { once: true })
    const stopFullscreenContinuity = keepPlaybackOnFullscreenExit(video)
    let hls: Hls | null = null

    const reportNativeError = () => {
      const code = video.error?.code
      onErrorRef.current?.({
        source: 'native',
        code: NATIVE_ERROR_NAMES[code ?? -1] ?? `MEDIA_ERROR_${code ?? 'UNKNOWN'}`,
      })
    }
    video.addEventListener('error', reportNativeError)

    const isHlsManifest = /\.m3u8($|\?)/i.test(src)
    const supportsNativeHls = !!video.canPlayType(HLS_MIME)
    const prefersNativeHls = supportsNativeHls
      && /AppleWebKit/.test(navigator.userAgent)
      && !/Chrome|Chromium|Android|Edg|OPR/.test(navigator.userAgent)

    if (!isHlsManifest) {
      // Direct file (mp4) — every browser handles this natively.
      video.src = src
    } else if (prefersNativeHls) {
      // Safari and iOS browsers retain native fullscreen playback.
      video.src = src
    } else if (Hls.isSupported()) {
      hls = new Hls()
      hls.on(Hls.Events.ERROR, (_event, data: ErrorData) => {
        if (!data.fatal) return
        onErrorRef.current?.({
          source: 'hls.js',
          code: data.details,
          status: data.response?.code,
        })
      })
      hls.loadSource(src)
      hls.attachMedia(video)
    } else if (supportsNativeHls) {
      // Native HLS is still a fallback on platforms without MSE support.
      video.src = src
    } else {
      // No MSE (e.g. insecure origin) and no native HLS: nothing can play it.
      onErrorRef.current?.({ source: 'hls.js', code: 'HLS_NO_PLAYBACK_SUPPORT' })
    }

    return () => {
      previous.current = { source, position: video.currentTime, playing: !video.paused && !video.ended }
      video.removeEventListener('loadedmetadata', resume)
      stopFullscreenContinuity()
      // Stop native playback explicitly before detaching MSE or removing the node.
      video.pause()
      hls?.destroy()
      video.removeEventListener('error', reportNativeError)
      video.removeAttribute('src')
      video.load()
    }
  }, [src])

  return videoRef
}
