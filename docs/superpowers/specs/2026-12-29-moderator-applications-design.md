# Moderator applications · design

*Approved by the owner on 2026-12-29, including the founding period. Lines marked "builder's call" were decided while writing this up and were not discussed.*

## Intent

Travelers can apply to become community moderators, and the owner decides who gets in. The owner should no longer have to appoint every moderator by hand or check every detail and photo alone. The long-term program is in [COMMUNITY_DETAILS.md](../../features/COMMUNITY_DETAILS.md).

## Approaches

| Who can apply at launch | Trade-off |
|---|---|
| **Founding period (picked):** 7-day-old account, no strikes, passed quiz | Moderators sooner, with less history to judge them on. One setting switches to the full bar |
| Full bar from day one: Trusted Reviewer (1,500 XP), 30 days, no strikes, 50 reviews with 85% agreement | Safer, but nobody could qualify at launch: details can't be approved until a moderator exists |

## What people see

**Applying (iOS, Drive → Server → Become a moderator):** a checklist of what is met and missing, the guidelines, the quiz, then home area, "why me" and any businesses they're connected to. The app shows the application's status and the owner's note.

**Quiz:** 8 questions on accuracy, sources, safety and conflicts of interest; 7 right to pass; marked by the server, which never sends the answers. One try per 24 hours after a failed one.

**Deciding (web console, admins only):** applications with the person's record, answers and quiz score. Approve or decline with a note the applicant sees. After a decline they can reapply in 30 days.

**Probation:** approved people moderate straight away. For 30 days everything they check also lands in an audit list, where the owner marks it right or wrong. Then the owner confirms, extends or removes them. Nothing happens automatically: checks keep being audited until the owner decides.

**Leaving:** moderators can step down at any time.

## Rules (builder's calls)

- The 50 reviews of the full bar count only reviews of details that reached a final outcome.
- `MODERATOR_FOUNDING_PERIOD=false` turns on the full bar; anything else keeps the founding period.
- Home coordinates are rounded to 0.01° (about 1 km) before they are saved.
- Extending adds 30 days. Confirming is possible only once the probation period is over; removing is always possible. Removal has the same 30-day wait as a decline; stepping down has none.
- Marking an approval wrong also undoes it: a photo returns to the photo queue, and a detail leaves narration and returns to the moderation queue. Marking a rejection wrong is only recorded, because rejected photos are already deleted and a rejected detail is final.
- Rejected photos stay deleted, so their audits show the caption and the reason, not the image.
- The existing "moderator audit passed" reward (+15 XP) is paid once, when probation is confirmed.
- Admins can't step down through the app, so the owner can't lock themselves out.
- Changing a role with the admin command keeps the application in step: demoting closes it, and appointing someone directly settles a pending one.

## Not in this version

Senior moderator promotion, area-limited queues, leaderboards, push or email notices, applying from the web console, and an Android screen.
