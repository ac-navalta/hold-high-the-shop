/**
 * Firestore rules tests: closed chats (deal complete) refuse new messages.
 *
 * Runs against the real rules engine in the Firestore emulator:
 *   cd firestore-tests && npm install && npm test
 * (needs Java; `npm test` starts the emulator via firebase-tools.)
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
const OUTSIDER = 'maria'
const CHAT = 'lst_1_juan'
let env

const student = (uid) =>
  env.authenticatedContext(uid, { email: `${uid}.test@students.uc-bcf.edu.ph`, email_verified: true }).firestore()

before(async () => {
  env = await initializeTestEnvironment({ projectId: 'demo-hhts-rules', firestore: { rules: RULES, host, port: Number(port) } })
})
after(async () => env?.cleanup())

beforeEach(async () => {
  await env.clearFirestore()
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore()
    for (const uid of [OWNER, BUYER, OUTSIDER]) {
      await setDoc(doc(db, 'users', uid), { uid, emailVerified: true, suspended: false, name: uid })
    }
    await setDoc(doc(db, 'chats', CHAT), {
      threadId: CHAT, listingId: 'lst_1', ownerUid: OWNER, buyerUid: BUYER,
      participants: [OWNER, BUYER], lastMessagePreview: '', unreadByUid: {},
    })
    await setDoc(doc(db, 'exchanges', 'ex_done'), {
      listingId: 'lst_1', giverUid: OWNER, receiverUid: BUYER, participants: [OWNER, BUYER], finishedMillis: 1000,
    })
    await setDoc(doc(db, 'exchanges', 'ex_other_listing'), {
      listingId: 'lst_2', giverUid: OWNER, receiverUid: BUYER, participants: [OWNER, BUYER], finishedMillis: 1000,
    })
    await setDoc(doc(db, 'exchanges', 'ex_other_people'), {
      listingId: 'lst_1', giverUid: OWNER, receiverUid: OUTSIDER, participants: [OWNER, OUTSIDER], finishedMillis: 1000,
    })
    await setDoc(doc(db, 'requests', 'req_new'), { listingId: 'lst_1', ownerUid: OWNER, requesterUid: BUYER, status: 0, sentMillis: 2000 })
    await setDoc(doc(db, 'requests', 'req_old'), { listingId: 'lst_1', ownerUid: OWNER, requesterUid: BUYER, status: 0, sentMillis: 500 })
    await setDoc(doc(db, 'requests', 'req_declined'), { listingId: 'lst_1', ownerUid: OWNER, requesterUid: BUYER, status: 3, sentMillis: 3000 })
  })
})

const message = (db, id, sender) =>
  setDoc(doc(db, 'chats', CHAT, 'messages', id), { senderUid: sender, text: 'hi', createdAt: Date.now() })

async function closeAsAdminSetup() {
  await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), 'chats', CHAT), { closedExchangeId: 'ex_done' }))
}

test('open chat: both students can send', async () => {
  await assertSucceeds(message(student(BUYER), 'm1', BUYER))
  await assertSucceeds(message(student(OWNER), 'm2', OWNER))
})

test('closing must point at a real finished deal for this listing between these two', async () => {
  const db = student(BUYER)
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: 'ex_made_up' }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: 'ex_other_listing' }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: 'ex_other_people' }))
  await assertSucceeds(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: 'ex_done' }))
})

test('closed chat refuses new messages from both students', async () => {
  await closeAsAdminSetup()
  await assertFails(message(student(BUYER), 'm3', BUYER))
  await assertFails(message(student(OWNER), 'm4', OWNER))
})

test('closed chat still accepts preview / read-state updates that keep the flag', async () => {
  await closeAsAdminSetup()
  await assertSucceeds(updateDoc(doc(student(OWNER), 'chats', CHAT), { unreadByUid: { [OWNER]: false } }))
})

test('reopening needs a newer live request from the same buyer', async () => {
  await closeAsAdminSetup()
  const db = student(BUYER)
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: '' }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: '', reopenRequestId: 'req_old' }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: '', reopenRequestId: 'req_declined' }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: '', reopenRequestId: 'req_missing' }))
  await assertSucceeds(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: '', reopenRequestId: 'req_new' }))
  await assertSucceeds(message(db, 'm5', BUYER))
})

test('a chat cannot be created already closed, and its identity cannot change', async () => {
  const db = student(BUYER)
  await assertFails(setDoc(doc(db, 'chats', 'lst_9_juan'), {
    listingId: 'lst_9', ownerUid: OWNER, buyerUid: BUYER, participants: [OWNER, BUYER], closedExchangeId: 'ex_done',
  }))
  await assertSucceeds(setDoc(doc(db, 'chats', 'lst_9_juan'), {
    listingId: 'lst_9', ownerUid: OWNER, buyerUid: BUYER, participants: [OWNER, BUYER],
  }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { listingId: 'lst_2' }))
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { participants: [BUYER, OUTSIDER] }))
})

test('outsiders can neither close nor message the chat', async () => {
  const db = student(OUTSIDER)
  await assertFails(updateDoc(doc(db, 'chats', CHAT), { closedExchangeId: 'ex_done' }))
  await assertFails(message(db, 'm6', OUTSIDER))
})
