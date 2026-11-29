/**
 * The one-off exchange repair (scripts/backfill-exchange-participants.mjs) writes to
 * production data, so its planning step is locked down here: it may only ADD
 * participants = [giverUid, receiverUid], never touch records that are already fine,
 * and never guess for records it can't repair.
 */
import { test } from 'node:test'
import assert from 'node:assert/strict'

const { planRepair } = await import('../../scripts/backfill-exchange-participants.mjs')

test('adds participants from giver and receiver on legacy records', () => {
  const plan = planRepair([{ id: 'ex1', data: { giverUid: 'a', receiverUid: 'b', title: 'Calc' } }])
  assert.deepEqual(plan.fix, [{ id: 'ex1', participants: ['a', 'b'] }])
  assert.deepEqual(plan.skip, [])
  assert.deepEqual(plan.broken, [])
})

test('leaves records that already have participants alone', () => {
  const plan = planRepair([{ id: 'ex2', data: { giverUid: 'a', receiverUid: 'b', participants: ['a', 'b'] } }])
  assert.deepEqual(plan.fix, [])
  assert.deepEqual(plan.skip, ['ex2'])
})

test('never guesses when giver or receiver is missing or identical', () => {
  const plan = planRepair([
    { id: 'noGiver', data: { receiverUid: 'b' } },
    { id: 'noReceiver', data: { giverUid: 'a', receiverUid: '  ' } },
    { id: 'self', data: { giverUid: 'a', receiverUid: 'a' } },
    { id: 'empty', data: null },
  ])
  assert.deepEqual(plan.fix, [])
  assert.deepEqual(plan.broken, ['noGiver', 'noReceiver', 'self', 'empty'])
})

test('repairs a record whose participants field is malformed', () => {
  const plan = planRepair([{ id: 'ex3', data: { giverUid: 'a', receiverUid: 'b', participants: ['a'] } }])
  assert.deepEqual(plan.fix, [{ id: 'ex3', participants: ['a', 'b'] }])
})
