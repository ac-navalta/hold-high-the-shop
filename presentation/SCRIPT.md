# Hold High The Shop: pitch script

CC17 Mobile Application Development and Design, final showcase.
Team of 5, hard limit 10 minutes, then Q&A. Speakers are placeholders (Speaker 1 to 5). Put your names in before you rehearse.

We present from the Slides deck. Every slide's speaker notes hold its full lines, so presenter view shows each speaker what to say. The rubric gives 0 for Confidence if anyone reads from a kodigo, so use the notes to rehearse, not on the day. On stage, each speaker works from the **cue line** (the bold first line of each part) and the slide.

## The flow

**Hook, problem, solution, SDG, features, live demo, close.** One idea per slide, few words on screen, and the story carried by the speaker.

| Time | Part | Speaker | Slides |
|---|---|---|---|
| 0:00 – 0:40 | Hook | Speaker 1 | Mika needs a laptop hub |
| 0:40 – 1:45 | Problem | Speaker 1 | Group chats; then "They need them for a term." |
| 1:45 – 2:45 | Solution: the app | Speaker 2 | Hold High The Shop; Four ways to pass it on |
| 2:45 – 3:25 | SDG 12 | Speaker 3 | 12 |
| 3:25 – 5:25 | Features: the four headliners | Speaker 3 | One slide each, 30 seconds each |
| 5:25 – 9:00 | Live demo: Paolo lends Mika his hub | Speaker 2 narrates; Speaker 4 drives Paolo, Speaker 5 drives Mika | Demo slide, then the two emulators |
| 9:00 – 9:40 | Close | Speaker 1 | Pass it on. |
| 9:40 – 10:00 | Buffer | | |

## Rubric map

| Rubric line | Where we earn it |
|---|---|
| Introduction (hook and why we built it) | The hook: Mika's thesis defense and Paolo's drawer. |
| Confidence | Each speaker owns one part and hands off by name. The demo is a story the drivers can tell from memory. |
| Graphical presentation | A minimal deck with the app on screen as the hero, then the real app on two emulators. |
| SDG feature proposals | SDG 12, target 12.5, tied to lending, selling, swapping and giving. |
| Q&A | Prepared answers below, and in the deck's backup slides. |
| Error handling | Feature slides show a Gmail sign-in refused and a vape listing stopped. In the demo, a wrong handover code is refused live. |

---

## Hook (Speaker 1, 0:00 – 0:40)

Start on the first slide before anyone says hello. Three clicks reveal the rest.

**"Meet Mika."** She's a CITCS student, and next week she defends her thesis. To plug her laptop into the projector, she needs a USB-C hub. For one afternoon.

*[click]* Two buildings away, there's Paolo. *[click]* He has one. It's been sitting in his drawer since his own defense.

*[click]* They're two buildings apart. And today, they will never find each other.

## Problem (Speaker 1, 0:40 – 1:45)

**"Mika's not alone."** Students already try to do this. They post in Facebook groups and block chats. But those were never built for it.

- Anyone can join, so you can't tell a classmate from a stranger.
- You can only buy. There's no way to borrow something for a week.
- And deals fall apart. No set place, no-shows, and no record of who handed what to whom.

So students buy things they need once, while perfectly good things sit in drawers.

*[next slide, pause]* And that's what we noticed. The uniform, the lab gown, the calculator, the hub. **Students don't need to own these things. They need them for a term.**

> Hand off: "[Speaker 2] will show you what we built."

## Solution: the app (Speaker 2, 1:45 – 2:45)

**"So we built Hold High The Shop."** The trusted marketplace for UC students. It's a native Android app, and it's only for us: verified UC students, trading with each other, on campus. This is Mika's home screen. Everything on it was posted by another UC student.

*[next slide]* There are four ways to pass something on. **Sell** it at your price. **Lend** it by the day, and get it back. **Swap** it, item for item, with no cash. Or **give** it away for free.

Lending is the one group chats can't do, and it's the one that matters most.

> Hand off: "[Speaker 3] on why this matters."

## SDG 12 (Speaker 3, 2:45 – 3:25)

**"That's why our goal is SDG 12."** Responsible consumption and production. Target 12.5 asks us to substantially reduce waste through prevention, reduction, recycling and reuse.

On our app, every loan is a purchase that never happened. That's prevention. Every sale and swap keeps something in use. That's reuse. And every free listing passes something on instead of throwing it out.

As it grows, we measure it from every confirmed handover: items kept in use, purchases avoided, and pesos students saved.

## Features: the four headliners (Speaker 3, 3:25 – 5:25)

Thirty seconds each. One sentence for what it is, one for why it matters.

1. **"First: only UC students."** You sign up with your UC student email and verify it. Try a Gmail address and you're refused, at sign-up and at sign-in. Strangers simply can't get in.
2. **"Second: borrowing."** A lender sets a price per day and a maximum number of days. The borrower picks how long and sees the full fee before asking: three days is 120 pesos. Once the loan starts, a live countdown and reminders bring it back on time.
3. **"Third: safety, before anything is posted."** Try to list a vape, and it's stopped right there, with the campus rule it breaks. Photos are checked too. If three students report a listing, it's pulled until a moderator reviews it in our web portal.
4. **"And fourth: every exchange is confirmed."** When the lender accepts, the borrower's phone shows a one-time code. They meet on campus and the lender types it in. A wrong code is refused; the right one starts the loan, so there's a record it changed hands. Then both rate each other.

> Hand off: "Now let's see it for real, with Mika and Paolo."

## Live demo: Paolo lends Mika his hub (5:25 – 9:00)

Speaker 2 tells the story. Speaker 4 drives **Paolo** on the left emulator; Speaker 5 drives **Mika** on the right. Drivers say what they tap, in a sentence, as they tap it. Leave the demo slide up for the first sentence, then switch to the emulators (Alt + Tab).

**Speaker 2: "Here's Mika and Paolo, for real."** Left screen is Paolo, right screen is Mika. Two phones, two real UC accounts.

### Paolo posts it (about 1 minute)

- **Speaker 4:** Paolo taps Post. Photo of the hub; title "USB-C 7-in-1 Laptop Hub (HDMI + Ethernet)"; **Lend**, ₱40 a day, up to 7 days; college CITCS; meet at the UC Student Lounge. Post. "It's live on the Campus Market."

### Mika borrows it (about 1 minute 30)

- **Speaker 5:** Mika filters CITCS and searches "hub". There it is. She messages Paolo first: "hi! pwede ko hiramin for my defense?"
- **Speaker 4:** Paolo replies straight from the notification, without opening the app: "sure!"
- **Speaker 5:** Mika picks 3 days, sees ₱120, and taps **Borrow for ₱120**.
- **Speaker 4:** Paolo accepts. *(Speaker 5 shows Mika's handover code.)*
- **Speaker 5:** Mika has class near the library, so she proposes **UC Main Library** in the chat. Paolo confirms, and the meetup reminders move with it.

### They meet up (about 1 minute)

- **Speaker 4:** At the meetup, Paolo types a wrong code first. Refused: "That code doesn't match." Then Mika's real code. The loan starts.
- **Speaker 5:** Mika's Home now shows the countdown. After her defense, she taps **I've returned it**.
- **Speaker 4:** Paolo taps **Confirm returned** and keeps it listed. They rate each other five stars.

**Speaker 2:** "Mika didn't buy a hub she'd use once. Paolo earned 120 pesos from his drawer. And one less hub was bought."

**If you're ahead of time** (past the handover before 8:15): Speaker 4 tries to post "Disposable Vape 5000 Puffs" to show the safety block live.

**If something fails live:** don't fix it on stage. Switch to the deck's backup slides after the close ("The same story, frame by frame") and Speaker 2 keeps narrating from the same point. Then jump back to the close.

## Close (Speaker 1, 9:00 – 9:40)

**"Next term, Mika will be the one lending."** That's how this grows: one student, one item, one term at a time. First at UC, then at any campus with a student email.

*[click]* **Pass it on.**

*[click]* Thank you. We're ready for your questions.

## Handoffs (always say the next person's name)

- Speaker 1 to Speaker 2: "[Speaker 2] will show you what we built."
- Speaker 2 to Speaker 3: "[Speaker 3] on why this matters."
- Speaker 3 to the demo: "Now let's see it for real, with Mika and Paolo."
- Speaker 2 to Speaker 1: after "one less hub was bought", Speaker 1 steps in with the close.

## Q&A prep

Answer in one or two sentences, then stop. Topic owners: Speaker 2 for product and market, Speaker 3 for safety and design, Speaker 5 for technical, Speaker 4 for how the demo works, Speaker 1 for the vision. The deck's backup slides hold these answers too.

**Product and market**

- **Why would students use this instead of Facebook Marketplace?** Verification, lending, campus meetup spots, handover codes and moderation tied to school rules. Facebook has none of those for a campus.
- **How will you get students to use it?** Start where the need is sharpest: the start of term, when everyone needs uniforms, gowns and tools, and graduation, when everyone has things to pass on. Begin with one college, CITCS, then grow.
- **How big is the market?** UC alone has well over ten thousand students, and Baguio has more than twenty colleges and universities. Don't give a precise number.
- **How would it sustain itself?** (Only if asked; it's not in the pitch.) It's free for students. Our focus is adoption and impact first; a campus partnership is the natural way to sustain it.
- **Did you test it with real users?** It's a working prototype tested by our team with real UC accounts. Measuring real reuse is the next step. Don't quote numbers we didn't measure.

**Trust and safety**

- **How do you know someone is a UC student?** Their email has to end in `@students.uc-bcf.edu.ph`, and they have to click the verification link sent to that inbox. Until then, the market stays locked.
- **How are prohibited items stopped?** A rule filter checks the text instantly, even offline, and a Gemini Flash-Lite check reviews the text and the photos. If that check can't run, the listing is flagged for an admin, never approved silently.
- **What if a borrowed item isn't returned?** Reminders before it's due, a "report a problem" option, and the rating stays on both profiles. A low reliability score warns future lenders.
- **Why a 4-digit code?** It proves both students met and the item changed hands. Only the receiver sees it, and it's generated randomly (SecureRandom).
- **How do payments work?** In person at the meetup. We don't hold money, which keeps it simple and keeps students' payment details out of the app.
- **What does an admin see?** A web portal: reported listings with photos, the AI safety log, approve or remove (which notifies both sides), campus announcements, and an audit trail.

**Technical** (expect at least one; this is a mobile development class)

- **What did you build it with?** Native Android in Kotlin, Android 7 (API 24) and up, with Firebase Auth and Firestore.
- **Which Android components did you use?** Activities for each screen; a bound Service for the live countdown; Broadcast Receivers for deal alerts with inline reply, network changes and rescheduling after reboot; WorkManager for background sync; AlarmManager for reminders; Room for the offline cache; notifications with direct reply.
- **How do you handle errors?** Messages that name the fix ("Enter all 4 digits"), an offline banner with automatic resync, server-side Firestore rules as the last line of defence, and 62 unit tests plus Firestore rules tests, all passing.
- **Is the Gemini key inside the app?** No. The app calls a relay we control, which holds the key.

**Design**

- **Why these colours?** UC green, cream and mint, so it feels like a UC service. Poppins throughout, and touch targets of at least 48dp so it's easy to use one-handed.

## Day-before checklist

- Run the emulator setup in [`EMULATOR_SETUP.md`](EMULATOR_SETUP.md) on the presenting laptop, and do one full demo run on it.
- Both demo accounts verified the day before, both signed in. Mika on Home; Paolo on Home with no hub listing yet, so he can post it live.
- Put your names on the deck's close slide, and open the deck in Present mode with presenter view on the laptop screen.
- Rehearse the full 10 minutes twice with a timer. Cut lines, not speed.
- Everyone reads the Q&A prep.
