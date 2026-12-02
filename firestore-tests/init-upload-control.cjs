// Administrator-only bootstrap. Never resets an existing counter.
// Local: FIRESTORE_EMULATOR_HOST=127.0.0.1:8080 node init-upload-control.cjs --project demo-roomease
// Live: node init-upload-control.cjs --project YOUR_PROJECT_ID --live
async function main() {
  const args = process.argv.slice(2);
  const project = args[args.indexOf('--project') + 1];
  if (!args.includes('--project') || !/^[a-z0-9-]+$/.test(project)) throw new Error('Supply --project PROJECT_ID');
  const emulator = process.env.FIRESTORE_EMULATOR_HOST;
  if (!emulator && !args.includes('--live')) throw new Error('Set FIRESTORE_EMULATOR_HOST or explicitly pass --live');
  let token = 'owner';
  if (!emulator) {
    const auth = require('firebase-tools/lib/auth');
    const account = auth.getGlobalDefaultAccount();
    if (!account) throw new Error('Sign in with firebase login first');
    token = (await auth.getAccessToken(account.tokens.refresh_token,
      ['https://www.googleapis.com/auth/cloud-platform'])).access_token;
  }
  const base = emulator ? `http://${emulator}` : 'https://firestore.googleapis.com';
  const name = `projects/${project}/databases/(default)/documents/receiptUploadControl/global`;
  const headers = {Authorization: `Bearer ${token}`, 'Content-Type': 'application/json'};
  const current = await fetch(`${base}/v1/${name}`, {headers});
  if (current.ok) {
    const existing = await current.json();
    console.log(JSON.stringify({initialized: false, preservedExistingCounter: true,
      count: existing.fields?.count?.integerValue, enabled: existing.fields?.enabled?.booleanValue}));
    return;
  }
  if (current.status !== 404) throw new Error(`Cannot read receipt control: HTTP ${current.status}`);
  const response = await fetch(`${base}/v1/projects/${project}/databases/(default)/documents:commit`, {
    method: 'POST', headers,
    body: JSON.stringify({writes: [{update: {name, fields: {enabled: {booleanValue: true},
      count: {integerValue: '0'}, lastPermitId: {stringValue: ''}}},
      updateTransforms: [{fieldPath: 'updatedAt', setToServerValue: 'REQUEST_TIME'}],
      currentDocument: {exists: false}}]}),
  });
  if (!response.ok) throw new Error(`Cannot initialize receipt control: HTTP ${response.status}`);
  console.log('Initialized receipt control: enabled, count 0. Rules enforce a lifetime maximum of 1000.');
}
main().catch(e => {console.error(e.message); process.exitCode = 1;});
