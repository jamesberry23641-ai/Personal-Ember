# Legal notes for an always-listening personal assistant (California user)

> **Not legal advice.** A summary prepared to help James make his own decisions. Check with a licensed attorney before relying on any of it. Last checked 2026-12-14.

## 1. California Penal Code §632: all-party consent
- Recording a **confidential communication** with an electronic device without the consent of **all parties** is a crime, and §637.2 adds a private right of action. "Confidential" means a party reasonably expects the conversation isn't being overheard or recorded. Conversations in public gatherings where someone could reasonably expect to be overheard are excluded.
- **What it means for Ember:** recording yourself is fine. But an always-on mic also picks up other people (family, guests, coworkers, people on speakerphone). Storing or recording their private conversations without their consent is the main legal exposure. Ways to lower the risk: process audio transiently in memory, keep no raw audio by default, drop speech from anyone who isn't James, and pause during calls or conversations marked private.
- §632.7 also covers recording cellular or cordless phone calls without all parties' consent.
- Sources: [Cal. Penal Code §632](https://california.public.law/codes/penal_code_section_632), [§632.7 (leginfo)](https://leginfo.legislature.ca.gov/faces/codes_displaySection.xhtml?lawCode=PEN&sectionNum=632.7)

## 2. Federal Wiretap Act, 18 U.S.C. §2511: one-party consent
- Under §2511(2)(d), intercepting a communication is lawful if the person is a party to it or one party consents, unless the purpose is criminal or tortious. Federal law is less strict than California law. **The stricter state law still applies to a California user.**
- Source: [18 U.S.C. §2511 (Cornell LII)](https://www.law.cornell.edu/uscode/text/18/2511)

## 3. CCPA/CPRA: probably not applicable
- The CCPA applies to "businesses": for-profit entities that meet revenue or data-volume thresholds. A personal, non-commercial app that James builds and uses on his own device most likely isn't covered. **That changes if Ember is commercialized or distributed to others.**
- Sources: [privacy.ca.gov: Assessing CCPA obligations](https://privacy.ca.gov/businesses/quick-guides/), [Cal. Civ. Code §1798.145 exemptions](https://www.gdpr-ccpa.org/ccpa-articles/ccpa-1798-145-exemptions)

## 4. Illinois BIPA: only if voiceprints are used and Illinois is involved
- BIPA (740 ILCS 14) lists a **voiceprint** as a biometric identifier. It requires written notice, a written release, a retention and destruction policy, and a ban on selling the data. It covers "private entities" and Illinois residents' data, and it has a private right of action.
- For James alone in California it likely doesn't apply. It **may** apply if Ember enrolls voiceprints of Illinois residents or is distributed to them. (*Applying it to an individual's purely personal use is unverified.*) Speaker ID used to drop bystander speech should be on-device and enrolled only for James.
- Sources: [740 ILCS 14 (Justia)](https://law.justia.com/codes/illinois/chapter-740/act-740-ilcs-14/), [740 ILCS 14/10 definitions (ilga.gov)](https://www.ilga.gov/legislation/ilcs/ilcs3.asp?ActID=3004)

## 5. Google Play policies: only if distributed through Play
Sideloading for personal use isn't subject to Play policy, but Android platform rules still apply.
- **AccessibilityService:** Play restricts use of the Accessibility API. Apps need a prominent disclosure and consent, and only genuine accessibility tools may declare `isAccessibilityTool`. Earlier research reported that Play prohibits autonomous AI actions and call recording via Accessibility. *That specific clause wasn't re-verified today; recheck before submitting.* Source: [Play Console Help: Use of the AccessibilityService API](https://support.google.com/googleplay/android-developer/answer/10964491)
- **Microphone foreground service:** Android 14+ requires the `microphone` foreground service type and the matching permission. The mic is a "while-in-use" permission, so a mic foreground service generally can't be started from the background or at boot, which means a one-tap resume after a reboot. Play also requires apps to declare their foreground service use. Sources: [Android: Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Play Console: foreground service requirements](https://support.google.com/googleplay/android-developer/answer/13392821) *(exact Play Console page URL unverified)*

## Unverified / open
- Which other states require all-party consent (not compiled here).
- Whether BIPA reaches purely personal, non-commercial use.
