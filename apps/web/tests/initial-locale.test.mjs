import assert from 'node:assert/strict'
import { test } from 'node:test'
import { resolveInitialLocale } from '../src/lib/initial-locale.ts'

test('manual language choice takes precedence over location and browser preferences', () => {
  assert.equal(resolveInitialLocale('en', 'BD', 'bn'), 'en')
  assert.equal(resolveInitialLocale('bn', 'US', 'en-US'), 'bn')
})

test('first visits use Bangla in Bangladesh and English in other countries', () => {
  assert.equal(resolveInitialLocale(undefined, 'BD', 'en-US'), 'bn')
  assert.equal(resolveInitialLocale(undefined, 'US', 'bn-BD'), 'en')
  assert.equal(resolveInitialLocale(undefined, 'GB', null), 'en')
  assert.equal(resolveInitialLocale('unsupported', 'BD', 'en'), 'bn')
  assert.equal(resolveInitialLocale(undefined, ' bd ', 'en'), 'bn')
})

test('missing or unknown location falls back to supported browser languages by preference', () => {
  for (const country of [null, '', 'XX', 'T1', 'invalid']) {
    assert.equal(resolveInitialLocale(undefined, country, 'en-US,en;q=0.9'), 'en')
    assert.equal(resolveInitialLocale(undefined, country, 'bn-BD,bn;q=0.9,en;q=0.8'), 'bn')
    assert.equal(resolveInitialLocale(undefined, country, 'fr,en;q=0.4,bn;q=0.9'), 'bn')
    assert.equal(resolveInitialLocale(undefined, country, 'bn;q=0.4,en;q=0.9'), 'en')
  }
})

test('unavailable, excluded or malformed language preferences safely fall back to Bangla', () => {
  for (const preference of [null, '', 'fr,de;q=0.8', '*', 'en;q=0', 'en;q=oops', 'en;q=2']) {
    assert.equal(resolveInitialLocale(undefined, null, preference), 'bn')
  }
})
