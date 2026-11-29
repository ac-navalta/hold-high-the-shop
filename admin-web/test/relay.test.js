/**
 * Security regression tests for the campus notification relay
 * (docs/EMAIL_RELAY_APPS_SCRIPT.gs).
 *
 * The relay is Google Apps Script, so it cannot be imported directly. These
 * tests read the real file and run it inside a `vm` context with the Apps Script
 * globals stubbed, which means they exercise the code that is actually deployed.
 *
 * They live under admin-web because it holds the project's only package.json;
 * the relay itself is not part of the web bundle.
 *
 * What these lock down: the relay once shipped with an empty shared secret and a
 * guard that skipped the auth check when the secret was empty, while accepting a
 * caller-supplied `html` body and being deployed with "Who has access: Anyone".
 * Anyone who found the URL could mail arbitrary HTML to any UC student address,
 * DKIM-valid, as "Hold High The Shop (UC)". If any test here starts failing,
 * assume that hole is reopening.
 */
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import vm from 'node:vm'

const here = dirname(fileURLToPath(import.meta.url))
const RELAY_PATH = join(here, '..', '..', 'docs', 'EMAIL_RELAY_APPS_SCRIPT.gs')
const RELAY_SRC = readFileSync(RELAY_PATH, 'utf8')

const SECRET = 'correct-horse-battery-staple-9f2a'
const CONFIGURED = { RELAY_SHARED_SECRET: SECRET }

/** Builds a fresh relay instance with stubbed Apps Script globals. */
function makeRelay(props = CONFIGURED) {
  const sent = []
  const fetched = []
  const cache = new Map()

  const sandbox = {
    Logger: { log() {} },
    MailApp: { getRemainingDailyQuota: () => 490 },
    GmailApp: {
      sendEmail: (to, subject, text, opts) => sent.push({ to, subject, text, ...opts }),
      getAliases: () => [],
    },
    PropertiesService: {
      getScriptProperties: () => ({ getProperty: (k) => props[k] ?? null }),
    },
    CacheService: {
      getScriptCache: () => ({
        get: (k) => (cache.has(k) ? cache.get(k) : null),
        put: (k, v) => cache.set(k, v),
      }),
    },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    Utilities: { base64EncodeWebSafe: (s) => Buffer.from(String(s)).toString('base64url') },
    ContentService: {
      MimeType: { JSON: 'application/json' },
      createTextOutput: (body) => ({ body, setMimeType: () => ({ body }) }),
    },
    UrlFetchApp: {
      fetch: (url, opts) => {
        fetched.push({ url, opts })
        return { getResponseCode: () => 200, getContentText: () => '{"candidates":[]}' }
      },
    },
  }

  const ctx = vm.createContext(sandbox)
  vm.runInContext(RELAY_SRC, ctx, { filename: 'EMAIL_RELAY_APPS_SCRIPT.gs' })

  const doPost = vm.runInContext('doPost', ctx)
  const doGet = vm.runInContext('doGet', ctx)

  return {
    sent,
    fetched,
    doGet: () => JSON.parse(doGet().body),
    post(body) {
      const res = doPost({ postData: { contents: JSON.stringify(body) } })
      try {
        return JSON.parse(res.body)
      } catch {
        return { raw: res.body }
      }
    },
    postRaw(body) {
      return doPost({ postData: { contents: JSON.stringify(body) } })
    },
    /** Sends `contents` verbatim, for malformed-body cases. */
    postVerbatim(contents) {
      return doPost(contents === undefined ? {} : { postData: { contents } })
    },
  }
}

test('relay source parses as valid JavaScript', () => {
  assert.doesNotThrow(() => new vm.Script(RELAY_SRC))
})

test('fails closed when RELAY_SHARED_SECRET is not configured', () => {
  const relay = makeRelay({})
  const res = relay.post({ to: 'a@students.uc-bcf.edu.ph', template: 'verifyCode', fields: {} })
  assert.equal(res.ok, false)
  assert.match(res.error, /not configured/)
  assert.equal(relay.sent.length, 0, 'must not send before it is configured')
})

test('rejects a wrong secret', () => {
  const relay = makeRelay()
  const res = relay.post({ secret: 'nope', to: 'a@students.uc-bcf.edu.ph', template: 'verifyCode' })
  assert.equal(res.ok, false)
  assert.equal(res.error, 'Unauthorized')
  assert.equal(relay.sent.length, 0)
})

test('ignores caller-supplied html entirely (the original phishing vector)', () => {
  const relay = makeRelay()
  const res = relay.post({
    secret: SECRET,
    to: 'victim@students.uc-bcf.edu.ph',
    subject: 'Password reset required',
    html: '<a href="https://evil.example/harvest">Reset your UC password now</a>',
    text: 'phish',
    template: 'verifyCode',
    fields: { studentName: 'Ana', code: '123456' },
  })
  assert.equal(res.ok, true)
  assert.equal(relay.sent.length, 1)

  const mail = relay.sent[0]
  assert.ok(!mail.htmlBody.includes('evil.example'), 'attacker URL must not reach the inbox')
  assert.ok(!mail.htmlBody.includes('harvest'), 'attacker anchor must not reach the inbox')
  assert.ok(!mail.subject.includes('Password reset'), 'attacker subject must be ignored')
  assert.equal(mail.subject, '123456 is your Hold High The Shop verification code')
})

test('rejects an unknown template rather than guessing', () => {
  const relay = makeRelay()
  const res = relay.post({ secret: SECRET, to: 'a@students.uc-bcf.edu.ph', template: 'arbitrary' })
  assert.equal(res.ok, false)
  assert.match(res.error, /Unknown template/)
  assert.equal(relay.sent.length, 0)
})

test('rejects unsupported actions', () => {
  const relay = makeRelay()
  const res = relay.post({ secret: SECRET, action: 'sendRaw', html: '<b>x</b>' })
  assert.equal(res.ok, false)
  assert.match(res.error, /Unsupported action/)
})

test('escapes markup injected through template fields', () => {
  const relay = makeRelay()
  const res = relay.post({
    secret: SECRET,
    to: 'a@students.uc-bcf.edu.ph',
    template: 'accountSuspended',
    fields: { studentName: 'Ana', reason: '<a href="https://evil.example">Appeal here</a>' },
  })
  assert.equal(res.ok, true)

  const html = relay.sent[0].htmlBody
  assert.ok(!html.includes('<a href="https://evil.example"'), 'raw anchor must not survive')
  assert.ok(html.includes('&lt;a href=&quot;https://evil.example&quot;&gt;'), 'must be escaped')
})

test('pins the verification link to the project hosting domain', () => {
  const relay = makeRelay()
  relay.post({
    secret: SECRET,
    to: 'a@students.uc-bcf.edu.ph',
    template: 'verifyLink',
    fields: {
      studentName: 'Ana',
      verificationUrl: 'https://evil.example/auth/action?mode=verifyLink&token=abc',
    },
  })

  const html = relay.sent[0].htmlBody
  assert.ok(!html.includes('evil.example'), 'off-domain verify URL must be rejected')
  assert.ok(html.includes('hold-high-the-shop.web.app/auth/action'), 'falls back to the pinned URL')
})

test('passes a legitimate project verification link through', () => {
  const relay = makeRelay()
  const url =
    'https://hold-high-the-shop.web.app/auth/action?mode=verifyLink&token=' + 'a'.repeat(48)
  relay.post({
    secret: SECRET,
    to: 'a@students.uc-bcf.edu.ph',
    template: 'verifyLink',
    fields: { studentName: 'Ana Reyes', verificationUrl: url },
  })

  const mail = relay.sent[0]
  // The ampersand is correctly entity-escaped in HTML; the text part carries it raw.
  assert.ok(mail.htmlBody.includes(url.replace(/&/g, '&amp;')), 'html must carry the real link')
  assert.ok(mail.text.includes(url), 'text must carry the real link')
})

test('rejects non-UC recipients, including header-injection attempts', () => {
  const relay = makeRelay()
  const rejected = [
    'someone@gmail.com',
    'a@students.uc-bcf.edu.ph.evil.com',
    'a@students.uc-bcf.edu.ph, b@evil.com',
    'a@students.uc-bcf.edu.ph\nbcc: b@evil.com',
    '',
  ]
  for (const to of rejected) {
    const res = relay.post({ secret: SECRET, to, template: 'verifyCode', fields: { code: '111111' } })
    assert.equal(res.ok, false, `must reject ${JSON.stringify(to)}`)
  }
  assert.equal(relay.sent.length, 0)
})

test('strips CR/LF from fields so headers cannot be injected', () => {
  const relay = makeRelay()
  relay.post({
    secret: SECRET,
    to: 'a@students.uc-bcf.edu.ph',
    template: 'officialWarning',
    fields: {
      studentName: 'Ana\r\nBcc: evil@x.com',
      warningMessage: 'line1\r\nline2',
      warningCount: 2,
    },
  })

  const mail = relay.sent[0]
  assert.ok(!mail.subject.includes('\n'), 'subject must be single-line')
  assert.ok(!mail.subject.includes('\r'), 'subject must be single-line')
})

test('rate limits a single recipient', () => {
  const relay = makeRelay()
  const body = {
    secret: SECRET,
    to: 'target@students.uc-bcf.edu.ph',
    template: 'verifyCode',
    fields: { code: '222222' },
  }

  let limitedAt = -1
  for (let i = 0; i < 12; i++) {
    if (relay.post(body).rateLimited) {
      limitedAt = i
      break
    }
  }
  assert.equal(limitedAt, 5, 'should cut off after 5 sends per hour')
  assert.equal(relay.sent.length, 5)
})

test('renders every template it advertises', () => {
  const advertised = makeRelay().doGet().templates
  assert.deepEqual(
    [...advertised].sort(),
    [
      'accountReinstated',
      'accountSuspended',
      'listingRemoved',
      'officialWarning',
      'verifyCode',
      'verifyLink',
    ],
    'template list changed — update the Android and web senders too'
  )

  for (const template of advertised) {
    const relay = makeRelay()
    const res = relay.post({
      secret: SECRET,
      to: 'a@students.uc-bcf.edu.ph',
      template,
      fields: {
        studentName: 'Ana Reyes',
        code: '424242',
        listingTitle: 'Casio fx-991EX',
        reason: 'Prohibited item',
        warningMessage: 'Please review the guidelines',
        warningCount: 1,
      },
    })
    assert.equal(res.ok, true, `${template} must render`)

    const mail = relay.sent[0]
    assert.ok(mail.subject.length > 0, `${template} needs a subject`)
    assert.ok(mail.htmlBody.includes('<!DOCTYPE html>'), `${template} needs an html body`)
    assert.ok(mail.text.length > 0, `${template} needs a plain-text body`)
  }
})

test('moderation proxy never returns the Gemini key to the caller', () => {
  const relay = makeRelay({ RELAY_SHARED_SECRET: SECRET, GEMINI_API_KEY: 'AIza-SUPER-SECRET' })
  const res = relay.postRaw({
    secret: SECRET,
    action: 'moderate',
    payload: { contents: [{ parts: [{ text: 'check this listing' }] }] },
  })

  assert.ok(!JSON.stringify(res).includes('SUPER-SECRET'), 'key must not leak to the caller')
  assert.equal(relay.fetched.length, 1)
  assert.equal(relay.fetched[0].opts.headers['x-goog-api-key'], 'AIza-SUPER-SECRET')
  assert.ok(relay.fetched[0].url.includes('generativelanguage.googleapis.com'))
})

test('moderation is unavailable when no Gemini key is configured', () => {
  const relay = makeRelay()
  const res = relay.post({ secret: SECRET, action: 'moderate', payload: { contents: [] } })
  assert.equal(res.ok, false)
  assert.equal(res.error, 'moderation_not_configured')
  assert.equal(relay.fetched.length, 0)
})

test('handles malformed and empty request bodies without throwing', () => {
  // A template call with no `fields` at all must still render, not crash.
  const noFields = makeRelay().post({
    secret: SECRET,
    to: 'a@students.uc-bcf.edu.ph',
    template: 'verifyCode',
  })
  assert.equal(noFields.ok, true)

  // Non-JSON contents, and a request with no payload at all, are reported as
  // errors rather than thrown out of doPost (which would surface as an Apps
  // Script execution failure instead of a JSON response).
  for (const contents of ['this is not json {', '', undefined]) {
    const relay = makeRelay()
    let res
    assert.doesNotThrow(() => {
      res = relay.postVerbatim(contents)
    }, `doPost must not throw on ${JSON.stringify(contents)}`)
    assert.equal(JSON.parse(res.body).ok, false)
    assert.equal(relay.sent.length, 0)
  }
})
