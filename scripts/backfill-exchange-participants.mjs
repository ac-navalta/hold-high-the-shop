/**
 * One-off repair: add `participants` to exchange records written before PR #11.
 *
 * PR #11 made completed-deal history private to the two students in each deal:
 * the app now queries `exchanges` with `participants array-contains <uid>`, and
 * firestore.rules only let a student read an exchange that lists them in
 * `participants`. Records written by older builds have `giverUid` and
 * `receiverUid` but no `participants`, so they vanished from students' history.
 * Nothing was deleted; this script fills in the missing field.
 *
 * Run it in Google Cloud Shell (already signed in as a project Owner), or on Windows
 * PowerShell with Node.js and the Google Cloud SDK installed (see FIREBASE_SETUP.md).
 *
 * Cloud Shell / macOS / Linux:
 *
 *   mkdir -p ~/hhts-repair && cd ~/hhts-repair
 *   curl -sSLO https://raw.githubusercontent.com/ac-navalta/hold-high-the-shop/main/scripts/backfill-exchange-participants.mjs
 *   npm init -y >/dev/null && npm i firebase-admin@13 >/dev/null
 *   node backfill-exchange-participants.mjs hold-high-the-shop            # dry run: shows what it would change
 *   node backfill-exchange-participants.mjs hold-high-the-shop --apply    # writes the fix
 *
 * The Admin SDK bypasses security rules, so it must run as a project Owner.
 * It only ever ADDS `participants` = [giverUid, receiverUid]; it changes nothing
 * else and skips records that already have it. Safe to run more than once.
 */

import { pathToFileURL } from 'node:url'
import { resolve } from 'node:path'

/** Pure planning step (unit-tested): which docs to fix, which can't be fixed. */
export function planRepair(docs) {
  const fix = []
  const skip = []
  const broken = []
  for (const { id, data } of docs) {
    const parts = data && data.participants
    if (Array.isArray(parts) && parts.length === 2) {
      skip.push(id)
      continue
    }
    const giver = typeof data?.giverUid === 'string' ? data.giverUid.trim() : ''
    const receiver = typeof data?.receiverUid === 'string' ? data.receiverUid.trim() : ''
    if (!giver || !receiver || giver === receiver) {
      broken.push(id)
      continue
    }
    fix.push({ id, participants: [giver, receiver] })
  }
  return { fix, skip, broken }
}

async function main() {
  const projectId = process.argv[2] || 'hold-high-the-shop'
  const apply = process.argv.includes('--apply')
  const { initializeApp, applicationDefault } = await import('firebase-admin/app')
  const { getFirestore } = await import('firebase-admin/firestore')

  initializeApp({ credential: applicationDefault(), projectId })
  const db = getFirestore()
  const snap = await db.collection('exchanges').get()
  const plan = planRepair(snap.docs.map((d) => ({ id: d.id, data: d.data() })))

  console.log(`Project ${projectId}: ${snap.size} exchange records`)
  console.log(`  already OK: ${plan.skip.length}`)
  console.log(`  to repair:  ${plan.fix.length}`)
  if (plan.broken.length) {
    console.log(`  cannot repair (missing giverUid/receiverUid): ${plan.broken.length} -> ${plan.broken.join(', ')}`)
  }

  if (!apply) {
    console.log('\nDry run only. Re-run with --apply to write the fix.')
    return
  }
  for (let i = 0; i < plan.fix.length; i += 400) {
    const batch = db.batch()
    for (const { id, participants } of plan.fix.slice(i, i + 400)) {
      batch.update(db.collection('exchanges').doc(id), { participants })
    }
    await batch.commit()
  }
  console.log(`\nRepaired ${plan.fix.length} records. Reopen the app (or pull to refresh) to see the history again.`)
}

// Run main() only when executed directly (not when imported by the tests). Compare as
// file URLs so Windows paths ("C:\\Users\\MY PC\\...") match import.meta.url too.
const invokedDirectly = (() => {
  try {
    return Boolean(process.argv[1]) && import.meta.url === pathToFileURL(resolve(process.argv[1])).href
  } catch {
    return false
  }
})()

if (invokedDirectly) {
  main().catch((err) => {
    console.error('Repair failed:', err.message || err)
    if (/default credentials|Could not load/i.test(String(err.message))) {
      console.error('Run: gcloud auth application-default login   then try again.')
    }
    process.exit(1)
  })
}
