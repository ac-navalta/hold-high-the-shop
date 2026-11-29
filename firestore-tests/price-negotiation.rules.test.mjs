/**
 * Firestore rules tests: price negotiation on requests.
 * Only the seller/lender can change the agreed price, only downward, and a request can't
 * start above the listed price. Run with the chat-closing tests: `npm test`.
 */
import { readFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { test, before, beforeEach, after } from 'node:test'
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing'
import { doc, setDoc, updateDoc } from 'firebase/firestore'

const here = dirname(fileURLToPath(import.meta.url))
const RULES = readFileSync(join(here, '..', 'firestore.rules'), 'utf8')
const [host, port] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8080').split(':')

const OWNER = 'paolo'
const BUYER = 'juan'
let env

const student = (uid) =>
  env.authenticatedContext(uid, { email: `${uid}.test@students.uc-bcf.edu.ph`, email_verified: true }).firestore()

before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-hhts-price', firestore: { rules: RULES, host, port: Number(port) } })
})
after(async () => env?.cleanup())

const baseRequest = (over = {}) => ({
  id: 'req_1', listingId: 'lst_calc', ownerUid: OWNER, requesterUid: BUYER, participants: [OWNER, BUYER],
  sentMillis: 1000, status: 0, agreedPrice: 850, days: 0, handoverCode: '', meetup: 'UC Main Library', meetMillis: 5000,
  ...over,
})

beforeEach(async () => {
  await env.clearFirestore()
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore()
    for (const uid of [OWNER, BUYER]) await setDoc(doc(db, 'users', uid), { uid, emailVerified: true, suspended: false })
    await setDoc(doc(db, 'listings', 'lst_calc'), { ownerUid: OWNER, price: 850, type: 0 })
    await setDoc(doc(db, 'listings', 'lst_coat'), { ownerUid: OWNER, price: 30, type: 1 })
    await setDoc(doc(db, 'requests', 'req_1'), baseRequest())
  })
})

test('a request starts at or below the listed price', async () => {
  const db = student(BUYER)
  await assertFails(setDoc(doc(db, 'requests', 'req_hi'), baseRequest({ id: 'req_hi', agreedPrice: 900 })))
  await assertSucceeds(setDoc(doc(db, 'requests', 'req_ok'), baseRequest({ id: 'req_ok', agreedPrice: 850 })))
})

test('loans: up to the listed daily rate times the days', async () => {
  const db = student(BUYER)
  const loan = { listingId: 'lst_coat', days: 3 }
  await assertFails(setDoc(doc(db, 'requests', 'req_l1'), baseRequest({ id: 'req_l1', ...loan, agreedPrice: 91 })))
  await assertSucceeds(setDoc(doc(db, 'requests', 'req_l2'), baseRequest({ id: 'req_l2', ...loan, agreedPrice: 90 })))
})

test('the seller can accept a lower price but never raise it', async () => {
  const db = student(OWNER)
  await assertSucceeds(updateDoc(doc(db, 'requests', 'req_1'), { agreedPrice: 700 }))
  await assertFails(updateDoc(doc(db, 'requests', 'req_1'), { agreedPrice: 800 }))
  await assertFails(updateDoc(doc(db, 'requests', 'req_1'), { agreedPrice: -1 }))
})

test('the buyer cannot change the agreed price at all', async () => {
  const db = student(BUYER)
  await assertFails(updateDoc(doc(db, 'requests', 'req_1'), { agreedPrice: 500 }))
})

test('other owner updates still work when the price is untouched', async () => {
  const db = student(OWNER)
  await assertSucceeds(updateDoc(doc(db, 'requests', 'req_1'), { status: 2, handoverCode: '1234', acceptedAtMillis: 9 }))
})
