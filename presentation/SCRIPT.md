# Hold High The Shop: pitch script

CC17 Mobile Application Development and Design, final showcase.
Team of 5, hard limit 10 minutes, then Q&A. Speakers are placeholders (Speaker 1 to 5). Put your names in before you rehearse.

This is a business pitch, not a feature tour. It follows two students, Mika and Paolo, from a problem to a loan to a bigger vision. Every section answers one question an investor would ask: *what's broken, who has the problem, what did you build, does it work, why you, why it matters, where it goes.*

The rubric gives 0 for Confidence if anyone reads from a kodigo, so this script is for rehearsal only. On the day, each speaker works from the **cue line** (the bold first line of each beat) and the screen.

## The story in one paragraph

Mika needs a laptop hub for one afternoon, her thesis defense. Buying one makes no sense. Paolo, two buildings away, has one in a drawer. Today they'd never find each other, and if they did, a Facebook group gives them no reason to trust each other. Hold High The Shop connects them: a marketplace only for verified UC students, where you can sell, lend or swap what you no longer use. In the demo, Paolo lends Mika his hub, and the panel watches the whole deal happen, from posting to handover to rating. We close on the vision: a campus, then a university town, that passes things on.

## Rubric map

| Rubric line | Where we earn it |
|---|---|
| Introduction (hook and why we built it) | Cold open: Mika's thesis defense and Paolo's drawer. |
| Confidence | Each speaker owns one chapter and hands off by name. The demo is a story the drivers can tell from memory. |
| Graphical presentation | The demo shows the real app on two emulators, side by side. The pitch on screen uses the app's own colours and type. |
| SDG feature proposals | Impact chapter: SDG 12, target 12.5, and what we'd measure. |
| Q&A | Prepared answers at the end. Everyone reads all of them. |
| Error handling | The demo shows the app refusing three things on purpose: a Gmail sign-up, a prohibited item, a wrong handover code. |

## Run of show (10:00)

| Time | Chapter | Speaker | On screen |
|---|---|---|---|
| 0:00 – 0:50 | 1. Cold open: Mika and Paolo | Speaker 1 | Pitch: opening |
| 0:50 – 1:40 | 2. The problem | Speaker 1 | Pitch: problem |
| 1:40 – 2:20 | 3. The opportunity | Speaker 2 | Pitch: opportunity |
| 2:20 – 3:10 | 4. Our solution | Speaker 2 | Pitch: solution, then one calculator |
| 3:10 – 6:50 | 5. Demo: a loan in three acts | Speakers 3 and 4 on the emulators, Speaker 2 tells the story | Two emulators |
| 6:50 – 7:40 | 6. Why it wins | Speaker 5 | Pitch: comparison |
| 7:40 – 8:40 | 7. Impact | Speaker 5 | Pitch: SDG 12 |
| 8:40 – 9:40 | 8. Vision close | Speaker 1 | Pitch: vision, then close |
| 9:40 – 10:00 | Buffer | | |

---

## 1. Cold open: Mika and Paolo (Speaker 1, 0:00 – 0:50)

**Cue: "This is Mika."**

> This is Mika. She's a CITCS student, and next week is her thesis defense. Her laptop only has USB-C, and the projector in the defense room needs HDMI. So she needs a laptop hub. For one afternoon.
>
> She could buy one. But it's a thousand pesos or more for something she'll use once, and then it goes in a drawer.
>
> Now meet Paolo. Two buildings away. He bought that exact hub for his own defense last year. It's been in his drawer ever since.
>
> Mika needs it. Paolo doesn't. And on this campus, right now, they will never find each other.
>
> That's why we built **Hold High The Shop**.

*Delivery: slow down on "for one afternoon" and "in his drawer". Pause after "never find each other".*

## 2. The problem (Speaker 1, 0:50 – 1:40)

**Cue: "Students already try to trade. It keeps going wrong."**

> Students already try. We post in Facebook groups and block chats. But those were built for strangers, not classmates. Three things break.
>
> **Trust.** Anyone can join. You don't know if the other person is a student, or who they are.
>
> **Access.** You can only buy. There's no way to borrow something for a week, so people buy things they need once.
>
> **Follow-through.** No agreed place, no-shows, and no record of who handed what to whom.
>
> The result: students spend money on things they need for one term, and perfectly good items sit in drawers.
>
> [Speaker 2] will show you how big that gap is.

## 3. The opportunity (Speaker 2, 1:40 – 2:20)

**Cue: "Every term, the same things change hands."**

> Every term, the same things change hands. Uniforms. Lab gowns. Calculators. Drafting tools. Textbooks and reviewers. Students need them for a term or a subject, then they're done with them.
>
> UC alone has well over ten thousand students. And Baguio is a university town, with more than twenty colleges and universities.
>
> Here's the insight we built on: **students don't need to own these things. They need them for a term.**

*Sources, if asked: UC is listed with 10,000 to 15,000 students by uniRank, and around 21,000 across all levels on Wikipedia. Inquirer (2018) counted 22 tertiary institutions in Baguio. Say "well over ten thousand", never a precise number.*

## 4. Our solution (Speaker 2, 2:20 – 3:10)

**Cue: "Hold High The Shop is the trusted marketplace for UC students."**

> Hold High The Shop is the trusted marketplace for UC students. It makes three promises.
>
> **Only UC students.** You sign up with your UC email and verify it. No strangers.
>
> **Lend, not just sell.** Lend by the day, sell, swap item for item, or give it away for free.
>
> **Every handover confirmed.** Meetups happen at places on campus, and each exchange is sealed with a code, so there's a record.
>
> *(Scroll to the calculator.)* Here's what that looks like over time. One calculator: lent for midterms, sold to a freshman, then swapped for an Arduino kit. Four students used it. Only one ever bought it new.
>
> Let's show you. [Speaker 3] is Paolo. [Speaker 4] is Mika.

## 5. Demo: a loan in three acts (3:10 – 6:50)

Two emulators side by side on the projector: **Paolo** on the left (Speaker 3 drives), **Mika** on the right (Speaker 4 drives). Speaker 2 tells the story, so the drivers can watch their screens. Drivers may say their character's lines ("I'll accept that") to keep it lively.

Before you start: Paolo's emulator is signed out on the sign-in screen; Mika's is signed in to a verified UC account and sitting on Home. Setup and preparation are in [`EMULATOR_SETUP.md`](EMULATOR_SETUP.md).

### Act one: Paolo clears his drawer (3:10 – 4:20)

**Narrator cue: "Act one. Paolo clears his drawer."**

| Who | What happens on screen | What the narrator says |
|---|---|---|
| Paolo | Sign-in screen (his emulator starts signed out). Type `paolo@gmail.com` and his password, tap Sign in. The app refuses it. | "First, Paolo has to prove he's a UC student. A Gmail address doesn't get in." |
| Paolo | Change the email to his UC address and sign in. Home opens. | "With his verified UC Outlook email, he's in." |
| Paolo | Post an item. Title it "Disposable Vape 5000 Puffs". Post. The Prohibited Item Notice appears. | "And the market protects itself. Try to post something that doesn't belong on campus, and it's stopped before anyone sees it, with the exact rule it breaks." |
| Paolo | Post the real hub: Lend, ₱40 a day, up to 7 days, tag CITCS, meetup UC Student Lounge. The posted celebration plays. | "Now the real thing. Paolo lends his hub: forty pesos a day, up to a week, for CITCS students. Posted in under a minute." |

### Act two: Mika finds what she needs (4:20 – 5:40)

**Narrator cue: "Act two. Mika finds what she needs."**

| Who | What happens on screen | What the narrator says |
|---|---|---|
| Mika | Market. Filter CITCS, search "hub". Open Paolo's listing. | "Mika filters for CITCS. Paolo's hub is right there, from a verified student, with photos and a meetup spot." |
| Mika | Tap Message. Send "hi! pwede ko hiramin for my defense?" | "She asks first." |
| Paolo | Notification arrives. Reply inline from the notification: "sure!" | "Paolo answers straight from the notification." |
| Mika | Tap Borrow, pick 3 days. The total shows ₱120. Send. Her code is still locked. | "She borrows it for three days. A hundred and twenty pesos, paid in person. Her handover code stays locked until Paolo says yes." |
| Paolo | Review request, Accept. | "Paolo accepts." |
| Mika | Her 4-digit handover code appears. | "And now Mika's phone, and only Mika's phone, shows a handover code." |
| Mika | In chat, tap +, Propose meetup change, UC Main Library. | "One problem: Mika has class near the library. So she proposes a new spot, right in the chat." |
| Paolo | Confirm change. | "Paolo confirms. The meetup and both reminders move automatically." |

### Act three: the handover (5:40 – 6:50)

**Narrator cue: "Act three. The handover."**

| Who | What happens on screen | What the narrator says |
|---|---|---|
| Paolo | Enter code. Type a wrong code first. It's refused. | "They meet at the library. Paolo asks for Mika's code. Get it wrong, and the app won't accept it." |
| Paolo | Type the right code. The loan starts. | "The right code, and the loan begins. Now there's a record that the hub changed hands." |
| Mika | Home: the live loan countdown. | "Mika sees exactly when it's due back, and the app will remind her." |
| Mika, then Paolo | "I've returned it", then "Confirm returned". Paolo keeps the listing open. Both rate 5 stars. | "Defense done, hub returned, and they rate each other. Paolo keeps it listed for the next student." |

**Narrator closes the demo:** "Mika didn't buy a hub she'd use once. Paolo earned a hundred and twenty pesos from his drawer. And one less hub was bought. [Speaker 5]."

**If the demo stalls:** don't troubleshoot on stage. The narrator says "Let me show you the rest of the story on screen", switches to the pitch, and scrolls to "The same story, frame by frame". Carry on from the same act.

**If you're running long at 6:30:** skip the return and ratings. Say "and when it comes back, they rate each other."

## 6. Why it wins (Speaker 5, 6:50 – 7:40)

**Cue: "So why would students switch from the group chats they already use?"**

> So why would students switch from the group chats they already use? Because group chats were never built for this.
>
> In a group chat you don't know who you're dealing with. Here, everyone is a verified UC student. There, you can only buy. Here, you can lend, swap or give away. There, anything gets posted. Here, prohibited items are stopped, and if three students report a listing, it's pulled for review. There, deals vanish. Here, every handover is confirmed and every student builds a rating.
>
> And it's real. It's a working Android app with 62 automated tests passing, and a web portal where moderators review reports.

## 7. Impact (Speaker 5, 7:40 – 8:40)

**Cue: "Every loan is a purchase that never happened."**

> Every loan is a purchase that never happened. Every sale and every swap keeps an item in use.
>
> That's UN Sustainable Development Goal 12, responsible consumption and production. Specifically target 12.5: *substantially reduce waste generation through prevention, reduction, recycling and reuse.* Lending is prevention. Selling and swapping are reuse. Free listings, like graduating students handing reviewers to freshmen, are reduction.
>
> Because every exchange is confirmed with a code, we can measure this honestly: items kept in use, purchases avoided, and pesos students saved.
>
> [Speaker 1] will tell you where this goes next.

## 8. Vision close (Speaker 1, 8:40 – 9:40)

**Cue: "We're starting at UC."**

> We're starting at UC, because trust starts with a community you already belong to.
>
> But Baguio is a university town. More than twenty campuses, the same uniforms, the same calculators, the same drawers. Any school with a student email can have its own verified market.
>
> Next term, Mika will be the one lending. Her calculator, her lab gown, her hub. That's the whole idea.
>
> We're [team name]. This is **Hold High The Shop**. Pass it on.
>
> Thank you. We're happy to take your questions.

---

## Handoffs (always say the next person's name and topic)

- 1 to 2: "[Speaker 2] will show you how big that gap is."
- 2 to demo: "[Speaker 3] is Paolo. [Speaker 4] is Mika."
- Demo to 5: "…and one less hub was bought. [Speaker 5]."
- 5 to 1: "[Speaker 1] will tell you where this goes next."

## Q&A prep

Answer in one or two sentences, then stop. Topic owners: Speaker 2 for product and market, Speaker 4 for safety, Speaker 5 for technical and impact, Speaker 3 for design, Speaker 1 for vision.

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
- Both demo accounts verified the day before. Mika signed in and on Home; Paolo signed out on the sign-in screen. Paolo has no hub listing yet, so he can post it live.
- The pitch open in a full-screen browser tab, and the backup Slides deck in a second tab.
- Rehearse the full 10 minutes twice with the timer (press T in the pitch). Cut lines, not speed.
- Everyone reads the Q&A prep.
