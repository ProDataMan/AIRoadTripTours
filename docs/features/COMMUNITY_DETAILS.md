# Community details, XP and the moderator program

*Status: design, December 2026. Not built yet, except for the narration slot (see "What exists today"). This needs the backend: shared community content cannot work while everything is stored on each phone.*

## Goal

Travelers improve the tour for everyone else. They correct narration, add tidbits ("community details") and photos and videos, and review each other's contributions. Good contributions are narrated automatically once the community and trusted moderators have checked them. XP rewards every step, and **checking work earns XP as well as creating it**, because review is what keeps narration accurate.

## How a place is narrated

| Part | Content | Changes per trip? | Who controls it |
|---|---|---|---|
| Intro | "Antoine, look to your left. In about 30 seconds…" | Yes, composed live | App template |
| Story | The standard narration about the place | No, saved and reused | AI/Wikipedia, improved through accepted corrections |
| **Community** | Up to 2 approved community details, credited aloud ("Here's a detail from fellow traveler Maria: …") | Rotates among approved details | Community and moderators |
| Outro | "As we leave…, next up is Sausalito, 4 miles ahead…" | Yes, composed live | App template |

Community details are a separate slot rather than being merged into the story. That way a detail can be added, edited or withdrawn without rewriting the story, and listeners always know which words came from fellow travelers.

## Contribution types

1. **Community detail:** a short, interesting fact or story about a place, 15 to 25 seconds when spoken (about 40 to 60 words). An optional source link raises the trust score.
2. **Narration correction:** a report against the story with a category (factual error, outdated, wrong place, mispronunciation, tone) and a proposed fix. An accepted correction becomes grounding input when the story is regenerated, and the story's version number increases.
3. **Photo or video:** gives each place a gallery, and later feeds the 3-D reconstruction (see the end of this document).
4. **Review:** a rating of someone else's detail, correction or media.

## What reviewers rate

You asked for **accuracy, usefulness and writing style**. I'd add four more. Each is 1 to 5 stars unless marked as a flag, and the review form shows three required ratings plus optional ones so reviewing stays quick.

| Dimension | Question for the reviewer | Required? |
|---|---|---|
| Accuracy | Is it true, as far as you know or can check? | Required |
| Usefulness | Does it add something the story doesn't already say? | Required |
| Writing and listenability | Is it clear, and does it sound good read aloud in a car? | Required |
| Interest ("wow factor") | Would you turn to the person next to you and repeat it? | Optional |
| Relevance | Is it really about this place, and does it make sense to someone driving past? | Optional |
| Freshness (flag) | Is it outdated or seasonal, for example "closed since 2023" or "only in spring"? | Flag |
| Safety and respect (flag) | Is it distracting or unsafe for drivers ("pull over on the shoulder to…"), disrespectful, or about a private person? | Flag, and blocks inclusion |
| Duplicate (flag) | Does it repeat the story or another detail? | Flag |

Reviewers can also mark **"I've been here"**. When tour history or a GPS check-in confirms the visit, that review carries more weight.

## Pipeline and automatic inclusion

```
Submitted
  → Automatic checks: length, language, profanity, personal info, duplicates;
    an AI pre-check compares the detail against the story and its sources
  → Community review: needs at least 5 reviews
  → Moderator verification: 1 trusted moderator, or 2 for history or contested claims
  → Approved: eligible for narration and rotated into the Community slot
  → Live monitoring: listener thumbs up/down and "that's wrong" reports
  → Retired, if it becomes outdated, is flagged and confirmed, or is replaced
```

**Inclusion rule (initial values, to be tuned with data):**
- At least 5 reviews, weighted by each reviewer's reputation.
- Weighted average of 4.0 or higher for accuracy and for usefulness, and 3.5 or higher for writing.
- At least 80% of reviews positive, and no unresolved safety flag.
- Verified by moderators as described above.
- **Choosing what is spoken:** the highest-scoring approved details are picked, favoring fresh ones and rotating so a regular commuter hears something new.
- **Automatic pause:** 3 "that's wrong" reports from trusted listeners take a detail out of narration until it is re-reviewed.

## XP

| Action | XP | Notes |
|---|---|---|
| Submit a detail | +2 | Paid on submission, kept small to discourage spam |
| Detail approved | +20 | The main reward |
| Detail narrated for the first time | +10 | |
| Detail played to listeners | +1 per 100 plays | Capped at +50 per detail |
| Narration correction accepted | +25 | Accuracy is the most valuable contribution |
| Photo approved / video approved | +5 / +10 | Extra XP for coverage of places with no media yet |
| Review | +2 | You asked for less than creating, and this is less |
| Review agrees with the final outcome | +1 bonus | Rewards careful reviewing over rubber-stamping |
| Moderator verification | +5, or +10 with a cited source | |
| Moderator audit passed | +15 | |
| Contribution reversed as spam or false | XP returned, plus a strike | 3 strikes suspends contributing |

Daily caps on review XP and probation for new accounts (their reviews count less for the first 14 days) stop people farming XP.

**Levels:** Explorer → Navigator → Local Guide → Trusted Reviewer → Moderator → Senior Moderator. XP unlocks the levels. Moderator status also requires an application (below).

## Community moderator program

**Purpose:** trusted locals and frequent travelers check that community details are accurate for their area and for places they have visited.

**Eligibility to apply**
- Trusted Reviewer level, an account at least 30 days old, and no strikes.
- At least 50 reviews, 85% or more of which agreed with the final outcome.
- A home area (for example, within 50 miles of home), plus places visited according to tour history.

**Onboarding**
- Read the guidelines and pass a short quiz on accuracy standards, sourcing, safety and conflicts of interest.
- 30 days of probation, during which every verification is audited.

**Duties**
- Verify details in their area or at places they have visited.
- Resolve "that's wrong" reports and safety flags.
- Review proposed narration corrections.
- Mentor new contributors.

**Tools**
- An area queue with the story, the detail, sources and an AI fact-check shown side by side.
- One-tap verify, reject or send back, with a reason.

**Recognition**
- XP (see the table above) and a "Verified by local moderators" badge on approved details.
- Credit in the app, monthly leaderboards per region, and perks such as premium time and early features.

**Accountability**
- Senior moderators audit about 10% of verifications.
- Each moderator has an accuracy score, and a score that stays below 90% leads to review and possible removal.
- Conflicts of interest are blocked: business owners cannot verify details about their own business, and moderators cannot verify their own submissions or those of accounts linked to them.

**Tiers**
- Moderator: verifies details in their area.
- Senior Moderator: audits moderators and handles appeals.
- Regional Lead: recruits moderators and tunes the area's guidelines.

## Photos, videos and the future 3-D place

- **Collect now, reconstruct later.** Each upload should store GPS, compass heading, time, an inside/outside tag, the device, and the uploader's **license grant** allowing reuse in 3-D reconstructions. Put that grant in the upload terms now, because media uploaded without it cannot be reused later.
- **Use soon:** place galleries, the image shown while the story plays, and coverage XP.
- **Later:** turn many photos and videos of a place into a navigable 3-D model, inside and out, using photogrammetry or Gaussian splatting. Moderation has to strip faces and license plates first.

## What exists today

- Sight photos: upload from the Drive tab (touch and hold a sight), stored on the Central API with the license version, capture location, heading, time and device. A moderator checks each one before it's shown. Travelers browse and report approved photos from a sight's photo button, and see the status of their own under Server → Your photos. Moderators check photos in the app (Server → Photos to check) or in the web console. Not built yet: videos, showing a photo while the story plays, and automatic face or license plate removal (moderators reject those photos for now).
- Moderator program: travelers apply in the iOS app (Drive → Server → Become a moderator) with a checklist, guidelines and a quiz. The owner decides in the web console, audits every check during the 30-day probation, then confirms, extends or removes. The program starts with a **founding period** (7-day-old account, no strikes, quiz) instead of the full eligibility above, because nobody can meet that until details are being approved. Not built yet: senior moderators, area-limited queues, accuracy scores after probation, leaderboards and strikes. Details: [design](../superpowers/specs/2026-12-29-moderator-applications-design.md).
- "That's wrong" (iOS Drive tab): one tap flags the last story or community detail heard, with 5 seconds to undo. Details are reported to the server and stop playing on that phone; stories go to a "You flagged these" list for writing a correction after the drive. Not built yet: CarPlay, voice and Android. Details: [design](../superpowers/specs/2026-12-29-flag-narration-design.md).
- `DriveByNarrationComposer` has the **Community** slot, with credit and a limit of 2 details. It is wired into the drive player but is not fed any data yet.
- `UserContributedFact`, `FactVote`, `RewardAction` and `CommunityFactsView` hold an earlier, simpler design (10 upvotes counts as verified, everything stored on the phone, facts keyed by a POI UUID that changes on every search). Moving to this design means:
  1. Key facts by `POIKey` (normalized name plus location) instead of UUID.
  2. Add the review dimensions, statuses and moderator verification.
  3. Move storage and XP to the backend.

## Open questions for the owner

1. Should the narration credit contributors by name aloud, or only on screen?
2. Does XP turn into anything tangible (premium days, marketplace credit), or is it status only?
3. Which region should pilot the moderator program?
