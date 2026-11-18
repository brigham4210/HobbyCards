# Play Console checklist

Answers for the forms under **Policy → App content** and the other setup pages,
based on what the app actually does (no internet permission, cards stored in
`cards.json` in app storage, camera for QR scanning via ML Kit, NFC for sharing).

## Privacy policy

URL: `https://brigham4210.github.io/hobbycards/privacy-policy.html`

Hosted on the public brigham4210.github.io site, since this repo is private.
`docs/privacy-policy.html` is the source; copy it to `hobbycards/privacy-policy.html`
in that repo after editing.

## App access

All functionality is available without special access. There's no login.

## Ads

No, the app does not contain ads.

## Content rating (IARC questionnaire)

- Category: **All other app types** (utility/productivity).
- Violence, sexuality, language, controlled substances, gambling: **No** to all.
- Does the app let users interact or exchange content? **No.** Cards are swapped
  directly phone to phone (NFC or QR) with someone physically present; there's no
  online communication, chat or user-generated content shared over the internet.
- Shares the user's current location with others? **No.**
- Allows purchasing digital goods? **No.**

Expected rating: Everyone / PEGI 3.

## Target audience and content

- Target age groups: **18 and over** (or 13+). Don't pick any under-13 group;
  that brings in the Families policy.
- Could the app unintentionally appeal to children? **No.**

## Data safety

- Does your app collect or share any of the required user data types? **No**...
  but see the ML Kit note below.
- Is all user data encrypted in transit? Not applicable (nothing is transmitted
  by the app). If the form forces an answer after the ML Kit declaration, answer
  per ML Kit's disclosure.
- Account deletion: not applicable (no accounts).

**ML Kit note:** the unbundled barcode scanner (Google Play services) may send
diagnostic/performance data to Google. Check
https://developers.google.com/ml-kit/android-data-disclosure before submitting.
If it lists data, declare it here as **App info and performance → Diagnostics**,
collected (not shared), not optional, purpose **Analytics**, processed ephemerally
where the disclosure says so.

Data that stays on the device and is never sent off it doesn't count as "collected",
so names/contact details on cards are **not** declared. Sharing a card by NFC, QR or
the share sheet is user-initiated transfer to a party the user chooses, which Play
also exempts from "sharing".

## Government apps / Financial features / Health / News

None of these apply: answer **No** / **My app doesn't provide any financial features**.

## Store settings

- App category: **Tools** (or Productivity).
- Tags: Contacts, Productivity.
- Contact email: brigham4210@gmail.com (same as the privacy policy).

## Store listing

Text and graphics are in `app/src/main/play/listings/en-US/`. They can be entered by
hand, or pushed with `gradle :app:publishListing` once the service account is set up.

Still needed: **at least 2 phone screenshots** (16:9 or 9:16, each side 320–3840 px).
Put them in `app/src/main/play/listings/en-US/graphics/phone-screenshots/` as
`1.png`, `2.png`, ... Good ones: Home with a few cards, the share dialog with the
QR code, Friends list.

## Testing before production (personal account)

1. Internal testing: first manual AAB upload (see README).
2. Closed testing: create a track, add at least **12 testers** (Google Group or email
   list), have them opt in from the link and install, and keep them opted in for
   **14 days**.
3. Then apply for production access from the Dashboard.
