# "That's wrong" during narration · design

*Approved by the owner on 2026-12-29. Lines marked "builder's call" were not discussed.*

**Why:** listeners are the last check on narration. They should be able to flag something wrong the moment they hear it, without taking their attention off the road.

## Approaches

| During the main story, the button… | Trade-off |
|---|---|
| **Saves it for later (picked)** | One tap now, a correction written after the drive. No server change |
| Is missing; community details only | Simpler, but absent for most of the narration |
| Reports the story to the server | The owner sees problems without a correction, but it needs a new report type and queue |

## What happens

- One large **That's wrong** button under the text now playing, for signed-in people. It appears with the story and with each community detail, and always means the last one heard. It stays through the outro and for 15 seconds after.
- Tapping needs no typing or choices. It shows "Flagged" with **Undo** for 5 seconds, and narration keeps playing.
- **Community details** are read one at a time, so the app knows which one is meant. After the 5 seconds the report is sent. Without a signal it is kept and sent later. This phone stops playing that detail.
- **Stories** go to a "You flagged these" list on the phone, shown when not driving, to write a correction for or dismiss. The list survives closing the app.
- Previews work the same way.

**Builder's calls:** a new sight's narration ends the 15 seconds early, so a tap can't hit the wrong sight. Signing out drops reports that weren't sent yet, so they can't go out under another account. A report the server refuses for good (for example, the detail was removed) is dropped rather than retried.

**Not in this version:** CarPlay, voice commands, Android.
