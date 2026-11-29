#!/usr/bin/env node
/**
 * Upload the APK to Firebase App Distribution so teammates get it in Firebase App Tester.
 *
 * From the repository root, after Android Studio -> Build -> Build APK(s):
 *   node scripts/distribute-apk.mjs "What changed in this build"
 *
 * Works on Windows PowerShell, macOS and Linux. Needs Node.js and a one-time
 * `npx firebase-tools login` (see docs/FIREBASE_SETUP.md, Step 10).
 *
 * Options:
 *   --apk <path>              APK to upload (default app/build/outputs/apk/debug/app-debug.apk)
 *   --groups <aliases>        tester groups, comma-separated (default: team)
 *   --testers-file <path>     extra tester emails (default firebase/app-distribution-testers.txt if present)
 *   --google-services <path>  where to read the Firebase app id (default app/google-services.json)
 *   --dry-run                 print the command instead of running it
 */
import { spawnSync, execSync } from 'node:child_process'
import { existsSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const PACKAGE_NAME = 'com.nevergrowold.holdhightheshop'
const root = resolve(dirname(fileURLToPath(import.meta.url)), '..')

function parseArgs(argv) {
  const opts = { notes: '', apk: 'app/build/outputs/apk/debug/app-debug.apk', groups: 'team', dryRun: false }
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]
    if (a === '--dry-run') opts.dryRun = true
    else if (a === '--apk') opts.apk = argv[++i]
    else if (a === '--groups') opts.groups = argv[++i]
    else if (a === '--testers-file') opts.testersFile = argv[++i]
    else if (a === '--google-services') opts.googleServices = argv[++i]
    else if (!a.startsWith('--')) opts.notes = opts.notes ? `${opts.notes} ${a}` : a
    else throw new Error(`Unknown option ${a}`)
  }
  return opts
}

/** Reads the Android app id (1:123:android:abc) and project id from google-services.json. */
export function readFirebaseApp(json) {
  const config = JSON.parse(json)
  const client = (config.client || []).find(
    (c) => c?.client_info?.android_client_info?.package_name === PACKAGE_NAME,
  )
  const appId = client?.client_info?.mobilesdk_app_id
  const projectId = config?.project_info?.project_id
  if (!appId || !projectId) throw new Error(`No Android app for ${PACKAGE_NAME} in google-services.json`)
  return { appId, projectId }
}

function defaultNotes() {
  try {
    const log = execSync('git log -5 --pretty=format:"- %s"', { cwd: root, encoding: 'utf8' }).trim()
    return `Latest changes:\n${log}`
  } catch {
    return 'New Hold High The Shop test build.'
  }
}

function main() {
  const opts = parseArgs(process.argv.slice(2))
  const gsPath = resolve(root, opts.googleServices || 'app/google-services.json')
  if (!existsSync(gsPath)) throw new Error(`Missing ${gsPath}. It comes from Firebase Console -> Project settings.`)
  const { appId, projectId } = readFirebaseApp(readFileSync(gsPath, 'utf8'))

  const apk = opts.apk
  if (!opts.dryRun && !existsSync(resolve(root, apk))) {
    throw new Error(`No APK at ${apk}. Build it first: Android Studio -> Build -> Build APK(s).`)
  }

  // Notes go through a file so quotes and spaces survive every shell, Windows included.
  const notesFile = join(mkdtempSync(join(tmpdir(), 'hhts-notes-')), 'release-notes.txt')
  writeFileSync(notesFile, opts.notes || defaultNotes())

  const args = [
    'firebase-tools@13', 'appdistribution:distribute', apk,
    '--app', appId, '--project', projectId,
    '--release-notes-file', notesFile,
  ]
  if (opts.groups) args.push('--groups', opts.groups)
  const testersFile = opts.testersFile || (existsSync(resolve(root, 'firebase/app-distribution-testers.txt'))
    ? 'firebase/app-distribution-testers.txt' : '')
  if (testersFile) args.push('--testers-file', testersFile)

  if (opts.dryRun) {
    console.log(['npx', ...args].map((a) => (/\s/.test(a) ? `"${a}"` : a)).join(' '))
    return
  }
  const isWindows = process.platform === 'win32'
  const quoted = isWindows ? args.map((a) => (/\s/.test(a) ? `"${a}"` : a)) : args
  const result = spawnSync(isWindows ? 'npx.cmd' : 'npx', quoted, { cwd: root, stdio: 'inherit', shell: isWindows })
  process.exit(result.status ?? 1)
}

// Run only when executed directly (works with Windows paths such as "C:\\Users\\MY PC\\...").
if (process.argv[1] && import.meta.url === pathToFileURL(resolve(process.argv[1])).href) {
  try {
    main()
  } catch (err) {
    console.error(`distribute-apk: ${err.message}`)
    process.exit(1)
  }
}
