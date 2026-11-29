/**
 * Security regression tests for the /auth/action continue-button destination.
 *
 * This page is served from the project's own verified hosting domain and shown
 * to a student mid-verification, which makes its continue button a high-trust
 * place to put a link. It once accepted any https URL from the query string,
 * so a crafted but otherwise genuine verification link could carry a student
 * to a credential-harvesting clone after they successfully verified.
 */
import { test } from 'node:test'
import assert from 'node:assert/strict'

// The module reads window.location.hostname to allow same-origin redirects, so
// stand in for the deployed origin before importing it.
globalThis.window = { location: { hostname: 'hold-high-the-shop.web.app' } }

const { getSafeContinueUrl, isAllowedContinueHost } = await import('../src/authContinueUrl.js')

test('rejects off-domain https redirects', () => {
  const rejected = [
    'https://hold-high-the-shop.evil/login',
    'https://evil.example/harvest',
    'https://hold-high-the-shop.web.app.evil.com/x',
    'https://attacker.co.uk/?next=hold-high-the-shop.web.app',
    'https://web.app/x',
    'https://evil.example/hold-high-the-shop.web.app',
  ]
  for (const url of rejected) {
    assert.equal(getSafeContinueUrl(url), null, `must reject ${url}`)
  }
})

test('rejects non-https, non-app schemes', () => {
  const rejected = [
    'javascript:alert(1)',
    'data:text/html,<b>x</b>',
    'http://hold-high-the-shop.web.app/',
    'file:///etc/passwd',
    '//evil.example/x',
  ]
  for (const url of rejected) {
    assert.equal(getSafeContinueUrl(url), null, `must reject ${url}`)
  }
})

test('allows the app custom scheme', () => {
  assert.equal(getSafeContinueUrl('holdhightheshop://market'), 'holdhightheshop://market')
})

test("allows this project's own hosting origins", () => {
  assert.equal(
    getSafeContinueUrl('https://hold-high-the-shop.web.app/market'),
    'https://hold-high-the-shop.web.app/market'
  )
  assert.equal(
    getSafeContinueUrl('https://hold-high-the-shop.firebaseapp.com/market'),
    'https://hold-high-the-shop.firebaseapp.com/market'
  )
})

test('handles malformed and empty input', () => {
  for (const url of ['', null, undefined, 'not a url', '   ']) {
    assert.equal(getSafeContinueUrl(url), null, `must reject ${JSON.stringify(url)}`)
  }
})

test('host allowlist rejects empty and lookalike hosts', () => {
  assert.equal(isAllowedContinueHost(''), false)
  assert.equal(isAllowedContinueHost(null), false)
  assert.equal(isAllowedContinueHost('web.app.evil.com'), false)
  assert.equal(isAllowedContinueHost('anything.web.app'), true)
  assert.equal(isAllowedContinueHost('ANYTHING.WEB.APP'), true, 'must be case-insensitive')
})
