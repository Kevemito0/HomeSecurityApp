import { readFileSync } from 'node:fs';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import {
  doc, getDoc, setDoc, updateDoc, deleteDoc, collection, query, where, limit, getDocs, writeBatch,
} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'demo-rules',
  firestore: { rules: readFileSync(new URL("../firestore.rules", import.meta.url), "utf8"), host: '127.0.0.1', port: 8080 },
});

let passed = 0, failed = 0;
async function t(name, fn) {
  try { await fn(); passed++; console.log('ok   ', name); }
  catch (e) { failed++; console.log('FAIL ', name, '-', e.message.split('\n')[0]); }
}

const db = (uid) => (uid ? env.authenticatedContext(uid) : env.unauthenticatedContext()).firestore();
const A = db('alice'), B = db('bob'), C = db('carol'), U = db(null);
const now = new Date();
const user = (uid, name, fam) => ({ 'User Name': name, 'E-Mail': `${uid}@x.com`, userId: uid, familyId: fam, inFamily: false });

async function createFamily(d, uid, fid) {
  const b = writeBatch(d);
  b.set(doc(d, 'Families', fid), { createdAt: now, familyName: 'Fam ' + fid, ownerId: uid });
  b.set(doc(d, 'Families', fid, 'members', uid), { email: `${uid}@x.com`, joinedAt: now, name: uid, role: 'Admin', userId: uid });
  b.set(doc(d, 'Rooms', fid), { 0: 'Kitchen', 1: 'Corridor', 2: 'Entrance' });
  b.set(doc(d, 'Rooms', fid, 'Kitchen', 'd1'), { Device: 'Gas Sensor' });
  b.update(doc(d, 'UsersTest', uid), { familyId: fid, inFamily: true });
  return b.commit();
}

// Same writes as joinFamily(); optionally also leaves the old family like prepareLeaveWrites()
async function join(d, uid, fid, inviteId, leave) {
  const b = writeBatch(d);
  b.update(doc(d, 'UsersTest', uid), { familyId: fid, inFamily: true });
  b.set(doc(d, 'Families', fid, 'members', uid), { userId: uid, name: uid, email: `${uid}@x.com`, joinedAt: now, role: 'Member', inviteId });
  b.update(doc(d, 'invites', inviteId), { isUsed: true });
  if (leave) {
    b.delete(doc(d, 'Families', leave.fid, 'members', uid));
    if (leave.closeFamily) { b.delete(doc(d, 'Families', leave.fid)); b.delete(doc(d, 'Rooms', leave.fid)); }
  }
  return b.commit();
}

async function leave(d, uid, fid, closeFamily) {
  const b = writeBatch(d);
  b.update(doc(d, 'UsersTest', uid), { familyId: 'random-' + Math.random(), inFamily: false });
  b.delete(doc(d, 'Families', fid, 'members', uid));
  if (closeFamily) { b.delete(doc(d, 'Families', fid)); b.delete(doc(d, 'Rooms', fid)); }
  return b.commit();
}

const invite = (d, id, fid, inviter) => setDoc(doc(d, 'invites', id), { code: id, createdAt: now, isUsed: false, familyId: fid, inviterId: inviter });

// ---- Registration and login
await t('register: create own profile', () => assertSucceeds(setDoc(doc(A, 'UsersTest', 'alice'), user('alice', 'Alice', 'rA'))));
await setDoc(doc(B, 'UsersTest', 'bob'), user('bob', 'Bob', 'rB'));
await setDoc(doc(C, 'UsersTest', 'carol'), user('carol', 'Carol', 'rC'));
await t('register: storing a Password field is refused', () => assertFails(setDoc(doc(db('eve'), 'UsersTest', 'eve'), { ...user('eve', 'Eve', 'rE'), Password: 'x' })));
await t('register: cannot create someone else\'s profile', () => assertFails(setDoc(doc(B, 'UsersTest', 'zed'), user('zed', 'Zed', 'rZ'))));
await t('login (signed out): username lookup with limit(1)', () => assertSucceeds(getDocs(query(collection(U, 'UsersTest'), where('User Name', '==', 'Alice'), limit(1)))));
await t('signed out: listing all users is refused', () => assertFails(getDocs(collection(U, 'UsersTest'))));
await t('read own profile', () => assertSucceeds(getDoc(doc(A, 'UsersTest', 'alice'))));
await t('read another user\'s profile is refused', () => assertFails(getDoc(doc(B, 'UsersTest', 'alice'))));

// ---- Create family
await t('alice creates family f1 (batch)', () => assertSucceeds(createFamily(A, 'alice', 'f1')));
await t('alice reads her family, members, rooms, devices', async () => {
  await assertSucceeds(getDoc(doc(A, 'Families', 'f1')));
  await assertSucceeds(getDocs(collection(A, 'Families', 'f1', 'members')));
  await assertSucceeds(getDoc(doc(A, 'Rooms', 'f1')));
  await assertSucceeds(getDocs(collection(A, 'Rooms', 'f1', 'Kitchen')));
});
await t('bob (outsider) cannot read f1, its members or rooms', async () => {
  await assertFails(getDoc(doc(B, 'Families', 'f1')));
  await assertFails(getDocs(collection(B, 'Families', 'f1', 'members')));
  await assertFails(getDoc(doc(B, 'Rooms', 'f1')));
});
await t('bob cannot point his profile at f1 (inFamily true)', () => assertFails(updateDoc(doc(B, 'UsersTest', 'bob'), { familyId: 'f1', inFamily: true })));
await t('bob cannot point his profile at f1 (inFamily false)', () => assertFails(updateDoc(doc(B, 'UsersTest', 'bob'), { familyId: 'f1', inFamily: false })));
await t('bob cannot add himself as a member without an invite', async () => {
  const b = writeBatch(B);
  b.update(doc(B, 'UsersTest', 'bob'), { familyId: 'f1', inFamily: true });
  b.set(doc(B, 'Families', 'f1', 'members', 'bob'), { userId: 'bob', role: 'Member', name: 'b', email: 'b' });
  await assertFails(b.commit());
});
await t('bob cannot take over f1 by creating an Admin member doc', async () => {
  const b = writeBatch(B);
  b.update(doc(B, 'UsersTest', 'bob'), { familyId: 'f1', inFamily: true });
  b.set(doc(B, 'Families', 'f1', 'members', 'bob'), { userId: 'bob', role: 'Admin', name: 'b', email: 'b' });
  await assertFails(b.commit());
});

// ---- Invites and joining
await t('alice creates an invite for f1', () => assertSucceeds(invite(A, 'inv1', 'f1', 'alice')));
await t('bob cannot create an invite for f1', () => assertFails(invite(B, 'invX', 'f1', 'bob')));
await t('bob looks up a code with limit(1)', () => assertSucceeds(getDocs(query(collection(B, 'invites'), where('code', '==', 'inv1'), where('isUsed', '==', false), limit(1)))));
await t('listing all invites is refused', () => assertFails(getDocs(collection(B, 'invites'))));
await t('invite for f1 cannot be used to join another family', async () => {
  await createFamily(C, 'carol', 'f2');
  await assertFails(join(B, 'bob', 'f2', 'inv1'));
});
await t('bob joins f1 with the invite (batch)', () => assertSucceeds(join(B, 'bob', 'f1', 'inv1')));
await t('bob now reads f1 and its rooms', async () => {
  await assertSucceeds(getDoc(doc(B, 'Families', 'f1')));
  await assertSucceeds(getDocs(collection(B, 'Rooms', 'f1', 'Kitchen')));
});
await t('a used invite cannot be reused', async () => {
  await leave(C, 'carol', 'f2', true);
  await assertFails(join(C, 'carol', 'f1', 'inv1'));
});
await t('bob (member) cannot rename f1', () => assertFails(updateDoc(doc(B, 'Families', 'f1'), { familyName: 'hacked' })));
await t('alice (owner) renames f1', () => assertSucceeds(updateDoc(doc(A, 'Families', 'f1'), { familyName: 'Home' })));
await t('bob cannot promote himself to Admin', () => assertFails(updateDoc(doc(B, 'Families', 'f1', 'members', 'bob'), { role: 'Admin' })));
await t('bob cannot remove alice', () => assertFails(deleteDoc(doc(B, 'Families', 'f1', 'members', 'alice'))));

// ---- Profile edit
await t('profile edit: update own name and email', () => assertSucceeds(updateDoc(doc(B, 'UsersTest', 'bob'), { 'User Name': 'Bobby', 'E-Mail': 'b2@x.com' })));
await t('profile edit: update own member name and email', () => assertSucceeds(updateDoc(doc(B, 'Families', 'f1', 'members', 'bob'), { name: 'Bobby', email: 'b2@x.com' })));
await t('profile edit: username uniqueness check with limit(2)', () => assertSucceeds(getDocs(query(collection(B, 'UsersTest'), where('User Name', '==', 'Alice'), limit(2)))));

// ---- Kick
await t('alice removes bob (batch)', async () => {
  const b = writeBatch(A);
  b.delete(doc(A, 'Families', 'f1', 'members', 'bob'));
  b.update(doc(A, 'UsersTest', 'bob'), { inFamily: false, familyId: 'rnd1' });
  await assertSucceeds(b.commit());
});
await t('bob can no longer read f1', () => assertFails(getDoc(doc(B, 'Families', 'f1'))));
await t('owner cannot change other fields of a member\'s profile', () => assertFails(updateDoc(doc(A, 'UsersTest', 'bob'), { 'User Name': 'x' })));

// ---- Leave
await t('bob rejoins with a new invite, then leaves (batch)', async () => {
  await invite(A, 'inv2', 'f1', 'alice');
  await assertSucceeds(join(B, 'bob', 'f1', 'inv2'));
  await assertSucceeds(leave(B, 'bob', 'f1', false));
  await assertFails(getDoc(doc(B, 'Families', 'f1')));
});

// ---- Switch family
await t('bob in f1 switches to carol\'s family f3 (one batch)', async () => {
  await invite(A, 'inv3', 'f1', 'alice');
  await join(B, 'bob', 'f1', 'inv3');
  await createFamily(C, 'carol', 'f3');
  await invite(C, 'inv4', 'f3', 'carol');
  await assertSucceeds(join(B, 'bob', 'f3', 'inv4', { fid: 'f1', closeFamily: false }));
  await assertSucceeds(getDoc(doc(B, 'Families', 'f3')));
  await assertFails(getDoc(doc(B, 'Families', 'f1')));
});

// ---- Last owner leaves and closes the family
await t('alice (owner, last member) leaves and deletes f1', () => assertSucceeds(leave(A, 'alice', 'f1', true)));
await t('a non-owner cannot delete a family', () => assertFails(deleteDoc(doc(B, 'Families', 'f3'))));

// ---- Alerts
await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'sensorAlerts', 'a1'), { gas: true, timestamp: now }));
await t('signed-in user reads alerts', () => assertSucceeds(getDocs(collection(A, 'sensorAlerts'))));
await t('signed-out user cannot read alerts', () => assertFails(getDocs(collection(U, 'sensorAlerts'))));
await t('users cannot write fake alerts', () => assertFails(setDoc(doc(A, 'sensorAlerts', 'fake'), { gas: true })));
await t('signed-in user clears an alert', () => assertSucceeds(deleteDoc(doc(A, 'sensorAlerts', 'a1'))));

console.log(`\n${passed} passed, ${failed} failed`);
await env.cleanup();
process.exit(failed ? 1 : 0);
