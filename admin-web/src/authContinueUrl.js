/**
 * `continueUrl` handling for the branded /auth/action page.
 *
 * Lives in its own module so it can be unit tested directly (see
 * test/continue-url.test.js) rather than pulled out of the React component.
 *
 * This value arrives in the query string, so it is attacker-controlled, and the
 * page that renders it is served from the project's own verified hosting domain
 * and shown mid-verification — a high-trust place to put a link. It was once
 * accepted as "any https URL", which made the page an open redirect: a student
 * could be sent a genuine-looking verification link whose continue button
 * carried them to a credential-harvesting clone.
 */

/** True for the app's own custom scheme or this project's hosting domains. */
export function isAllowedContinueHost(hostname) {
  const host = String(hostname || '').toLowerCase()
  if (!host) return false
  if (typeof window !== 'undefined' && host === window.location.hostname.toLowerCase()) {
    return true
  }
  // Firebase Hosting sites for this project: <project>.web.app / <project>.firebaseapp.com
  return /^[a-z0-9-]+\.(web\.app|firebaseapp\.com)$/.test(host)
}

/**
 * Returns a safe destination for the post-verification continue button, or null
 * when the supplied value is missing, malformed, or points off this app.
 */
export function getSafeContinueUrl(raw) {
  if (!raw) return null
  try {
    const parsed = new URL(raw)
    if (parsed.protocol === 'holdhightheshop:') {
      return parsed.toString()
    }
    if (parsed.protocol === 'https:' && isAllowedContinueHost(parsed.hostname)) {
      return parsed.toString()
    }
  } catch {
    // Ignore malformed continueUrl values.
  }
  return null
}
