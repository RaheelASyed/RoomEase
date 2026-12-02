import { readFileSync } from 'node:fs';
import { before, beforeEach, after, test } from 'node:test';
import assert from 'node:assert/strict';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import firebase from 'firebase/compat/app';
import 'firebase/compat/firestore';

const { Timestamp, FieldValue } = firebase.firestore;
const stamp = () => FieldValue.serverTimestamp();
let env;
const dbFor = uid => env.authenticatedContext(uid).firestore();
const admin = fn => env.withSecurityRulesDisabled(ctx => fn(ctx.firestore()));
const old = seconds => Timestamp.fromMillis(Date.now() - seconds * 1000);

before(async () => {
  env = await initializeTestEnvironment({projectId: 'demo-roomease',
    firestore: {rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8')}});
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => {
  await env.clearFirestore();
  await admin(async db => {
    await db.doc('receiptUploadControl/global').set({enabled: true, count: 0, lastPermitId: '', updatedAt: old(3600)});
    for (const uid of ['alice', 'bob']) {
      await db.doc(`households/house1/members/${uid}`).set({uid});
      for (const id of ['first', 'second']) {
        await db.doc(`households/house1/expenses/${uid}-${id}`).set({paidBy: uid, hasReceipt: true});
      }
    }
  });
});

// Deliberately form raw writes, bypassing Android controls. Rules must enforce every limit.
async function reserve(uid = 'alice', id = 'alice-first', alter = {}) {
  const db = dbFor(uid);
  return db.runTransaction(async tx => {
    const global = db.doc('receiptUploadControl/global');
    const limit = db.doc(`receiptUploadLimits/${uid}`);
    const g = (await tx.get(global)).data() || {count: 0};
    const l = (await tx.get(limit)).data();
    const same = l && Date.now() - l.windowStartedAt.toMillis() < 86400000;
    const permit = {uid, householdId: 'house1', expenseId: id, createdAt: stamp(), ...alter.permit};
    tx.set(db.doc(`receiptUploadPermits/${id}`), permit);
    if (!alter.skipGlobal) tx.update(global, {count: g.count + 1, lastPermitId: id, updatedAt: stamp(), ...alter.global});
    if (!alter.skipLimit) tx.set(limit, {count: same ? l.count + 1 : 1,
      windowStartedAt: same ? l.windowStartedAt : stamp(), lastReservedAt: stamp(), lastPermitId: id, ...alter.limit});
  });
}

test('a member reserves one receipt with both counters atomically', async () => {
  await assertSucceeds(reserve());
  const data = (await dbFor('alice').doc('receiptUploadControl/global').get()).data();
  assert.equal(data.count, 1);
});
test('quota cannot be bypassed by omitting either counter', async () => {
  await assertFails(reserve('alice', 'alice-first', {skipGlobal: true}));
  await assertFails(reserve('alice', 'alice-first', {skipLimit: true}));
});
test('rapid new reservations are denied even from a different device/client', async () => {
  await assertSucceeds(reserve());
  await assertFails(reserve('alice', 'alice-second'));
});
test('20 receipts per rolling 24 hours is a server limit', async () => {
  await admin(db => db.doc('receiptUploadLimits/alice').set({count: 20, windowStartedAt: old(3600), lastReservedAt: old(120), lastPermitId: 'old'}));
  await assertFails(reserve());
});
test('after 24 hours the daily window resets but the lifetime total still increases', async () => {
  await admin(db => db.doc('receiptUploadLimits/alice').set({count: 20, windowStartedAt: old(90000), lastReservedAt: old(120), lastPermitId: 'old'}));
  await assertSucceeds(reserve());
  assert.equal((await dbFor('alice').doc('receiptUploadLimits/alice').get()).data().count, 1);
});
test('clients cannot fake a daily reset, lower the count, or forge the timestamp', async () => {
  await admin(db => db.doc('receiptUploadLimits/alice').set({count: 20, windowStartedAt: old(3600), lastReservedAt: old(120), lastPermitId: 'old'}));
  await assertFails(reserve('alice', 'alice-first', {limit: {count: 1, windowStartedAt: stamp()}}));
  await assertFails(reserve('alice', 'alice-first', {limit: {count: 1, lastReservedAt: old(120)}}));
});
test('the 1000th reservation succeeds and the 1001st fails', async () => {
  await admin(db => db.doc('receiptUploadControl/global').update({count: 999}));
  await assertSucceeds(reserve());
  await assertFails(reserve('bob', 'bob-first'));
});
test('clients cannot reset, delete, recreate, or re-enable the project control', async () => {
  const ref = dbFor('alice').doc('receiptUploadControl/global');
  await assertFails(ref.update({count: 0}));
  await assertFails(ref.delete());
  await admin(db => db.doc('receiptUploadControl/global').update({enabled: false}));
  await assertFails(ref.update({enabled: true}));
  await assertFails(reserve());
  await admin(db => db.doc('receiptUploadControl/global').delete());
  await assertFails(ref.set({enabled: true, count: 0}));
  await assertFails(reserve('alice', 'alice-first', {skipGlobal: true}));
});
test('permits cannot be reused, rewritten, or refunded by deleting them', async () => {
  await assertSucceeds(reserve());
  const db = dbFor('alice');
  await assertFails(db.doc('receiptUploadPermits/alice-first').delete());
  await assertFails(db.doc('receiptUploadPermits/alice-first').update({householdId: 'other'}));
  await assertFails(db.doc('receiptUploadLimits/alice').delete());
  await assertFails(reserve());
});
test('outsiders and forged payers cannot allocate slots', async () => {
  await assertFails(reserve('outsider', 'alice-first'));
  await assertFails(reserve('bob', 'alice-first'));
  await assertFails(reserve('alice', 'alice-first', {permit: {uid: 'bob'}}));
});
test('two users racing for the final slot cannot exceed the hard cap', async () => {
  await admin(db => db.doc('receiptUploadControl/global').update({count: 999}));
  const outcomes = await Promise.allSettled([reserve(), reserve('bob', 'bob-first')]);
  assert.equal(outcomes.filter(x => x.status === 'fulfilled').length, 1);
  assert.equal((await dbFor('alice').doc('receiptUploadControl/global').get()).data().count, 1000);
});
