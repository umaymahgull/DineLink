// Firestore rules tests (spec Section 16). Run from this folder:
//   npm install
//   npm test            (needs the Firebase CLI: npm install -g firebase-tools)
const fs = require('fs');
const path = require('path');
const {
  initializeTestEnvironment, assertFails, assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc, updateDoc, deleteDoc } = require('firebase/firestore');

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-dinelink',
    firestore: { rules: fs.readFileSync(path.join(__dirname, '..', 'firestore.rules'), 'utf8') },
  });
});

after(async () => { await env.cleanup(); });

// A fresh world for every test: an owner, a waiter, a cook, two guests and Table 4 open with PIN 4827.
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users/owner'), { role: 'owner' });
    await setDoc(doc(db, 'users/waiter'), { role: 'waiter' });
    await setDoc(doc(db, 'users/cook'), { role: 'kitchen' });
    await setDoc(doc(db, 'users/hamza'), { role: 'guest' });
    await setDoc(doc(db, 'users/ayesha'), { role: 'guest' });
    await setDoc(doc(db, 'tables/T04'), { number: 4, status: 'open', sessionId: 's1' });
    await setDoc(doc(db, 'tables/T04/private/session'), { pin: '4827', requirePin: true });
    await setDoc(doc(db, 'sessions/s1'), { tableId: 'T04', status: 'active', requirePin: true });
    await setDoc(doc(db, 'sessions/s1/members/hamza'), { displayName: 'Hamza', pin: '4827' });
    await setDoc(doc(db, 'menuItems/naan'), { name: 'Naan', price: 60, isAvailable: true });
    await setDoc(doc(db, 'orders/pending1'), { sessionId: 's1', tableId: 'T04', placedByUid: 'hamza', status: 'pending', items: [{ itemId: 'naan', qty: 1 }] });
    await setDoc(doc(db, 'orders/accepted1'), { sessionId: 's1', tableId: 'T04', placedByUid: 'hamza', status: 'accepted', items: [{ itemId: 'naan', qty: 1 }] });
  });
});

const as = (uid) => env.authenticatedContext(uid).firestore();
const newOrder = (uid) => ({ sessionId: 's1', tableId: 'T04', placedByUid: uid, status: 'pending', items: [{ itemId: 'naan', qty: 2 }] });

describe('orders', () => {
  it('a member can order while the table is open', async () => {
    await assertSucceeds(setDoc(doc(as('hamza'), 'orders/o1'), newOrder('hamza')));
  });

  it('a guest who did not join cannot order', async () => {
    await assertFails(setDoc(doc(as('ayesha'), 'orders/o2'), newOrder('ayesha')));
  });

  it('nobody can order at a closed table', async () => {
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), 'tables/T04'), { status: 'closed', sessionId: null }));
    await assertFails(setDoc(doc(as('hamza'), 'orders/o3'), newOrder('hamza')));
  });

  it('a guest cannot skip to cooking or served', async () => {
    await assertFails(updateDoc(doc(as('hamza'), 'orders/pending1'), { status: 'cooking' }));
    await assertFails(updateDoc(doc(as('hamza'), 'orders/pending1'), { status: 'served' }));
  });

  it('a guest can cancel their own pending order but not someone else\'s', async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'sessions/s1/members/ayesha'), { displayName: 'Ayesha' }));
    await assertFails(updateDoc(doc(as('ayesha'), 'orders/pending1'), { status: 'cancelled' }));
    await assertSucceeds(updateDoc(doc(as('hamza'), 'orders/pending1'), { status: 'cancelled' }));
  });

  it('the kitchen moves accepted -> cooking -> ready but cannot accept', async () => {
    await assertFails(updateDoc(doc(as('cook'), 'orders/pending1'), { status: 'accepted' }));
    await assertSucceeds(updateDoc(doc(as('cook'), 'orders/accepted1'), { status: 'cooking' }));
    await assertSucceeds(updateDoc(doc(as('cook'), 'orders/accepted1'), { status: 'ready' }));
  });

  it('a waiter accepts or rejects but cannot start cooking', async () => {
    await assertFails(updateDoc(doc(as('waiter'), 'orders/accepted1'), { status: 'cooking' }));
    await assertSucceeds(updateDoc(doc(as('waiter'), 'orders/pending1'), { status: 'accepted', acceptedBy: 'waiter' }));
  });
});

describe('joining a table', () => {
  it('the wrong PIN is refused, the right PIN works', async () => {
    await assertFails(setDoc(doc(as('ayesha'), 'sessions/s1/members/ayesha'), { displayName: 'Ayesha', pin: '0000' }));
    await assertSucceeds(setDoc(doc(as('ayesha'), 'sessions/s1/members/ayesha'), { displayName: 'Ayesha', pin: '4827' }));
  });

  it('a member cannot change the session', async () => {
    await assertFails(updateDoc(doc(as('hamza'), 'sessions/s1'), { status: 'closed' }));
  });
});

describe('owner-only writes', () => {
  it('only the owner deletes dishes or edits the restaurant', async () => {
    await assertFails(deleteDoc(doc(as('waiter'), 'menuItems/naan')));
    await assertFails(setDoc(doc(as('waiter'), 'config/restaurant'), { name: 'X' }));
    await assertSucceeds(setDoc(doc(as('owner'), 'config/restaurant'), { name: 'Dera Kitchen' }));
    await assertSucceeds(deleteDoc(doc(as('owner'), 'menuItems/naan')));
  });

  it('staff may only switch a dish on or off', async () => {
    await assertSucceeds(updateDoc(doc(as('waiter'), 'menuItems/naan'), { isAvailable: false }));
    await assertFails(updateDoc(doc(as('waiter'), 'menuItems/naan'), { price: 1 }));
  });

  it('a guest cannot make themselves staff', async () => {
    await assertFails(updateDoc(doc(as('hamza'), 'users/hamza'), { role: 'owner' }));
  });
});

describe('reviews', () => {
  const review = { sessionId: 's1', uid: 'hamza', tableNumber: 4, rating: 5, comment: 'Great karahi' };

  it('only after the bill is paid, and only once', async () => {
    await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'bills/s1'), { status: 'open' }));
    await assertFails(setDoc(doc(as('hamza'), 'reviews/s1_hamza'), review));
    await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), 'bills/s1'), { status: 'paid' }));
    await assertSucceeds(setDoc(doc(as('hamza'), 'reviews/s1_hamza'), review));
    await assertFails(setDoc(doc(as('hamza'), 'reviews/s1_hamza'), { ...review, rating: 1 }));
  });
});
