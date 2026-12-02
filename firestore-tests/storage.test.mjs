import { readFileSync } from 'node:fs';
import { before, beforeEach, after, test } from 'node:test';
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import 'firebase/compat/firestore';
import 'firebase/compat/storage';

let env;
const path = 'households/house1/expenses/receipt/receipt.jpg';
const bytes = new Uint8Array([0xff, 0xd8, 0xff, 0xd9]);
const ref = (uid, objectPath = path) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext())
  .storage().ref(objectPath);
const upload = (uid, body = bytes, contentType = 'image/jpeg', objectPath = path) =>
  ref(uid, objectPath).put(body, { contentType });

before(async () => {
  env = await initializeTestEnvironment({
    // Cross-service Storage lookups use the emulator's configured project.
    // Run files sequentially so their database-clearing hooks cannot interfere.
    projectId: 'demo-roomease',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
    storage: { rules: readFileSync(new URL('../storage.rules', import.meta.url), 'utf8') },
  });
});
after(async () => { await env?.cleanup(); });
beforeEach(async () => {
  await env.clearStorage();
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc('households/house1/members/alice').set({ uid: 'alice' });
    await db.doc('households/house1/members/bob').set({ uid: 'bob' });
    await db.doc('households/house1/expenses/receipt').set({ paidBy: 'alice', hasReceipt: true });
  });
});

test('payer uploads; another current member reads the same receipt', async () => {
  await assertSucceeds(upload('alice'));
  await assertSucceeds(ref('bob').getMetadata());
});
test('unauthenticated users and outsiders cannot upload or read', async () => {
  await assertSucceeds(upload('alice'));
  for (const uid of [null, 'outsider']) {
    await assertFails(upload(uid));
    await assertFails(ref(uid).getMetadata());
  }
});
test('a member cannot upload another payer’s receipt or a missing expense', async () => {
  await assertFails(upload('bob'));
  await assertFails(upload('alice', bytes, 'image/jpeg', 'households/house1/expenses/missing/receipt.jpg'));
});
test('enforces JPEG content type, size limit, and exact object path', async () => {
  await assertFails(upload('alice', bytes, 'text/plain'));
  await assertFails(upload('alice', new Uint8Array(5 * 1024 * 1024 + 1)));
  await assertFails(upload('alice', bytes, 'image/jpeg', 'households/house1/expenses/receipt/other.jpg'));
});
test('retries reuse the same path; published receipts cannot be overwritten or deleted', async () => {
  await assertSucceeds(upload('alice'));
  await assertSucceeds(upload('alice'));
  await env.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc('households/house1/expenses/receipt').update({ receiptUploaded: true });
  });
  await assertFails(upload('alice'));
  await assertFails(ref('alice').delete());
  await assertSucceeds(ref('bob').getMetadata());
});
test('removed members immediately lose remote receipt access', async () => {
  await assertSucceeds(upload('alice'));
  await env.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc('households/house1/members/bob').delete();
  });
  await assertFails(ref('bob').getMetadata());
});
