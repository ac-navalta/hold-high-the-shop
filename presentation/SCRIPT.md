# Hold High The Shop: final showcase plan and script

CC17 Mobile Application Development and Design, final exam showcase.
Team of 5, hard limit 10 minutes plus Q&A. Speakers are placeholders (Speaker 1 to 5, alphabetical by last name on the scoresheet). Swap in names when you rehearse.

The rubric takes a presenter's Confidence score to 0 if anyone reads from a kodigo, so this script is for rehearsal. On the day, speak from the cue lines (the bold first line of each beat) and the deck on screen. Don't hold paper.

## What the panel scores, and where we earn it

| Rubric line | Where we earn it |
|---|---|
| Presentation introduction (hook and why we built it) | Beat 1: the one-term calculator. Beat 2: why existing options fail on campus. |
| Confidence | Five clear owners, no dead air at handoffs (each speaker says the next speaker's topic), a rehearsed demo with a fallback. |
| Graphical presentation (colour, effects, front end) | Beat 7: the design system, shown during the live demo where the panel sees the real UI. |
| SDG feature proposals | Beat 3: SDG 12, target 12.5, with each feature mapped to it. |
| Q&A | The prepared answers at the end of this file. Every speaker reads all of them. |
| Error handling | Live demo shows errors handled on purpose (blocked email, blocked item, wrong code). Beat 6: tests and fallbacks. |

## Timing at a glance (10:00 max)

| Time | Beat | Speaker | Screen |
|---|---|---|---|
| 0:00 – 1:00 | 1. Hook: one calculator, one term | Speaker 1 | Deck: hero |
| 1:00 – 1:50 | 2. The problem on campus | Speaker 1 | Deck: problem |
| 1:50 – 2:50 | 3. Our answer and SDG 12 | Speaker 2 | Deck: sell, lend, swap; SDG 12 |
| 2:50 – 6:50 | 4. Live demo | Speaker 3 drives phone A, Speaker 4 drives phone B, Speaker 2 narrates | Phones mirrored |
| 6:50 – 7:50 | 5. Trust and safety | Speaker 4 | Deck: safety |
| 7:50 – 8:40 | 6. Built for Android, tested | Speaker 5 | Deck: under the hood |
| 8:40 – 9:20 | 7. Designed for students | Speaker 3 | Deck: design |
| 9:20 – 10:00 | 8. Close | Speaker 1 | Deck: close |

Keep a 20-second buffer: if the demo runs long, Speaker 3 cuts beat 7 to one sentence ("and the whole app runs on one UC green palette, Poppins type and 48dp touch targets").

## Beat 1. Hook: one calculator, one term (Speaker 1, 0:00 – 1:00)

**Cue: "Raise your hand if you bought something for one subject and never used it again."**

> Raise your hand if you bought something for one subject and never used it again. A lab gown. A T-square. A Casio fx-991EX.
>
> That calculator costs over a thousand pesos. Most of us need it for one or two terms. Then it sits in a drawer, while a freshman two buildings away buys a brand-new one.
>
> Multiply that by every uniform, reviewer, breadboard and textbook on this campus. That's a lot of money and a lot of stuff that never gets a second life.
>
> We're [team name], and we built **Hold High The Shop**: a marketplace only for verified UC students, where you can sell, lend or swap what you no longer need. Our tagline is the whole idea: *pass it on.*

## Beat 2. The problem on campus (Speaker 1, 1:00 – 1:50)

**Cue: "So why don't students already do this?"**

> We already try. We post in Facebook groups and group chats. But three things go wrong.
>
> One: you don't know who's on the other end. Anyone can join those groups.
> Two: there's no way to lend. If you only need a laptop hub for your thesis defense, you have to buy it.
> Three: deals fall apart. No one agrees on a place, people don't show up, and there's no record of who handed what to whom.
>
> [Speaker 2] will show you how we fixed each one.

## Beat 3. Our answer and SDG 12 (Speaker 2, 1:50 – 2:50)

**Cue: "Three ways to pass something on: sell, lend, swap."**

> Hold High The Shop gives you three ways to pass something on.
>
> **Sell** it at your price, or list it for free. **Lend** it by the day, with a longest-loan limit you choose, so one calculator can serve a whole block. **Swap** it, item for item, with no money at all.
>
> This is our answer to **UN Sustainable Development Goal 12, responsible consumption and production**, and specifically **target 12.5: substantially reduce waste generation through prevention, reduction, recycling and reuse.**
>
> Every sale, loan and swap is reuse. Every loan is one less purchase. And free listings let graduating students hand their reviewers straight to incoming freshmen.
>
> Now let's show you the real app. [Speaker 3] and [Speaker 4] are on two phones, signed in as two different students.

## Beat 4. Live demo (2:50 – 6:50)

Phone A = Speaker 3 (the seller or lender). Phone B = Speaker 4 (the buyer or borrower). Speaker 2 narrates so the drivers can focus on their screens. Before you start, both phones are signed in, mirrored, on Wi-Fi, with Do Not Disturb on, and the demo listings from `docs/TEAM_DEMO_DATA.md` are posted.

| Time | Phone | Do this | Narrator says |
|---|---|---|---|
| 2:50 | A | Sign-up screen. Type `student@gmail.com`. | "First, only UC students get in. A Gmail address is refused on the spot." |
| 3:10 | A | Show signed-in Home. | "With a `@students.uc-bcf.edu.ph` email, you verify through UC Outlook and land on Home." |
| 3:20 | A | Post an item. Add a photo, title it "Disposable Vape 5000 Puffs". Tap Post. | "Every listing passes a safety gate before it goes live. Vapes, alcohol, leaked exams are blocked, with the rule it breaks." |
| 3:45 | A | Change it to a real item, e.g. the USB-C hub, Lend, ₱40 a day, 7 days, tag CITCS. Post. | "A real item goes through. You can tag the colleges it's for." Point at the posted celebration. |
| 4:15 | B | Market tab. Filter CITCS, then search "hub". | "On another phone, a CITCS student filters for their college. Tagged items rank first." |
| 4:35 | B | Open the hub. Tap Message, then Borrow for 3 days. | "They can chat first, then borrow it for three days. Their handover code stays locked until the lender accepts." |
| 5:00 | A | Open the notification. Review request, Accept. | "The lender accepts, and the borrower immediately gets a random 4-digit handover code." |
| 5:15 | B | Show the code. In chat, tap +, Propose meetup change, pick UC Main Library. | "Need a different spot? Propose it in chat." |
| 5:35 | A | Tap Confirm change on the proposal card. | "Confirmed. The schedule and the reminders update on both phones." |
| 5:50 | A | Enter code. Type a wrong code first, then the right one. | "At the meetup the lender types the borrower's code. A wrong code is refused. The right one starts the loan." |
| 6:15 | B | Home: show the live countdown for the loan. | "The borrower sees the loan counting down on Home, and gets a reminder before it's due." |
| 6:30 | B then A | I've returned it, then Confirm returned, then rate. | "Return, confirm, and both rate each other. That rating builds a reliability score no one can edit." |

**If the demo breaks:** don't troubleshoot on stage. Speaker 2 says "Let me show you that step on screen" and scrolls the HTML pitch to the "How a deal works" section, which shows the same flow as phone screens. Then carry on.

**If you're running long at 6:30:** skip the return and ratings and say "returning and rating works the same way."

## Beat 5. Trust and safety (Speaker 4, 6:50 – 7:50)

**Cue: "Safety isn't a feature we added. It's the reason the app works."**

> Safety is the reason this works on a campus. Four layers:
>
> 1. **Only verified UC students.** Sign-up checks the university email domain, then email verification through UC Outlook.
> 2. **A prohibited-item gate.** A local filter checks the title and description against UC marketplace rules, and a Gemini Flash-Lite check looks at the photo too, so a vape photographed and labelled "pencil case" is still caught. If that check is offline, the listing is flagged for an admin instead of slipping through.
> 3. **Community reports.** When three different students report a listing, it's hidden from the market and goes to review automatically. Reporters stay anonymous.
> 4. **An admin web portal.** Moderators see the AI safety log, approve or remove listings, post campus announcements, and every action lands in an audit trail.
>
> And the handover code means no one can claim an item changed hands when it didn't.

## Beat 6. Built for Android, and tested (Speaker 5, 7:50 – 8:40)

**Cue: "Under the hood, it's a native Android app in Kotlin."**

> It's native Android, written in Kotlin, from Android 7 (API 24) up.
>
> It uses the Android components we learned this term: Activities for each screen; a bound Service that drives the live meetup and loan countdown; Broadcast Receivers for deal alerts, network changes, and rescheduling reminders after a reboot; WorkManager to sync in the background; AlarmManager for due-date reminders; and Room, so the app still opens offline. Firebase Auth and Firestore handle accounts and data.
>
> For error handling: every form names the problem and the fix. If you go offline, a banner tells you, and the app syncs when you're back. Firestore security rules stop tampering on the server, so a client can't edit its own report count or post into a closed chat.
>
> We back this with **62 automated unit tests** plus Firestore rules tests, covering the safety gate, email validation, handover codes, price negotiation and meetup changes.

## Beat 7. Designed for students (Speaker 3, 8:40 – 9:20)

**Cue: "We designed it to feel like UC."**

> We built the look around UC green, with a cream background and mint accents, and Poppins type throughout. Tap targets are at least 48dp, so it's easy to use one-handed between classes.
>
> Motion has a job: a spring photo carousel, pull to refresh, and a celebration stamp when you post an item, so you know it worked. Empty screens always tell you what to do next.

## Beat 8. Close (Speaker 1, 9:20 – 10:00)

**Cue: "That calculator doesn't have to sit in a drawer."**

> So, back to that calculator. With Hold High The Shop, it doesn't sit in a drawer. It gets lent to a classmate, sold to a freshman, swapped for an Arduino kit. Verified students, safe meetups on campus, and a record of every handover.
>
> Less waste, lower costs, and a campus that passes things on. That's SDG 12 at UC.
>
> We're [team name]. Thank you, and we're happy to take your questions.

## Handoffs (say the next topic, never "uh, next")

- 1 to 2: "[Speaker 2] will show you how we fixed each one."
- 2 to demo: "[Speaker 3] and [Speaker 4] are on two phones…"
- Demo to 4: Speaker 2 says "So how do we keep this safe? [Speaker 4]."
- 4 to 5: "And that's all built natively. [Speaker 5]."
- 5 to 3: "Finally, how it looks and feels. [Speaker 3]."
- 3 to 1: "[Speaker 1] to wrap up."

## Q&A prep

Answer in one or two sentences, then stop. Whoever owns the topic answers: Speaker 4 for safety, Speaker 5 for technical, Speaker 2 for SDG and product, Speaker 3 for design.

**Why only UC students?** Trust. On a closed, verified campus, you know the other person is a fellow student, and meetups happen at places you already go.

**How do you check someone is a UC student?** Two steps: the email has to end in `@students.uc-bcf.edu.ph`, and you have to click the verification link we send to that inbox. Until you do, the market stays locked.

**Which SDG, and how exactly?** SDG 12, target 12.5: reduce waste through prevention and reuse. Selling, lending and swapping extend an item's life. Lending prevents purchases entirely.

**Why not just use Facebook Marketplace?** It has no verification, no lending, no campus meetup points, no handover confirmation, and no moderation tied to school rules.

**How does the prohibited-item check work?** Two stages. A local rule filter checks the text instantly, even offline. Then Gemini Flash-Lite reviews the text and the photo. If Gemini can't be reached, the listing isn't silently approved: it's flagged for an admin.

**Is the Gemini API key in the APK?** No. The app calls a relay we control, so the key isn't shipped in the app.

**What happens if someone doesn't return a borrowed item?** The borrower gets reminders before it's due, the lender can report a problem, and the completed deal and the rating stay on both profiles. A low reliability score warns future lenders.

**Why a 4-digit handover code?** It proves both students met and the item changed hands. Only the receiving student can see it, and it's made with SecureRandom, so it can't be guessed from the listing.

**How do payments work?** In person at the meetup. We deliberately don't hold money, which keeps the app simple and avoids handling students' payment details.

**What Android components did you use?** Activities, a bound Service for the countdown, Broadcast Receivers (deal alerts with inline reply, network state, boot and time changes), WorkManager, AlarmManager, Room, and Notifications with direct reply.

**How do you handle errors?** Validation messages that name the fix, an offline banner with automatic resync, server-side Firestore rules as the last line of defence, and 62 unit tests plus rules tests.

**What does the admin see?** A web portal: reported listings with their photos, the AI safety log, approve or remove (which notifies both seller and reporter), campus announcements, and an audit trail.

**What would you build next?** Opening it to other universities with their own domains, and showing each student how many items they've kept in use.

**Did you collect real usage data?** Be honest: say it's a prototype tested by our team with real UC accounts, and that measuring reuse is the next step. Don't quote numbers we didn't measure.

## Day-before checklist

- Both demo phones charged, signed in, notifications on, Do Not Disturb on, mirroring tested on the venue projector.
- Demo listings posted from `docs/TEAM_DEMO_DATA.md`. One "vape" title ready to type.
- The HTML pitch open in a full-screen browser tab; the backup Slides deck open in a second tab.
- Rehearse the full run twice with a timer. Cut lines, not speed.
- Every speaker reads the Q&A prep.
