# Firebase Spark (₱0), Branded HTML Email Relay, Custom `/auth/action` Page & Gemini Safety Gate Setup

**Hold High The Shop** is architected to run **100% end-to-end on the free Firebase Spark Plan (₱0/month — no credit card required)** paired with a free Google Apps Script HTML Email Relay, a custom branded Firebase Hosting verification page (`/auth/action`), and the free Google AI Studio Gemini API tier.

> **Why no Blaze plan needed?**
> - Compressed WebP photos (`<= 960px`, `< 180 KB`) are stored in dedicated Cloud Firestore `media/{mediaId}` documents and cached locally on each phone in `filesDir/media/`.
> - Branded HTML **"Verify My UC Email"** button emails and moderator notices are sent via [`docs/EMAIL_RELAY_APPS_SCRIPT.gs`](./EMAIL_RELAY_APPS_SCRIPT.gs) (`MailApp.sendEmail`) directly to `@students.uc-bcf.edu.ph` Microsoft Outlook inboxes at ₱0/month!
> - Clicking the email button opens our custom UC-branded verification & password-reset web page hosted on free **Firebase Hosting** (`https://<project-id>.web.app/auth/action`).

---

## Step 1: Create Your Free Firebase Project (2 minutes)

1. Go to [https://console.firebase.google.com](https://console.firebase.google.com) and click **Create a project**.
2. Name it `hold-high-the-shop` (keep it on the **Spark (Free)** plan — no billing account needed).
3. Disable Google Analytics (optional, faster setup) and click **Create project**.

---

## Step 2: Enable Email/Password Auth

1. In the Firebase Console sidebar, go to **Build → Authentication → Get started**.
2. Open the **Sign-in method** tab → click **Email/Password** → enable the first toggle (**Email/Password**) → click **Save**.
3. *(Recommended)* Under **Templates → Password reset** (and **Email address verification**), set Sender name to `Hold High The Shop (UC)`. After deploying Firebase Hosting in Step 8 you can optionally point **Customize action URL** at `https://hold-high-the-shop.web.app/auth/action` (see Step 8.3; Firebase may refuse this for some projects, which is fine).

---

## Step 3: Enable Cloud Firestore & Publish Security Rules

1. Go to **Build → Firestore Database → Create database**.
2. Choose **Standard edition** → pick `asia-southeast1` (Singapore, lowest latency for Baguio City) → start in **Production mode**.
3. Open the **Rules** tab, copy the full contents of [`firestore.rules`](../firestore.rules) from this repository, paste it into the editor, and click **Publish**.
   - **Important**: Re-publish [`firestore.rules`](../firestore.rules) after pulling updates so Firestore enforces single-use 192-bit verification link tokens (`email_verifications/{token}` + atomic batch redemption onto `users/{uid}`), `@students.uc-bcf.edu.ph` validation, per-thread chat isolation, and Console-only admin authorization!

---

## Step 4: Enable Branded HTML Verify Button & Moderation Emails (₱0 Google Apps Script)

1. Open [https://script.google.com](https://script.google.com) and click **New project**.
2. Copy the entire contents of [`docs/EMAIL_RELAY_APPS_SCRIPT.gs`](./EMAIL_RELAY_APPS_SCRIPT.gs), paste it into `Code.gs`, and click **Save**.
3. Click **Deploy → New deployment**:
   - Select type: **Web app**
   - Execute as: **Me**
   - Who has access: **Anyone**
   - Click **Deploy**, authorize Mail permissions, and copy the generated **Web app URL** (`https://script.google.com/macros/s/.../exec`).
4. Before deploying, open **Project Settings (gear) → Script properties → Add script property** and set:
   ```text
   RELAY_SHARED_SECRET = <a long random string you generate>
   ```
   **The relay refuses every send until this is set.** Generate one with
   `openssl rand -hex 32`.
5. Open `local.properties` at the root of this repository and add:
   ```properties
   EMAIL_WEBHOOK_URL=https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec
   EMAIL_WEBHOOK_SECRET=<the same random string>
   ```
   *(By default, verification buttons point automatically to `https://<your-firebase-project-id>.web.app/auth/action`; you can override this with `VERIFY_WEB_URL=https://...` if needed.)*
6. Also add both of these to `admin-web/.env.local` so moderator actions (listing removals, official warnings, suspensions, and reinstatements) send layouted HTML emails too:
   ```properties
   VITE_EMAIL_WEBHOOK_URL=https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec
   VITE_EMAIL_WEBHOOK_SECRET=<the same random string>
   ```

### Branded password-reset emails

Firebase won't let this project customise its own Auth email templates (see Step 8.3), so the relay sends the password-reset email instead. When a student taps **Forgot password**, the app asks the relay, the relay asks Firebase Auth for a one-time reset code (as you, the project owner) and emails a green **Reset My Password** button to `https://hold-high-the-shop.web.app/auth/action`. Until this is set up, the app falls back to Firebase's plain reset email, which still works.

1. In the Apps Script editor, open **Project Settings (gear)** and tick **Show "appsscript.json" manifest file in editor**.
2. Open `appsscript.json` and replace its contents with [`docs/EMAIL_RELAY_APPSSCRIPT_MANIFEST.json`](./EMAIL_RELAY_APPSSCRIPT_MANIFEST.json). It adds the `cloud-platform` permission the relay needs to talk to Firebase Auth. Save.
3. The Google account that owns the script (shown top right in the Apps Script editor) needs two roles on the `hold-high-the-shop` project. Grant them at [IAM](https://console.cloud.google.com/iam-admin/iam?project=hold-high-the-shop) unless that account is already an **Owner**:
   - **Service Usage Consumer** (`roles/serviceusage.serviceUsageConsumer`). Without it the log says *"Caller does not have required permission to use project"*.
   - **Firebase Authentication Admin** (`roles/firebaseauth.admin`). This lets the relay create reset codes.

   New roles can take a few minutes to apply. If your Firebase project ID is different, add the script property `FIREBASE_PROJECT_ID = <your-project-id>`.
4. Select `testRelay` in the toolbar and click **Run** to re-authorize. Google will ask for the new permission: **Review permissions → Advanced → Go to project → Allow**.
5. Select `testPasswordResetSetup` and click **Run**. The log should say `PERMISSIONS OK`. Then add the script property `TEST_RESET_EMAIL = <your own UC email that has an account>`, select `testPasswordResetForMe` and click **Run**. It should say `Password reset relay: READY`. Neither test sends an email or logs the reset code.
   After deploying (next step), opening your `/exec` URL in a browser should show `"actions": ["send", "moderate", "passwordReset"]`. If `actions` is missing, the old version is still deployed.
6. Publish the change: **Deploy → Manage deployments → Edit (pencil) → Version: New version → Deploy**. The `/exec` URL stays the same, so the app needs no rebuild.
7. Test it for real: tap **Forgot password** in the app with your own UC account. The email should come from `Hold High The Shop (UC)` and open the green reset page.

**Verify the relay's defences locally** (no Firebase or network needed):

```bash
cd admin-web && npm install && npm test
```

This runs the security regression suite in `admin-web/test/` against the real
`docs/EMAIL_RELAY_APPS_SCRIPT.gs` with the Apps Script globals stubbed. It asserts
that the relay fails closed without a secret, ignores any caller-supplied HTML,
pins the recipient domain and the verification link, strips CR/LF, rate-limits per
recipient, never returns the Gemini key, and only ever emails a password-reset code
to the account's own inbox (never back to the caller or into the logs). Run it after
any edit to the relay.

> **Why the "secret" is not really a secret.** Both the Android APK and the admin
> web bundle ship this token in plain text, so treat it as public. The relay's real
> protection is that it only renders its own six fixed campus notices from a
> template name plus plain-text fields — it rejects caller-supplied HTML outright —
> and rate-limits sends per recipient. Even someone holding the URL and the token
> cannot use it to send arbitrary mail to students.

---

## Step 5: Connect the Android App (`google-services.json`)

1. In Firebase Console → **Project Settings** (gear icon) → **Your apps → Add app → Android**.
2. Enter Android package name:
   ```text
   com.nevergrowold.holdhightheshop
   ```
3. Download **`google-services.json`** and place it at:
   ```text
   app/google-services.json
   ```
   *(Already listed in `.gitignore` so credentials are never pushed to GitHub.)*
4. **Skip the "Add Firebase SDK" Gradle screen in the Firebase Console**—click **Next → Continue to console**. Both `com.google.gms.google-services` (`4.6.0`) and Firebase Auth + Firestore SDKs are already pre-configured using Firebase BOM `34.12.0` (do not bump to `35.2.0` under AGP 9.4.1).
5. Sync/rebuild the app in Android Studio or via `./gradlew assembleDebug`.

---

## Step 6: Enable the Live Gemini 3.5 Flash-Lite Safety Gate (Free Tier)

1. Visit [https://aistudio.google.com/apikey](https://aistudio.google.com/apikey) and click **Create API key** (free tier).
2. Add your key to the **Apps Script relay**, not to the app: open your relay
   project → **Project Settings (gear) → Script properties → Add script property**:
   ```text
   GEMINI_API_KEY = your_gemini_api_key_here
   ```
3. Sync/rebuild the Android app. Every Create & Edit Listing submission inspects both text and up to 3 compressed WebP photos via **Gemini 3.5 Flash-Lite** (`gemini-3.5-flash-lite`), proxied through the relay's `moderate` action.

> **Do not put the Gemini key in `local.properties`.** It would become a
> `BuildConfig` string constant, and string constants survive into the shipped APK
> in plain text (R8 does not obfuscate them), so anyone who installs the app could
> extract the key and bill your quota — and once the quota was exhausted the
> prohibited-item gate would stop running for every real student. Keeping the key
> in Script Properties means it never leaves the server. The app reaches Gemini
> only through `EMAIL_WEBHOOK_URL`; if that is unset, listings fall back to
> `PENDING_REVIEW` for a moderator to check by hand.

---

## Step 7: Launch the Admin Operations Dashboard (`/admin-web/`)

1. In Firebase Console → **Project Settings → Your apps → Add app → Web (`</>`)**, register `hold-high-the-shop-admin`, and copy the `firebaseConfig` object.
2. Copy `admin-web/.env.example` to `admin-web/.env.local` and paste your keys:
   ```env
   VITE_FIREBASE_API_KEY=...
   VITE_FIREBASE_AUTH_DOMAIN=...
   VITE_FIREBASE_PROJECT_ID=...
   VITE_FIREBASE_STORAGE_BUCKET=...
   VITE_FIREBASE_MESSAGING_SENDER_ID=...
   VITE_FIREBASE_APP_ID=...
   VITE_EMAIL_WEBHOOK_URL=https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec
   ```
3. **Create your Admin account** (Console-only for security):
   - In **Authentication → Users**, create (or pick) your moderator account and copy its **User UID**.
   - In **Firestore Database → Data**, create collection `admins` → Document ID: `<Admin User UID>` → add `role = "moderator"` and `email = "your-admin@students.uc-bcf.edu.ph"`.
4. Run the portal locally:
   ```bash
   cd admin-web
   npm install
   npm run dev
   ```

---

## Step 8: Deploy Custom Branded Verification & Password Reset Page (`/auth/action`)

`admin-web` includes our custom UC-branded verification & password-reset web handler ([`AuthActionPage.jsx`](../admin-web/src/AuthActionPage.jsx)) at `/auth/action`. It replaces Firebase's plain verification and password-reset page, requires an explicit button click before redeeming one-time tokens (preventing Microsoft 365 Safe Links scanners from consuming links early), unlocks the Android app automatically via real-time Firestore sync, and offers a one-tap **Open Hold High The Shop** deep link (`holdhightheshop://market`).

1. Build and deploy to free **Firebase Hosting (Spark Plan)** from your machine (ensure `admin-web/.env.local` is filled out first):
   ```bash
   cd admin-web && npm run build
   cd .. && npx firebase-tools deploy --only hosting
   ```
2. Verify it live in your browser by opening:
   ```text
   https://hold-high-the-shop.web.app/auth/action
   ```
3. *(Optional)* In **Firebase Console → Authentication → Templates → Email address verification** → click the pencil (**Edit**) icon → **Customize action URL** → set:
   ```text
   https://hold-high-the-shop.web.app/auth/action
   ```
   Click **Save**. The one action URL applies to the **Email address verification**, **Password reset** and **Email address change** templates.

   > **"An error occurred updating the action URL"?** Firebase can block template changes for a project. Setting the same field through the API returns `EMAIL_TEMPLATE_UPDATE_NOT_ALLOWED`:
   > ```bash
   > curl -X PATCH \
   >   -H "Authorization: Bearer $(gcloud auth print-access-token)" \
   >   -H "X-Goog-User-Project: hold-high-the-shop" \
   >   -H "Content-Type: application/json" \
   >   "https://identitytoolkit.googleapis.com/admin/v2/projects/hold-high-the-shop/config?updateMask=notification.sendEmail.callbackUri" \
   >   -d '{"notification":{"sendEmail":{"callbackUri":"https://hold-high-the-shop.web.app/auth/action"}}}'
   > ```
   > Firebase does not document this error. It appears to be a project-level restriction on editing email templates, not a problem with the URL or Hosting. **You can skip this step:** the Apps Script relay (Step 4) sends both branded emails itself. Verification links already open `/auth/action`, and password resets do too once you finish **Branded password-reset emails** in Step 4.

---

## Step 9: Shared Listing Links (`/listing/<id>`, `/seller/<uid>`)

When a student taps **Share** on a listing, the app now shares a link on your Firebase Hosting site, e.g. `https://hold-high-the-shop.web.app/listing/item_1732…`. The same Step 8 deploy serves [`ShareLinkPage.jsx`](../admin-web/src/ShareLinkPage.jsx) at those paths, which hands the link straight back to the installed app (opening that exact listing after sign-in) or explains how to get the app.

The share host is chosen at build time, in this order: `SHARE_WEB_HOST` in `local.properties`, the host of `VERIFY_WEB_URL`, then `<project_id>.web.app` from `app/google-services.json` (fallback `hold-high-the-shop.web.app`). Set `SHARE_WEB_HOST=your-site.web.app` only if your Hosting site differs from your project id.

**Optional: open links directly in the app without the web page (Android App Links).**

1. Get your signing certificate fingerprint (debug key shown; use your release keystore for release builds):
   ```bash
   keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep SHA256
   ```
2. Create `admin-web/public/.well-known/assetlinks.json`:
   ```json
   [{
     "relation": ["delegate_permission/common.handle_all_urls"],
     "target": {
       "namespace": "android_app",
       "package_name": "com.nevergrowold.holdhightheshop",
       "sha256_cert_fingerprints": ["AA:BB:...your SHA256..."]
     }
   }]
   ```
3. Rebuild and redeploy Hosting (Step 8). Reinstall the app; Android verifies the link on install.

---

## Step 10: One-Time Data Migration (only if you already have live data)

The security rules now scope `exchanges` to the two students in each deal, and the
app queries them with `whereArrayContains("participants", uid)`. Exchange documents
written **before** this change have no `participants` field, so they will not match
that query and will disappear from students' completed-deal history.

**If your Firestore has no real exchange documents yet, skip this step** — new
exchanges carry the field automatically.

Otherwise run this once from your machine (needs a service-account key from
Firebase Console → Project Settings → Service accounts → Generate new private key):

```bash
npm install firebase-admin
```

```js
// backfill-exchanges.js — run once, then delete, then delete the key file.
const admin = require('firebase-admin')
admin.initializeApp({ credential: admin.credential.cert(require('./serviceAccountKey.json')) })
const db = admin.firestore()

;(async () => {
  const snap = await db.collection('exchanges').get()
  let patched = 0
  for (const doc of snap.docs) {
    const d = doc.data()
    if (Array.isArray(d.participants) && d.participants.length === 2) continue
    const participants = [d.giverUid, d.receiverUid].filter(Boolean)
    if (participants.length !== 2) {
      console.warn('skipping (incomplete uids):', doc.id)
      continue
    }
    await doc.ref.update({ participants })
    patched++
  }
  console.log(`patched ${patched} of ${snap.size} exchanges`)
  process.exit(0)
})()
```

Two smaller notes on in-flight data, both of which self-heal and need no script:

- **Listings** gain a `dealUid` field that records which student holds the active
  deal. A reservation that was already accepted before the upgrade has no
  `dealUid`, so that buyer cannot reopen the listing by cancelling; the owner can
  still cancel it, and the field is set correctly the next time a request is
  accepted.
- **Loans** gain a `requestId` linking them to the borrow request. A loan started
  before the upgrade falls back to looking up the borrower's request for that
  listing when the return is confirmed. The only case that cannot be recovered is
  a loan created by the old "lend to any student" picker, which had no request
  behind it at all — that picker now only offers students who actually sent a
  borrow request.

---

## Step 10: Send Builds to Teammates with Firebase App Distribution (free)

**What it is:** Firebase's free service for sending test builds of the app to a list of people. You upload an APK once; each teammate gets an email invite the first time, installs the **Firebase App Tester** app, and is notified of every new build with a one-tap install or update. No passing APK files around.

Every build now gets a higher version number automatically (`versionCode` = number of commits, `versionName` = `1.0.<that number>`), so phones and App Tester treat each new APK as an update.

> **Build every release on the same computer.** Android only installs an update signed with the same key as the installed app, and debug APKs are signed with a key unique to the computer that built them. A teammate whose copy came from a different computer must uninstall once, then install from App Tester. Their chats, listings and deals come back after signing in.

### One-time setup (about 5 minutes)

1. **Firebase Console → Release & Monitor → App Distribution → Get started** (pick the Android app `com.nevergrowold.holdhightheshop`).
2. Open the **Testers & Groups** tab → **Add group** named `team` (its alias must be `team`) → add each teammate's email.
   *(Optional: put extra tester emails, one per line, in `firebase/app-distribution-testers.txt`. It is gitignored so emails stay out of the repo.)*
3. On the computer you build on, sign in to Firebase once:
   ```bash
   npx firebase-tools login
   ```

### Every time you want to send an update

1. Pull `main` in Android Studio, then **Build → Build APK(s)**.
2. From the repository folder (PowerShell works too):
   ```bash
   node scripts/distribute-apk.mjs "What changed in this build"
   ```
   Leave out the quoted text to use the last 5 commit messages as release notes. Add `--dry-run` to see the exact command without uploading.

### What teammates do (first time only)

1. Open the invite email from Firebase App Distribution on their Android phone and tap **Get started**.
2. Install **Firebase App Tester** when prompted, and allow it to install apps (Settings → Install unknown apps).
3. Tap **Download** on Hold High The Shop. From then on, App Tester notifies them of each new build; one tap updates the app.
