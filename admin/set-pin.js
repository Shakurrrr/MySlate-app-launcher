// admin/set-pin.js
// Usage:
//   node set-pin.js <uid> <6-digit-pin>
// Example:
//   node set-pin.js parent_123 246810

const admin = require('firebase-admin');
const crypto = require('crypto');
const path = require('path');

// Load service account from the same folder
const serviceAccount = require(path.join(__dirname, 'serviceAccount.json'));

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount),
});

function pbkdf2(pin, salt, iterations = 120000, keyLen = 32) {
  return crypto.pbkdf2Sync(pin, salt, iterations, keyLen, 'sha256');
}

async function setPin(uid, pin) {
  if (!uid) throw new Error('Missing <uid>');
  if (!/^\d{6}$/.test(pin || '')) throw new Error('PIN must be exactly 6 digits');

  const iterations = 120_000;
  const salt = crypto.randomBytes(16);
  const hash = pbkdf2(pin, salt, iterations);

  const payload = {
    pinHash: hash.toString('base64'),
    salt: salt.toString('base64'),
    iterations,
    enabled: true,
    updatedAt: Date.now()
  };

  await admin
    .firestore()
    .collection('users').doc(uid)
    .collection('security').doc('pin')
    .set(payload, { merge: true });

  console.log(`✅ PIN set for uid="${uid}" (enabled=true)`);
}

(async function main() {
  try {
    const uid = process.argv[2];
    const pin = process.argv[3];
    await setPin(uid, pin);
    process.exit(0);
  } catch (err) {
    console.error('❌', err.message);
    process.exit(1);
  }
})();
