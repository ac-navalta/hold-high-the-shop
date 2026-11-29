/**
 * Security regression tests for the relay's branded password reset
 * (`action: "passwordReset"` in docs/EMAIL_RELAY_APPS_SCRIPT.gs).
 *
 * Firebase refuses to let this project customise its Auth email templates or action
 * URL (EMAIL_TEMPLATE_UPDATE_NOT_ALLOWED), so the relay mints the reset code itself
 * with Identity Toolkit `accounts:sendOobCode` + `returnOobLink: true` and emails a
 * branded button to /auth/action.
 *
 * A reset code is a credential. These tests lock down that it only ever reaches the
 * account's own UC inbox: never the caller, never the logs, never another domain.
 */
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import vm from 'node:vm'

const here = dirname(fileURLToPath(import.meta.url))
const RELAY_SRC = readFileSync(join(here, '..', '..', 'docs', 'EMAIL_RELAY_APPS_SCRIPT.gs'), 'utf8')

const SECRET = 'correct-horse-battery-staple-9f2a'
const CODE = 'ABCdef123_-xyz789'
const TO = 'juan.delacruz@students.uc-bcf.edu.ph'

function makeRelay({ props = { RELAY_SHARED_SECRET: SECRET }, reply } = {}) {
  const sent = []
  const fetched = []
  const logs = []
  const cache = new Map()
  let upstream = reply || { code: 200, body: { email: TO, oobCode: CODE } }

  const sandbox = {
    Logger: { log: (m) => logs.push(String(m)) },
    MailApp: { getRemainingDailyQuota: () => 490 },
    GmailApp: {
      sendEmail: (to, subject, text, opts) => sent.push({ to, subject, text, ...opts }),
      getAliases: () => [],
    },
    PropertiesService: { getScriptProperties: () => ({ getProperty: (k) => props[k] ?? null }) },
    CacheService: {
      getScriptCache: () => ({
        get: (k) => (cache.has(k) ? cache.get(k) : null),
        put: (k, v) => cache.set(k, v),
      }),
    },
    LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) },
    Utilities: { base64EncodeWebSafe: (s) => Buffer.from(String(s)).toString('base64url') },
    ScriptApp: { getOAuthToken: () => 'owner-oauth-token' },
    ContentService: {
      MimeType: { JSON: 'application/json' },
      createTextOutput: (body) => ({ body, setMimeType: () => ({ body }) }),
    },
    UrlFetchApp: {
      fetch: (url, opts) => {
        fetched.push({ url, opts })
        return {
          getResponseCode: () => upstream.code,
          getContentText: () => JSON.stringify(upstream.body),
        }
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
    logs,
    setReply: (r) => (upstream = r),
    run: (name) => vm.runInContext(`${name}()`, ctx),
    templates: () => vm.runInContext('Object.keys(TEMPLATES)', ctx),
    post: (body) => JSON.parse(doPost({ postData: { contents: JSON.stringify(body) } }).body),
    status: () => JSON.parse(doGet().body),
  }
}

const reset = (relay, to = TO, secret = SECRET) => relay.post({ secret, action: 'passwordReset', to })

test('requires the shared secret and a UC recipient', () => {
  const relay = makeRelay()
  assert.equal(reset(relay, TO, 'wrong').error, 'Unauthorized')
  assert.match(reset(relay, 'victim@gmail.com').error, /students\.uc-bcf\.edu\.ph/)
  assert.equal(relay.fetched.length, 0, 'must not mint a code for a rejected request')
  assert.equal(relay.sent.length, 0)
})

test('mints the code as the project owner, without Firebase sending its own email', () => {
  const relay = makeRelay()
  reset(relay)
  assert.equal(relay.fetched.length, 1)
  const { url, opts } = relay.fetched[0]
  assert.equal(url, 'https://identitytoolkit.googleapis.com/v1/projects/hold-high-the-shop/accounts:sendOobCode')
  assert.equal(opts.headers.Authorization, 'Bearer owner-oauth-token')
  assert.equal(opts.headers['X-Goog-User-Project'], 'hold-high-the-shop')
  const body = JSON.parse(opts.payload)
  assert.equal(body.requestType, 'PASSWORD_RESET')
  assert.equal(body.email, TO)
  assert.equal(body.returnOobLink, true)
  assert.equal(body.targetProjectId, 'hold-high-the-shop')
})

test('emails a branded /auth/action button only to the account owner', () => {
  const relay = makeRelay()
  reset(relay)
  assert.equal(relay.sent.length, 1)
  const mail = relay.sent[0]
  assert.equal(mail.to, TO)
  assert.match(mail.subject, /^Reset your password/)
  assert.ok(
    mail.htmlBody.includes(
      `https://hold-high-the-shop.web.app/auth/action?mode=resetPassword&amp;oobCode=${CODE}&amp;lang=en`
    )
  )
  assert.ok(mail.text.includes(`oobCode=${CODE}`))
})

test('never returns or logs the reset code', () => {
  const relay = makeRelay()
  const res = reset(relay)
  assert.deepEqual(res, { ok: true })
  assert.ok(!relay.logs.some((l) => l.includes(CODE)))
})

test('unknown accounts get the same neutral reply and no email', () => {
  const relay = makeRelay({ reply: { code: 400, body: { error: { message: 'EMAIL_NOT_FOUND' } } } })
  assert.deepEqual(reset(relay, 'ghost@students.uc-bcf.edu.ph'), { ok: true })
  assert.equal(relay.sent.length, 0)
})

test('setup errors surface as a status word, not the upstream body', () => {
  const relay = makeRelay({
    reply: { code: 403, body: { error: { message: 'PERMISSION_DENIED: caller lacks firebaseauth.users.sendEmail' } } },
  })
  const res = reset(relay)
  assert.deepEqual(res, { ok: false, error: 'reset_upstream_403_PERMISSION_DENIED' })
  assert.equal(relay.sent.length, 0)
})

test('falls back to the code inside oobLink, and rejects malformed codes', () => {
  const relay = makeRelay({
    reply: { code: 200, body: { oobLink: 'https://x.firebaseapp.com/__/auth/action?mode=resetPassword&oobCode=FromLink123&apiKey=k' } },
  })
  reset(relay)
  assert.ok(relay.sent[0].htmlBody.includes('oobCode=FromLink123&amp;lang=en'))

  relay.setReply({ code: 200, body: { oobCode: 'x"><script>alert(1)</script>' } })
  assert.deepEqual(reset(relay, 'other@students.uc-bcf.edu.ph'), { ok: false, error: 'reset_link_unavailable' })
  assert.equal(relay.sent.length, 1)
})

test('the reset email cannot be sent through action:"send" with a caller-chosen link', () => {
  const relay = makeRelay()
  const keys = relay.templates()
  assert.ok(!keys.includes('passwordReset') && !keys.includes('resetPassword'))
  const res = relay.post({
    secret: SECRET,
    action: 'send',
    to: TO,
    template: 'passwordReset',
    fields: { url: 'https://evil.example/reset' },
  })
  assert.equal(res.ok, false)
  assert.equal(relay.sent.length, 0)
})

test('is rate limited per recipient', () => {
  const relay = makeRelay()
  let res
  for (let i = 0; i < 6; i++) res = reset(relay)
  assert.equal(res.rateLimited, true)
  assert.equal(relay.sent.length, 5)
})

test('link host follows FIREBASE_PROJECT_ID and ignores junk values', () => {
  const custom = makeRelay({ props: { RELAY_SHARED_SECRET: SECRET, FIREBASE_PROJECT_ID: 'uc-shop-2' } })
  reset(custom)
  assert.ok(custom.sent[0].htmlBody.includes('https://uc-shop-2.web.app/auth/action?'))
  assert.ok(custom.fetched[0].url.includes('/v1/projects/uc-shop-2/accounts:sendOobCode'))

  const junk = makeRelay({ props: { RELAY_SHARED_SECRET: SECRET, FIREBASE_PROJECT_ID: 'evil.example/x' } })
  reset(junk)
  assert.ok(junk.sent[0].htmlBody.includes('https://hold-high-the-shop.web.app/auth/action?'))
})

test('testPasswordResetSetup checks the setup without sending mail', () => {
  const relay = makeRelay({ reply: { code: 400, body: { error: { message: 'EMAIL_NOT_FOUND' } } } })
  relay.run('testPasswordResetSetup')
  assert.ok(relay.logs.some((l) => l.includes('PERMISSIONS OK')))
  assert.equal(relay.sent.length, 0)

  // Email enumeration protection: unknown address -> 200 with no code. Permissions are fine.
  const protectedProject = makeRelay({ reply: { code: 200, body: { kind: 'identitytoolkit#GetOobConfirmationCodeResponse', email: 'x' } } })
  protectedProject.run('testPasswordResetSetup')
  assert.ok(protectedProject.logs.some((l) => l.includes('PERMISSIONS OK')))
  assert.ok(protectedProject.logs.some((l) => l.includes('response fields: kind, email')))
  assert.ok(!protectedProject.logs.some((l) => l.includes('GetOobConfirmationCodeResponse')), 'logs field names, not values')

  const broken = makeRelay({ reply: { code: 403, body: { error: { message: 'PERMISSION_DENIED' } } } })
  broken.run('testPasswordResetSetup')
  assert.ok(broken.logs.some((l) => l.includes('NOT READY')))
})

test('the status page advertises passwordReset so setup can confirm the deployed version', () => {
  const status = makeRelay().status()
  assert.ok(status.actions.includes('passwordReset'))
  assert.ok(!status.templates.includes('passwordReset'), 'reset must stay out of the send templates')
  assert.ok(!JSON.stringify(status).includes(SECRET))
})

test('prose upstream errors log in full for the owner but return only the status word', () => {
  const message =
    'Caller does not have required permission to use project hold-high-the-shop. Grant the caller the roles/serviceusage.serviceUsageConsumer role'
  const relay = makeRelay({ reply: { code: 403, body: { error: { code: 403, message, status: 'PERMISSION_DENIED' } } } })
  assert.deepEqual(reset(relay), { ok: false, error: 'reset_upstream_403_PERMISSION_DENIED' })
  assert.ok(relay.logs.some((l) => l.includes('serviceUsageConsumer')), 'owner log must show the full reason')
})

test('testPasswordResetForMe confirms a real account without sending mail or logging the code', () => {
  const unset = makeRelay()
  unset.run('testPasswordResetForMe')
  assert.ok(unset.logs.some((l) => l.includes('TEST_RESET_EMAIL')))
  assert.equal(unset.fetched.length, 0)

  const relay = makeRelay({ props: { RELAY_SHARED_SECRET: SECRET, TEST_RESET_EMAIL: TO } })
  relay.run('testPasswordResetForMe')
  assert.ok(relay.logs.some((l) => l.includes('Password reset relay: READY')))
  assert.ok(!relay.logs.some((l) => l.includes(CODE)))
  assert.equal(relay.sent.length, 0)

  const noCode = makeRelay({
    props: { RELAY_SHARED_SECRET: SECRET, TEST_RESET_EMAIL: TO },
    reply: { code: 200, body: { kind: 'k', email: TO } },
  })
  noCode.run('testPasswordResetForMe')
  assert.ok(noCode.logs.some((l) => l.includes('Firebase Authentication Admin')))
})

test('a 200 reply without a code falls back to the app, not a silent success', () => {
  const relay = makeRelay({ reply: { code: 200, body: { kind: 'k', email: TO } } })
  assert.deepEqual(reset(relay), { ok: false, error: 'reset_link_unavailable' })
  assert.equal(relay.sent.length, 0)
})
