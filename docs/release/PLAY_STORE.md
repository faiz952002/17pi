# 17π on Google Play

The build type `play` is the same app without what Play does not allow:

| | GitHub app | Play app |
|---|---|---|
| Updates | by itself, from GitHub Releases | from the store |
| `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | yes | taken out (`app/src/play/AndroidManifest.xml`) |
| Subscription | Razorpay, not live | hidden: a digital subscription must use Google's billing |
| Target API | 35 | 36 |

`./gradlew :app:bundlePlay` (workflow "Play Store build") makes an unsigned bundle. The owner signs it with an upload key,
which is never in this repository. Google makes the real signing key, so **a phone that has the GitHub app must
uninstall it before it can install the one from Play** (the data on the phone is lost; the community account stays).
Google sign-in works only after the SHA-1 of Google's key (Play Console → App integrity) is added in Firebase.

## Questions Google will ask (App content)
| Form | Answer |
|---|---|
| VPN service | Yes. Filter on the phone for parental control / content blocking, chosen by the user. Only DNS lookups are handled; no traffic is sent to another server, no ads are changed, no data is collected |
| Accessibility service | Not an accessibility tool. Used to close the apps, Shorts and Reels the person chose to block. Shown and agreed to in the app before the setting opens. Needs a short video of the steps |
| Foreground service: special use | The website filter must run while the phone is used |
| Foreground service: media projection | Screen Guard: started by the person each time, notice always visible. Needs a short video |
| Foreground service: microphone, camera | A voice or video call between two members, started or answered by the person |
| Full-screen alert | Incoming calls only |
| Usage access | Screen time shown to the person, on the phone only |
| Health | Step count, on the phone only, only after it is turned on |
| Privacy policy | `docs/privacy/PRIVACY_POLICY.md` at a public address, with a contact address |
| Delete account (web address) | the same page, "Deleting" |
| Target audience | 18 and over (the community is 18+) |
| Member content | Yes: reports, blocking and an admin exist in the app |
| AI-made content | Yes: support chat and coach. Play asks for a way to report an answer inside the app: **not there yet** |
| Ads | No, until the first own ad is shown |

### Data safety
Collected only after joining the community: name, email, photos and videos, other content, messages in the app, and the
address for alerts (device identifier). Voice and video of calls: passed on live, not stored. Encrypted
on the way, can be deleted. Support chat: processed for a moment, by Anthropic. Step count, app time, websites and
screen pictures never leave the phone, so they are not "collected".

## Store listing
**Name (30):** 17π: Adult Content Blocker

**Short, Hindi (80):** ग़लत वेबसाइट और तस्वीरें बंद करें। जाँच आपके फ़ोन के अंदर ही होती है।

**Short, English (80):** Block adult websites and blur bad images. The checking stays on your phone.

**Full, English:**
```
17π helps you keep adult content away from your own phone, and build better habits in its place.

• Website protection: adult websites are blocked, the rest of the internet stays open
• Screen Guard: covers a bad picture when it appears on the screen
• Shorts and Reels blocker, and blocking of apps you choose
• A lock for weak moments: switching protection off takes time
• SOS button, breathing and calm exercises
• Goals, habits, study plan and focus rooms
• Accountability buddy and a community for adults

Private: photos, screen and websites are checked on the phone and are not uploaded.

17π uses Android's VpnService as a filter on the phone to block adult websites. It is not a VPN to another server.
17π uses the AccessibilityService API only to close the apps, Shorts and Reels you chose to block. It reads no text and sends nothing.

No app can block everything. 17π helps; the decision stays yours.
```

## Before the first upload
1. Contact address in the privacy policy.
2. The crossed-out "XXX" in the icon: Google's rules for store pictures are strict about sexual references, so a version
   of the icon without these letters is the safer choice for the store. The owner decides.
3. Two short videos (accessibility, Screen Guard) from a real phone.
4. A "Report this answer" button in the support chat and coach, before they are switched on.
5. Closed test: 12 people for 14 days in a row (personal developer accounts made after November 2023).
