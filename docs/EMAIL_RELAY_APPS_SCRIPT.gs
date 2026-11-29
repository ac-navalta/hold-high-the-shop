/**
 * Hold High The Shop — Campus Notification Relay (Google Apps Script)
 * 100% Free (₱0/month, no credit card, no Firebase Blaze plan required).
 *
 * SECURITY MODEL (read before editing)
 * ------------------------------------
 * This Web App is deployed with "Who has access: Anyone", because Apps Script
 * cannot authenticate a Firebase user. Its URL is embedded in the Android APK and
 * in the admin web bundle, so the URL and any shared secret shipped beside it must
 * be assumed PUBLIC. The relay therefore never trusts its caller, and defends with:
 *
 *   1. NO CALLER-SUPPLIED HTML. Callers pass `template` + plain-text `fields`.
 *      Every field is HTML-escaped here and dropped into a fixed layout, so a
 *      caller cannot inject links, markup or styling. Even with the URL and the
 *      shared secret in hand, an attacker can only make the relay send one of the
 *      six fixed campus notices — never an arbitrary phishing page.
 *   2. RECIPIENT PINNING. `to` must be a single @students.uc-bcf.edu.ph address.
 *   3. HEADER-INJECTION GUARD. CR/LF and control characters are stripped from
 *      every field before rendering.
 *   4. RATE LIMITING. Per-recipient and global hourly caps, so a leaked URL
 *      cannot be used to mail-bomb a student or burn the Gmail quota.
 *   5. SHARED SECRET (defence in depth only). Required, but treated as a speed
 *      bump against drive-by scanning — never as real authentication, since it
 *      ships inside the clients.
 *   6. SERVER-SIDE API KEY. The Gemini moderation key lives ONLY in Script
 *      Properties here and is never returned to a caller, so it cannot be
 *      extracted from the APK (see `action: "moderate"`).
 *   7. SERVER-MINTED RESET LINKS. `action: "passwordReset"` asks Firebase Auth for
 *      the reset code itself (as the project owner) and emails it ONLY to the
 *      account's own UC inbox. The link and code are never returned to the
 *      caller, unknown emails get the same neutral reply, and the reset template
 *      is not reachable through `action: "send"`.
 *
 * Do NOT add an endpoint that forwards caller-supplied HTML, do NOT return
 * GEMINI_API_KEY to a caller, and do NOT return a password-reset link or code to
 * a caller. Each would undo 1, 6 or 7.
 *
 * Setup / Update (~2 minutes):
 * 1. Open https://script.google.com and open your project (or click "New project").
 * 2. Replace `Code.gs` with this entire file and click Save (Ctrl+S).
 * 3. Click the gear (Project Settings) -> "Script properties" -> "Add script property"
 *    and add:
 *      RELAY_SHARED_SECRET = <a long random string you generate>   (REQUIRED)
 *      GEMINI_API_KEY      = <your Google AI Studio key>           (optional)
 *      FIREBASE_PROJECT_ID = hold-high-the-shop                     (optional, this is the default)
 *    The relay refuses every send until RELAY_SHARED_SECRET is set.
 * 3b. Branded password-reset emails: Project Settings -> tick "Show appsscript.json
 *    manifest file in editor", then replace appsscript.json with
 *    docs/EMAIL_RELAY_APPSSCRIPT_MANIFEST.json. It adds the cloud-platform scope
 *    the relay needs to ask Firebase Auth for reset codes. Unless the Google account
 *    that owns this script is an Owner of the Firebase project, grant it the
 *    "Service Usage Consumer" and "Firebase Authentication Admin" roles in IAM.
 * 4. Select `testRelay` in the toolbar dropdown and click "Run" once to grant
 *    Gmail send and Firebase permissions (Review permissions -> Advanced -> Go to
 *    project -> Allow). Then run `testPasswordResetSetup` (permissions) and, with the
 *    script property TEST_RESET_EMAIL set to your own UC email, `testPasswordResetForMe`
 *    (a real account). Neither sends any email or logs the reset code.
 * 5. Click "Deploy" -> "New deployment" (or "Manage deployments" -> Edit -> Version: "New version"):
 *    - Select type: "Web app"
 *    - Execute as: "Me"
 *    - Who has access: "Anyone"
 *    - Click "Deploy" and copy the Web App URL (ends with `/exec`).
 * 6. Paste the `/exec` URL and the SAME shared secret into:
 *    - `local.properties` -> EMAIL_WEBHOOK_URL=https://script.google.com/macros/s/.../exec
 *                            EMAIL_WEBHOOK_SECRET=<the same random string>
 *    - `admin-web/.env.local` -> VITE_EMAIL_WEBHOOK_URL=https://script.google.com/macros/s/.../exec
 *    (The admin web bundle intentionally does NOT carry the secret; see
 *     admin-web/src/emailService.js.)
 * 7. Rebuild the Android app (`Sync Project with Gradle Files` -> Run) and restart `npm run dev`.
 *
 * Why GmailApp instead of MailApp?
 * `GmailApp.sendEmail` sends directly through your authenticated Gmail mailbox
 * (full gmail.com SPF + DKIM + DMARC alignment, and every message is logged in
 * your Gmail "Sent" folder), whereas `MailApp` uses `gappssmtp.com` bounce
 * headers that strict Microsoft 365 EDU gateways often silently drop.
 */

const SENDER_NAME = 'Hold High The Shop (UC)';
const STUDENT_DOMAIN = '@students.uc-bcf.edu.ph';
const STUDENT_EMAIL_RE = /^[a-z0-9][a-z0-9._%+-]{0,63}@students\.uc-bcf\.edu\.ph$/;

// Rate limits. A leaked relay URL cannot exceed these.
const MAX_PER_RECIPIENT_PER_HOUR = 5;
const MAX_TOTAL_PER_HOUR = 120;

const GEMINI_MODEL = 'gemini-3.5-flash-lite';
const GEMINI_ENDPOINT =
  'https://generativelanguage.googleapis.com/v1beta/models/' + GEMINI_MODEL + ':generateContent';
const MAX_MODERATION_BYTES = 1500000; // ~3 compressed WebP photos plus prompt

// =============================================================================
// Entry points
// =============================================================================

function doGet() {
  return jsonResponse({
    ok: true,
    service: 'Hold High The Shop Campus Notification Relay',
    templates: Object.keys(TEMPLATES),
    // Lets setup confirm which relay version is deployed (passwordReset arrived in PR #15).
    actions: ['send', 'moderate', 'passwordReset'],
    configured: Boolean(sharedSecret()),
    quotaRemaining: MailApp.getRemainingDailyQuota(),
  });
}

function doPost(e) {
  try {
    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse({ ok: false, error: 'Missing request payload' });
    }

    let body;
    try {
      body = JSON.parse(e.postData.contents);
    } catch (parseErr) {
      return jsonResponse({ ok: false, error: 'Malformed JSON payload' });
    }

    // Fail closed: no secret configured means the relay is not set up yet.
    const secret = sharedSecret();
    if (!secret) {
      return jsonResponse({
        ok: false,
        error: 'Relay not configured: set the RELAY_SHARED_SECRET script property.',
      });
    }
    if (!constantTimeEquals(String(body.secret || ''), secret)) {
      return jsonResponse({ ok: false, error: 'Unauthorized' });
    }

    const action = String(body.action || 'send').trim();
    if (action === 'moderate') {
      return handleModerate(body);
    }
    if (action === 'passwordReset') {
      return handlePasswordReset(body);
    }
    if (action !== 'send') {
      return jsonResponse({ ok: false, error: 'Unsupported action' });
    }
    return handleSend(body);
  } catch (err) {
    return jsonResponse({ ok: false, error: String(err && err.message ? err.message : err) });
  }
}

// =============================================================================
// Template-rendered email send
// =============================================================================

function handleSend(body) {
  const to = String(body.to || '').trim().toLowerCase();
  if (!STUDENT_EMAIL_RE.test(to)) {
    return jsonResponse({ ok: false, error: 'Recipient must be a ' + STUDENT_DOMAIN + ' address' });
  }

  const templateKey = String(body.template || '').trim();
  const template = TEMPLATES[templateKey];
  if (!template) {
    return jsonResponse({ ok: false, error: 'Unknown template: ' + templateKey });
  }

  // Every field is coerced to a short, single-line, control-character-free string.
  const fields = sanitizeFields(body.fields);

  const limited = enforceRateLimit(to);
  if (limited) {
    return jsonResponse({ ok: false, error: limited, rateLimited: true });
  }

  const rendered = template(fields);
  const subject = cleanHeader(rendered.subject);
  if (!subject) {
    return jsonResponse({ ok: false, error: 'Template produced an empty subject' });
  }

  GmailApp.sendEmail(to, subject, rendered.text, {
    htmlBody: rendered.html,
    name: SENDER_NAME,
  });

  return jsonResponse({
    ok: true,
    template: templateKey,
    quotaRemaining: MailApp.getRemainingDailyQuota(),
  });
}

/**
 * Normalizes caller input: strings only, single line, control characters removed,
 * length capped. Rendering always escapes on top of this.
 */
function sanitizeFields(raw) {
  const out = {};
  if (!raw || typeof raw !== 'object') return out;
  const keys = Object.keys(raw);
  for (let i = 0; i < keys.length && i < 20; i++) {
    const key = keys[i];
    if (!/^[A-Za-z][A-Za-z0-9_]{0,31}$/.test(key)) continue;
    out[key] = cleanField(raw[key]);
  }
  return out;
}

function cleanField(value) {
  if (value === null || value === undefined) return '';
  if (typeof value === 'number' || typeof value === 'boolean') return String(value);
  return String(value)
    .replace(/[\u0000-\u001F\u007F​-‍﻿]/g, ' ')
    .replace(/\s{2,}/g, ' ')
    .trim()
    .slice(0, 300);
}

function cleanHeader(value) {
  return String(value || '')
    .replace(/[\r\n\u0000-\u001F\u007F]/g, ' ')
    .replace(/\s{2,}/g, ' ')
    .trim()
    .slice(0, 180);
}

function firstName(raw) {
  const name = cleanField(raw);
  if (!name) return 'UCian';
  return name.split(' ')[0] || 'UCian';
}

// =============================================================================
// Rate limiting (per recipient + global, hourly)
// =============================================================================

function enforceRateLimit(recipient) {
  const cache = CacheService.getScriptCache();
  const lock = LockService.getScriptLock();
  try {
    lock.waitLock(5000);
  } catch (lockErr) {
    return 'Relay busy, please retry';
  }
  try {
    const perKey = 'rl_' + Utilities.base64EncodeWebSafe(recipient);
    const perCount = Number(cache.get(perKey) || 0);
    if (perCount >= MAX_PER_RECIPIENT_PER_HOUR) {
      return 'Too many messages to this recipient in the last hour';
    }

    const totalCount = Number(cache.get('rl_total') || 0);
    if (totalCount >= MAX_TOTAL_PER_HOUR) {
      return 'Relay hourly send limit reached';
    }

    cache.put(perKey, String(perCount + 1), 3600);
    cache.put('rl_total', String(totalCount + 1), 3600);
    return null;
  } finally {
    lock.releaseLock();
  }
}

// =============================================================================
// Branded password reset (replaces Firebase's locked email template)
// =============================================================================

/**
 * Firebase may refuse to let this project edit its Auth email templates or action URL
 * (EMAIL_TEMPLATE_UPDATE_NOT_ALLOWED). Instead of Firebase's plain email, the relay
 * asks the Identity Toolkit API for the reset code with `returnOobLink: true` (no email
 * is sent by Firebase), then emails a branded button to our own /auth/action page.
 *
 * The reply is the same `{ ok: true }` whether or not the account exists, and never
 * carries the link or code.
 */
function handlePasswordReset(body) {
  const to = String(body.to || '').trim().toLowerCase();
  if (!STUDENT_EMAIL_RE.test(to)) {
    return jsonResponse({ ok: false, error: 'Recipient must be a ' + STUDENT_DOMAIN + ' address' });
  }

  const limited = enforceRateLimit(to);
  if (limited) {
    return jsonResponse({ ok: false, error: limited, rateLimited: true });
  }

  const minted = mintPasswordResetCode(to);
  if (minted.notFound) {
    // Same answer as a real send, so the relay cannot be used to probe accounts.
    return jsonResponse({ ok: true });
  }
  if (!minted.oobCode) {
    return jsonResponse({ ok: false, error: minted.error || 'reset_link_unavailable' });
  }

  const url = authActionBaseUrl() + '?mode=resetPassword&oobCode=' + encodeURIComponent(minted.oobCode) + '&lang=en';
  const rendered = passwordResetEmail(url);
  GmailApp.sendEmail(to, cleanHeader(rendered.subject), rendered.text, {
    htmlBody: rendered.html,
    name: SENDER_NAME,
  });
  return jsonResponse({ ok: true });
}

/** Returns `{ oobCode }`, `{ notFound: true }` or `{ error }`. Never logs the code. */
function mintPasswordResetCode(email) {
  const projectId = firebaseProjectId();
  // Project-scoped admin endpoint (the one the Firebase Admin SDK's generatePasswordResetLink
  // uses). The plain /v1/accounts:sendOobCode endpoint answers 200 but ignores returnOobLink,
  // so Firebase sends its own email and no code comes back.
  const endpoint =
    'https://identitytoolkit.googleapis.com/v1/projects/' + encodeURIComponent(projectId) + '/accounts:sendOobCode';
  const res = UrlFetchApp.fetch(endpoint, {
    method: 'post',
    contentType: 'application/json; charset=UTF-8',
    headers: {
      Authorization: 'Bearer ' + ScriptApp.getOAuthToken(),
      'X-Goog-User-Project': projectId,
    },
    payload: JSON.stringify({
      requestType: 'PASSWORD_RESET',
      email: email,
      returnOobLink: true,
      targetProjectId: projectId,
    }),
    muteHttpExceptions: true,
  });

  const code = res.getResponseCode();
  let json = {};
  try {
    json = JSON.parse(res.getContentText() || '{}');
  } catch (parseErr) {
    json = {};
  }

  if (code < 200 || code > 299) {
    const err = json.error || {};
    const message = String(err.message || '');
    const firstWord = message.split(/[\s:]/)[0];
    if (firstWord === 'EMAIL_NOT_FOUND' || firstWord === 'USER_NOT_FOUND') {
      return { notFound: true };
    }
    // Full upstream message for the script owner's log only (it names the missing
    // permission or API; failed mints carry no reset code).
    Logger.log('Password reset mint failed: HTTP ' + code + ' ' + message.slice(0, 400));
    // Callers only get a status word such as PERMISSION_DENIED, never the upstream body.
    const tag = /^[A-Z_]+$/.test(firstWord) ? firstWord : String(err.status || '').replace(/[^A-Z_]/g, '');
    return { error: 'reset_upstream_' + code + (tag ? '_' + tag : '') };
  }

  let oobCode = String(json.oobCode || '');
  if (!oobCode && json.oobLink) {
    const match = /[?&]oobCode=([^&#]+)/.exec(String(json.oobLink));
    oobCode = match ? decodeURIComponent(match[1]) : '';
  }
  if (!/^[A-Za-z0-9_-]{10,400}$/.test(oobCode)) {
    // Field names only (never values). With email enumeration protection on, Firebase
    // answers an unknown address with 200 and no code, which looks like this.
    Logger.log(
      'Password reset mint returned no usable code (HTTP ' + code + ', response fields: ' +
        (Object.keys(json).join(', ') || 'none') + ')'
    );
    return { error: 'reset_link_unavailable', accepted: true };
  }
  return { oobCode: oobCode };
}

function firebaseProjectId() {
  const value = PropertiesService.getScriptProperties().getProperty('FIREBASE_PROJECT_ID');
  const id = value ? String(value).trim().toLowerCase() : 'hold-high-the-shop';
  return /^[a-z0-9-]{4,40}$/.test(id) ? id : 'hold-high-the-shop';
}

/** The project's own Firebase Hosting /auth/action page (same pin as safeVerifyUrl). */
function authActionBaseUrl() {
  return 'https://' + firebaseProjectId() + '.web.app/auth/action';
}

function passwordResetEmail(url) {
  return {
    subject: 'Reset your password — Hold High The Shop',
    html: brandedHtml({
      preheader: 'Tap Reset My Password to choose a new Hold High The Shop password.',
      kicker: 'PASSWORD RESET',
      title: 'Choose a new password',
      greeting: 'Kumusta, UCian!',
      paragraphs: [
        'We received a request to reset the password for your Hold High The Shop student account. Tap the green button below to choose a new one.',
        "If you didn't ask to reset your password, you can safely ignore this email. Your current password keeps working.",
      ],
      actionUrl: url,
      actionLabel: 'Reset My Password',
      actionCaption: 'Expires in 1 hour • One-time reset link',
      accent: 'green',
    }),
    text:
      'Kumusta, UCian!\n\nReset your Hold High The Shop password by opening this link:\n' +
      url +
      "\n\nThis single-use link expires in 1 hour. If you didn't ask for it, ignore this email.",
  };
}

// =============================================================================
// Gemini moderation proxy — keeps the API key off every client
// =============================================================================

function handleModerate(body) {
  const apiKey = PropertiesService.getScriptProperties().getProperty('GEMINI_API_KEY');
  if (!apiKey) {
    return jsonResponse({ ok: false, error: 'moderation_not_configured' });
  }

  const payload = body.payload;
  if (!payload || typeof payload !== 'object') {
    return jsonResponse({ ok: false, error: 'Missing moderation payload' });
  }
  const serialized = JSON.stringify(payload);
  if (serialized.length > MAX_MODERATION_BYTES) {
    return jsonResponse({ ok: false, error: 'Moderation payload too large' });
  }

  const limited = enforceModerationRateLimit();
  if (limited) {
    return jsonResponse({ ok: false, error: limited, rateLimited: true });
  }

  const res = UrlFetchApp.fetch(GEMINI_ENDPOINT, {
    method: 'post',
    contentType: 'application/json; charset=UTF-8',
    headers: { 'x-goog-api-key': apiKey },
    payload: serialized,
    muteHttpExceptions: true,
  });

  const code = res.getResponseCode();
  if (code < 200 || code > 299) {
    // Never echo the upstream body: it can repeat request details back to the caller.
    return jsonResponse({ ok: false, error: 'moderation_upstream_' + code });
  }
  return ContentService.createTextOutput(res.getContentText()).setMimeType(
    ContentService.MimeType.JSON
  );
}

function enforceModerationRateLimit() {
  const cache = CacheService.getScriptCache();
  const count = Number(cache.get('rl_moderate') || 0);
  if (count >= MAX_TOTAL_PER_HOUR) {
    return 'Moderation hourly limit reached';
  }
  cache.put('rl_moderate', String(count + 1), 3600);
  return null;
}

// =============================================================================
// Fixed campus notice templates (the ONLY content this relay can send)
// =============================================================================

const TEMPLATES = {
  verifyLink: function (f) {
    const first = firstName(f.studentName);
    const url = safeVerifyUrl(f.verificationUrl);
    return {
      subject: 'Verify your UC email — Hold High The Shop',
      html: brandedHtml({
        preheader: 'Tap Verify My UC Email to activate your Hold High The Shop student account.',
        kicker: 'VERIFY YOUR UC EMAIL',
        title: 'Confirm your student account',
        greeting: 'Kumusta, ' + first + '!',
        paragraphs: [
          'Welcome to Hold High The Shop, the University of the Cordilleras campus marketplace! Tap the green button below to verify your official UC student email and unlock buying, selling, lending, and swapping on campus.',
          "If you didn't create a Hold High The Shop account, you can safely ignore this email.",
        ],
        actionUrl: url,
        actionLabel: 'Verify My UC Email',
        actionCaption: 'Expires in 24 hours • One-time verification link',
        accent: 'green',
      }),
      text:
        'Kumusta, ' +
        first +
        '!\n\nVerify your University of the Cordilleras student account for Hold High The Shop by opening this link:\n' +
        url +
        '\n\nThis single-use link expires in 24 hours.',
    };
  },

  verifyCode: function (f) {
    const first = firstName(f.studentName);
    const code = String(f.code || '').replace(/\D/g, '').slice(0, 6);
    return {
      subject: code + ' is your Hold High The Shop verification code',
      html: brandedHtml({
        preheader: 'Your UC verification code is ' + code + ' (valid for 15 minutes).',
        kicker: 'VERIFY YOUR UC EMAIL',
        title: 'Confirm your student account',
        greeting: 'Kumusta, ' + first + '!',
        paragraphs: [
          'Enter the 6-digit verification code below in the Hold High The Shop app to activate your verified University of the Cordilleras student profile.',
          'For your security, never share this code with anyone. Campus moderators will never ask for your verification code.',
        ],
        code: code,
        codeCaption: 'Expires in 15 minutes • One-time use',
        accent: 'green',
      }),
      text:
        'Kumusta, ' +
        first +
        '!\n\nYour Hold High The Shop verification code is: ' +
        code +
        '\n\nEnter this 6-digit code in the app within 15 minutes to activate your verified UC student account.',
    };
  },

  listingRemoved: function (f) {
    const first = firstName(f.studentName);
    const title = cleanField(f.listingTitle);
    return {
      subject: 'Moderation Notice: your campus listing was removed',
      html: brandedHtml({
        preheader: 'Your listing was removed by UC Campus Moderators.',
        kicker: 'MODERATION ACTION',
        title: 'Your campus listing was removed',
        greeting: 'Hi ' + first + ',',
        paragraphs: [
          'Our campus moderation team reviewed your listing "' +
            title +
            '" and removed it from Hold High The Shop because it did not comply with UC Campus Marketplace Guidelines.',
          'Please review our prohibited-item and listing accuracy standards before posting new items.',
        ],
        calloutLabel: 'MODERATOR REASON',
        calloutValue: cleanField(f.reason),
        accent: 'danger',
      }),
      text:
        'Hi ' +
        first +
        ',\n\nYour listing "' +
        title +
        '" was removed by UC Campus Moderators.\nReason: ' +
        cleanField(f.reason),
    };
  },

  officialWarning: function (f) {
    const first = firstName(f.studentName);
    const count = String(f.warningCount || '1').replace(/\D/g, '').slice(0, 3) || '1';
    return {
      subject: 'Official Campus Marketplace Warning — Hold High The Shop',
      html: brandedHtml({
        preheader: 'Official notice from Hold High The Shop campus moderators.',
        kicker: 'OFFICIAL WARNING (#' + count + ')',
        title: 'Please review UC Marketplace Guidelines',
        greeting: 'Hi ' + first + ',',
        paragraphs: [
          'A campus moderator has issued an official warning on your Hold High The Shop student account.',
          'Repeated violations may result in temporary or permanent suspension from the campus marketplace.',
        ],
        calloutLabel: 'MODERATOR NOTE',
        calloutValue: cleanField(f.warningMessage),
        accent: 'amber',
      }),
      text:
        'Hi ' +
        first +
        ',\n\nOfficial Campus Warning (#' +
        count +
        '):\n' +
        cleanField(f.warningMessage),
    };
  },

  accountSuspended: function (f) {
    const first = firstName(f.studentName);
    return {
      subject: 'Account Suspended — Hold High The Shop (UC)',
      html: brandedHtml({
        preheader: 'Your Hold High The Shop account has been suspended by campus moderators.',
        kicker: 'ACCOUNT SUSPENDED',
        title: 'Your marketplace access is suspended',
        greeting: 'Hi ' + first + ',',
        paragraphs: [
          'Your Hold High The Shop student account has been suspended following a campus moderation review.',
          'If you believe this action was taken in error, you may contact UC Student Support from your university email.',
        ],
        calloutLabel: 'SUSPENSION REASON',
        calloutValue: cleanField(f.reason),
        accent: 'danger',
      }),
      text:
        'Hi ' +
        first +
        ',\n\nYour Hold High The Shop account has been suspended.\nReason: ' +
        cleanField(f.reason),
    };
  },

  accountReinstated: function (f) {
    const first = firstName(f.studentName);
    return {
      subject: 'Account Reinstated — Hold High The Shop (UC)',
      html: brandedHtml({
        preheader: 'Your Hold High The Shop UC student account is active again.',
        kicker: 'ACCOUNT REINSTATED',
        title: 'Welcome back to Campus Market',
        greeting: 'Kumusta, ' + first + '!',
        paragraphs: [
          'Your Hold High The Shop student account has been reinstated by campus moderators. You can now sign in and buy, sell, lend, or swap on Campus Market again.',
        ],
        accent: 'green',
      }),
      text:
        'Kumusta, ' +
        first +
        '!\n\nYour Hold High The Shop student account has been reinstated and is active again.',
    };
  },
};

/**
 * The verification link is the one URL this relay emits. It is pinned to the
 * project's own Firebase Hosting /auth/action path so a caller cannot turn the
 * verification email into a link to anywhere else.
 */
function safeVerifyUrl(raw) {
  const url = String(raw || '').trim();
  const allowed = /^https:\/\/[a-z0-9-]+(\.[a-z0-9-]+)*\.(web\.app|firebaseapp\.com)\/auth\/action\?[A-Za-z0-9=&_.%-]{0,300}$/;
  if (allowed.test(url)) return url;
  Logger.log('Rejected verification URL: ' + url);
  return 'https://hold-high-the-shop.web.app/auth/action';
}

// =============================================================================
// Branded HTML layout — Outlook / Microsoft 365 safe tables
// =============================================================================

function brandedHtml(o) {
  const palettes = {
    green: { bg: '#E4EFEA', border: '#07683B', text: '#07683B' },
    amber: { bg: '#FFF6E3', border: '#B7791F', text: '#8A5A00' },
    danger: { bg: '#FDECEA', border: '#C62828', text: '#991B1B' },
  };
  const p = palettes[o.accent] || palettes.green;
  const sans = "'Segoe UI',Helvetica,Arial,sans-serif";
  const mono = "'Consolas','Courier New',monospace";

  const paragraphs = (o.paragraphs || [])
    .map(function (text) {
      return (
        '<p style="margin:0 0 14px 0;font-family:' +
        sans +
        ';font-size:15px;line-height:24px;color:#2C352E;">' +
        escapeHtml(text) +
        '</p>'
      );
    })
    .join('');

  let actionHtml = '';
  if (o.actionUrl && o.actionLabel) {
    const url = escapeHtml(o.actionUrl);
    actionHtml =
      '<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="margin:24px 0 18px 0;">' +
      '<tr><td align="center" style="background-color:#E4EFEA;border:1px solid #C7DED3;border-radius:16px;padding:24px 20px;">' +
      '<table role="presentation" cellspacing="0" cellpadding="0" border="0" style="margin:0 auto;"><tr>' +
      '<td align="center" bgcolor="#07683B" style="border-radius:12px;">' +
      '<a href="' +
      url +
      '" target="_blank" rel="noopener noreferrer" style="display:inline-block;padding:15px 30px;font-family:' +
      sans +
      ';font-size:15px;font-weight:700;color:#FFFFFF;text-decoration:none;border-radius:12px;background-color:#07683B;border:1px solid #07683B;">' +
      escapeHtml(o.actionLabel) +
      '</a></td></tr></table>' +
      '<div style="font-family:' +
      sans +
      ';font-size:12px;color:#4B5950;margin-top:12px;">' +
      escapeHtml(o.actionCaption || '') +
      '</div></td></tr></table>' +
      '<p style="margin:0 0 6px 0;font-family:' +
      sans +
      ';font-size:12px;line-height:18px;color:#5F6B62;">Button not opening? Copy and paste this secure link into your browser:</p>' +
      '<p style="margin:0 0 14px 0;font-family:' +
      mono +
      ';font-size:11px;line-height:17px;color:#07683B;word-break:break-all;">' +
      '<a href="' +
      url +
      '" target="_blank" rel="noopener noreferrer" style="color:#07683B;text-decoration:underline;">' +
      url +
      '</a></p>';
  }

  let codeHtml = '';
  if (o.code) {
    codeHtml =
      '<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="margin:22px 0;">' +
      '<tr><td align="center" style="background-color:#E4EFEA;border:2px dashed #07683B;border-radius:16px;padding:22px 18px;">' +
      '<div style="font-family:' +
      sans +
      ';font-size:11px;font-weight:700;letter-spacing:1.4px;text-transform:uppercase;color:#07683B;margin-bottom:8px;">YOUR 6-DIGIT VERIFICATION CODE</div>' +
      '<div style="font-family:' +
      mono +
      ';font-size:34px;font-weight:700;letter-spacing:8px;color:#07683B;line-height:40px;">' +
      escapeHtml(o.code) +
      '</div>' +
      '<div style="font-family:' +
      sans +
      ';font-size:12px;color:#4B5950;margin-top:8px;">' +
      escapeHtml(o.codeCaption || '') +
      '</div></td></tr></table>';
  }

  let calloutHtml = '';
  if (o.calloutLabel && o.calloutValue) {
    calloutHtml =
      '<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="margin:20px 0;">' +
      '<tr><td style="background-color:' +
      p.bg +
      ';border-left:4px solid ' +
      p.border +
      ';border-radius:12px;padding:16px 18px;">' +
      '<div style="font-family:' +
      sans +
      ';font-size:11px;font-weight:700;letter-spacing:1px;text-transform:uppercase;color:' +
      p.text +
      ';margin-bottom:4px;">' +
      escapeHtml(o.calloutLabel) +
      '</div>' +
      '<div style="font-family:' +
      sans +
      ';font-size:14px;line-height:21px;font-weight:600;color:#1A1A1A;">' +
      escapeHtml(o.calloutValue) +
      '</div></td></tr></table>';
  }

  return (
    '<!DOCTYPE html><html lang="en"><head><meta charset="UTF-8" />' +
    '<meta name="viewport" content="width=device-width, initial-scale=1.0" />' +
    '<title>' +
    escapeHtml(o.title) +
    '</title></head>' +
    '<body style="margin:0;padding:0;background-color:#F9F6E7;font-family:' +
    sans +
    ';-webkit-font-smoothing:antialiased;">' +
    '<div style="display:none;max-height:0;overflow:hidden;opacity:0;color:transparent;">' +
    escapeHtml(o.preheader || '') +
    '</div>' +
    '<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="background-color:#F9F6E7;padding:32px 16px;"><tr><td align="center">' +
    '<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0" style="max-width:560px;background-color:#FFFFFF;border:1px solid #E5E0CE;border-radius:20px;overflow:hidden;">' +
    '<tr><td style="background-color:#07683B;padding:24px 28px;">' +
    '<table role="presentation" width="100%" cellspacing="0" cellpadding="0" border="0"><tr>' +
    '<td width="44" valign="middle"><div style="width:40px;height:40px;line-height:40px;text-align:center;background-color:rgba(255,255,255,0.16);border-radius:12px;font-family:' +
    sans +
    ';font-size:14px;font-weight:700;color:#FFFFFF;">UC</div></td>' +
    '<td valign="middle" style="padding-left:12px;">' +
    '<div style="font-family:' +
    sans +
    ';font-size:17px;font-weight:700;color:#FFFFFF;line-height:22px;">Hold High The Shop</div>' +
    '<div style="font-family:' +
    sans +
    ';font-size:11px;color:#C9DCD1;letter-spacing:0.4px;">University of the Cordilleras • Campus Marketplace</div>' +
    '</td></tr></table></td></tr>' +
    '<tr><td style="padding:30px 28px 24px 28px;">' +
    '<div style="display:inline-block;padding:4px 10px;border-radius:999px;background-color:' +
    p.bg +
    ';color:' +
    p.text +
    ';font-family:' +
    sans +
    ';font-size:11px;font-weight:700;letter-spacing:0.9px;text-transform:uppercase;margin-bottom:12px;">' +
    escapeHtml(o.kicker) +
    '</div>' +
    '<h1 style="margin:0 0 14px 0;font-family:' +
    sans +
    ';font-size:22px;line-height:28px;font-weight:700;color:#141A16;">' +
    escapeHtml(o.title) +
    '</h1>' +
    '<p style="margin:0 0 14px 0;font-family:' +
    sans +
    ';font-size:15px;font-weight:600;color:#141A16;">' +
    escapeHtml(o.greeting) +
    '</p>' +
    paragraphs +
    actionHtml +
    codeHtml +
    calloutHtml +
    '</td></tr>' +
    '<tr><td style="background-color:#FAF8EE;border-top:1px solid #ECE7D5;padding:18px 28px;">' +
    '<p style="margin:0 0 4px 0;font-family:' +
    sans +
    ';font-size:12px;line-height:18px;color:#5F6B62;">This message was sent to your verified ' +
    STUDENT_DOMAIN +
    ' Microsoft Outlook account.</p>' +
    '<p style="margin:0;font-family:' +
    sans +
    ';font-size:11px;color:#8A8575;">Hold High The Shop • Gov. Pack Rd., Baguio City • Pass it on. Make campus greener.</p>' +
    '</td></tr></table></td></tr></table></body></html>'
  );
}

// =============================================================================
// Helpers
// =============================================================================

function sharedSecret() {
  const value = PropertiesService.getScriptProperties().getProperty('RELAY_SHARED_SECRET');
  return value ? String(value).trim() : '';
}

/** Length-independent comparison so the secret cannot be probed byte by byte. */
function constantTimeEquals(a, b) {
  const left = String(a);
  const right = String(b);
  let diff = left.length ^ right.length;
  const max = Math.max(left.length, right.length);
  for (let i = 0; i < max; i++) {
    diff |= (left.charCodeAt(i) || 0) ^ (right.charCodeAt(i) || 0);
  }
  return diff === 0;
}

function escapeHtml(raw) {
  return String(raw === null || raw === undefined ? '' : raw)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function jsonResponse(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(
    ContentService.MimeType.JSON
  );
}

/**
 * Optional 1-click authorization helper inside the Apps Script editor:
 * Select `testRelay` in the top toolbar and click "Run" to trigger the Gmail permission prompt.
 */
function testRelay() {
  Logger.log('Remaining daily quota: ' + MailApp.getRemainingDailyQuota());
  Logger.log('Shared secret configured: ' + Boolean(sharedSecret()));
  Logger.log('Templates: ' + Object.keys(TEMPLATES).join(', ') + ', passwordReset');
  Logger.log('Firebase project: ' + firebaseProjectId());
  GmailApp.getAliases();
}

/**
 * Checks the branded password-reset setup WITHOUT sending any email: asks Firebase
 * for a reset code for an address that should not exist. "Ready" means the scope,
 * project permissions and API all work. The real code is never logged.
 */
function testPasswordResetSetup() {
  const probe = 'relay.setup.check' + STUDENT_DOMAIN;
  const result = mintPasswordResetCode(probe);
  if (result.notFound || result.oobCode || result.accepted) {
    Logger.log('Password reset relay: PERMISSIONS OK (Firebase project ' + firebaseProjectId() + ' accepted the request).');
    Logger.log('The probe address has no account, so no code is expected here. Next: set the script property');
    Logger.log('TEST_RESET_EMAIL to your own UC email and run testPasswordResetForMe (it sends no email).');
  } else {
    Logger.log('Password reset relay: NOT READY -> ' + result.error);
    Logger.log('Check: appsscript.json has the cloud-platform scope, you re-ran testRelay to');
    Logger.log('re-authorize, and this Google account is an Owner of the Firebase project or has');
    Logger.log('the Service Usage Consumer + Firebase Authentication Admin roles (allow a few');
    Logger.log('minutes after granting). The line above has the full reason from Google.');
  }
}

/**
 * End-to-end check with a REAL account, still WITHOUT sending email: set the script
 * property TEST_RESET_EMAIL to a UC address that has a Hold High The Shop account, then
 * Run. Only "code received: yes/no" is logged, never the code itself.
 */
function testPasswordResetForMe() {
  const email = String(PropertiesService.getScriptProperties().getProperty('TEST_RESET_EMAIL') || '')
    .trim()
    .toLowerCase();
  if (!STUDENT_EMAIL_RE.test(email)) {
    Logger.log('Set the script property TEST_RESET_EMAIL to your own ' + STUDENT_DOMAIN + ' address first.');
    return;
  }
  const result = mintPasswordResetCode(email);
  if (result.oobCode) {
    Logger.log('Password reset relay: READY. Firebase issued a reset code for ' + email + ' (code received: yes).');
    Logger.log('Deploy -> Manage deployments -> New version, then try Forgot password in the app.');
  } else if (result.notFound || result.accepted) {
    Logger.log('Firebase returned no code for ' + email + '. Check that this exact email has an account in');
    Logger.log('Firebase Console -> Authentication -> Users. If it does, this Google account is probably');
    Logger.log('missing the Firebase Authentication Admin role (allow a few minutes after granting).');
  } else {
    Logger.log('Password reset relay: NOT READY -> ' + result.error + ' (see the line above for the full reason).');
  }
}
