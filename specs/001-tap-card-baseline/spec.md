# Feature Specification: Tap Card (baseline, version 2.0.1)

**Feature Branch**: `001-tap-card-baseline`

**Created**: 2026-11-30

**Status**: Implemented (baseline of the existing product)

**Input**: User description: "Install Spec Kit and use it on Tap Card." With no new feature named, this
spec records what Tap Card does today, so later features are specified against it.

## User Scenarios & Testing *(mandatory)*

The **owner** is a car salesperson who shares a digital business card. A **customer** is anyone who
receives it. The owner uses an Android phone with the Tap Card app; customers use any phone.

### User Story 1 - Share my card by tapping phones (Priority: P1)

The owner opens Tap Card, chooses the customer's language and holds the back of their phone against
the customer's phone. The customer's phone offers to save the owner's contact, or opens the owner's
card page.

**Why this priority**: it is the reason the product exists: a business card in one tap.

**Independent Test**: with the owner's details filled in, tap an Android phone and an iPhone; each
shows the owner's contact or card within a few seconds, without installing anything.

**Acceptance Scenarios**:

1. **Given** the owner's details are saved and the Tap phones screen is open, **When** an Android phone
   touches the back of the owner's phone, **Then** it offers to save the owner's contact (or opens the
   card page, if the owner chose that) and the owner's screen confirms the card was read.
2. **Given** the same, **When** an iPhone (XS or newer) touches it, **Then** the iPhone shows a banner
   that opens the owner's card page.
3. **Given** the owner's phone cannot send by tap (for example many Xiaomi phones), **When** a tap reaches
   nothing, **Then** the Tap phones screen explains the limit and points to the QR code or an NFC sticker.

---

### User Story 2 - Share my card by QR code or NFC sticker (Priority: P1)

The owner shows a full-screen QR code, or programs a cheap NFC sticker once; the customer scans or
taps it and gets the same card.

**Why this priority**: it works with every phone, including phones that cannot send by tap.

**Independent Test**: scan the QR code with an iPhone and an Android camera; tap a programmed sticker.

**Acceptance Scenarios**:

1. **Given** the owner opens Show QR, **When** a customer scans it, **Then** the card page opens.
2. **Given** a blank sticker, **When** the owner writes it from the website on Android, **Then** any phone
   that taps the sticker opens the card page.

---

### User Story 3 - The customer gets my card in their language (Priority: P2)

Before sharing, the owner picks Slovak or English. The customer's card page, saved contact and QR
screen text are in that language.

**Why this priority**: the owner sells to Slovak and international customers.

**Independent Test**: share once in each language and compare job title, buttons and saved contact.

**Acceptance Scenarios**:

1. **Given** Slovak is chosen, **When** the customer opens the card, **Then** job title, bio, address,
   opening hours and all buttons are in Slovak ("Volať", "Uložiť kontakt").
2. **Given** a Slovak field is empty, **When** sharing in Slovak, **Then** the English text is used.

---

### User Story 4 - Customers can reach me and leave their contact (Priority: P2)

The card page offers one-tap Call, WhatsApp or Message, Email, Directions and LinkedIn, a "Book a test
drive" button, opening hours, and a "Leave me your contact" form that sends the customer's name and
number to the owner.

**Why this priority**: turns a shared card into a sales lead.

**Independent Test**: open a shared card, fill the form, send it by WhatsApp, SMS or email; the owner
receives the customer's name and number.

**Acceptance Scenarios**:

1. **Given** a card page, **When** the customer fills name and phone and taps "Send on WhatsApp",
   **Then** WhatsApp opens to the owner's number with the customer's details as the message.
2. **Given** the form has no name, or neither phone nor email, **When** sending, **Then** nothing is sent
   and the customer is asked to complete it.

---

### User Story 5 - Look and feel I control (Priority: P3)

The owner picks a card colour, adds a logo and photo, and chooses Light, Dark or Auto appearance. The
layout fits any phone width.

**Why this priority**: presentation matters, but sharing works without it.

**Independent Test**: change colour, logo and appearance; check a 320 px-wide phone for sideways scrolling.

**Acceptance Scenarios**:

1. **Given** a dark card colour and a logo, **When** viewing the card, **Then** the logo is light on the
   owner's card and shown on a white label on the customer's card page.
2. **Given** the owner chooses Dark, **When** reopening the app, **Then** it stays dark, system bars included.

---

### User Story 6 - Always the latest version, one tap to share (Priority: P3)

The app updates itself from new releases, and a Quick Settings tile or app-icon shortcut opens Tap
phones or Show QR directly.

**Why this priority**: convenience; saves time in front of a customer.

**Independent Test**: publish a newer version; open the app; it updates. Tap the tile; Tap phones opens.

**Acceptance Scenarios**:

1. **Given** a newer version is published and automatic updates are on, **When** the owner opens the
   app, **Then** it downloads and installs the update (Android may ask once for permission).
2. **Given** the tile is added, **When** the owner taps it, **Then** the Tap phones screen opens.

### Edge Cases

- Two Android phones both try to read each other: the sharing phone stops reading while Tap phones is open.
- The customer's phone does not accept a contact sent by tap: the second item in the tap (the card link)
  still opens the card page.
- No internet on either phone: tap and QR still carry the contact; the card page needs no server.
- A card link longer than an NTAG215 sticker holds: the editor warns; the QR code still works.
- Links shared by older versions: still open, in English if they carry no language.
- The website opened on Android instead of the app: it says tapping works only in the app and links to it.
- Photo or logo link unreachable: the card shows initials and no logo, without errors.

## Requirements *(mandatory)*

### Functional Requirements

**Card and privacy**
- **FR-001**: The owner MUST be able to enter name, company, phone, email, website, LinkedIn, Instagram,
  WhatsApp availability, test-drive link, photo link, logo link, card colour and, in Slovak and English,
  job title, short bio, address and opening hours.
- **FR-002**: The card's details MUST be carried inside the shared link, tap or QR code; nothing the owner
  types is sent to a server.
- **FR-003**: Entered details MUST be remembered on the owner's phone between uses and across app updates.

**Sharing**
- **FR-004**: The app MUST let the owner share by tapping phones; while doing so, the owner's phone MUST
  only send (not read) and show live status: ready, connected, card read, or why it failed.
- **FR-005**: By default a tap MUST deliver the contact first and the card link second; the owner MUST be
  able to switch to sending only the card link.
- **FR-006**: The owner MUST be able to show a full-screen QR code, copy or share the link, write the link
  to an NFC sticker (website on Android), and save their own contact.
- **FR-007**: The website MUST work as a home-screen web app and offline, and on Android MUST point
  owners to the app for tapping.

**Customer experience**
- **FR-008**: The customer MUST receive the card in the language the owner chose (Slovak or English),
  including page text, buttons, saved contact and QR screen text.
- **FR-009**: The card page MUST offer one-tap Call, WhatsApp (when enabled) or Message, Email,
  Directions (when an address is set) and LinkedIn, plus Save contact always visible.
- **FR-010**: The saved contact MUST include name, company, job title, phone, email, links, address,
  note, opening hours and, when available, the photo itself.
- **FR-011**: The card page MUST offer "Leave me your contact": name plus phone or email, sent to the
  owner by WhatsApp, SMS or email.
- **FR-012**: When a test-drive link is set, the card page MUST show a "Book a test drive" button.

**Appearance and convenience**
- **FR-013**: The owner MUST be able to choose Auto, Light or Dark; system bars MUST match the screen.
- **FR-014**: Every screen MUST fit phone widths from 280 px to 430 px, with normal or enlarged text,
  without sideways scrolling.
- **FR-015**: The app MUST offer a Quick Settings tile and app-icon shortcuts for Tap phones and Show QR.
- **FR-016**: The app MUST check for new versions when opened and install them, automatically or on a
  tap, as the owner chooses; updates MUST keep the owner's details.

### Key Entities

- **Card**: the owner's details (FR-001), held on the owner's phone; language-specific fields in pairs.
- **Shared card**: one language version of the card, packed into a link, tap message or QR code.
- **Lead**: a customer's name, phone or email and message, sent to the owner from the card page.
- **Release**: a published app version that the app's updater can find and install.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A customer receives the owner's contact within 3 seconds of a tap, with nothing to install.
- **SC-002**: Sharing works with current iPhones and Android phones by at least one of: tap, QR code, sticker.
- **SC-003**: 100% of customer-visible text is available in Slovak and English.
- **SC-004**: No screen scrolls sideways at any phone width from 280 px to 430 px.
- **SC-005**: A customer can send their contact to the owner in under 30 seconds.
- **SC-006**: Installing an update never loses the owner's details.

## Assumptions

- The owner shares from an Android phone that supports NFC card emulation (Samsung, Pixel and most
  others); many Xiaomi phones can receive but not send by tap.
- Customers' phones have NFC on (always on for iPhones) or a camera for the QR code.
- The card website is hosted on the owner's GitHub Pages; photos and logos the owner wants are
  published there too.
- Contacts sent by tap are accepted by most Android contacts apps; where not, the card link is used.
- The app is installed outside the Play Store, so Android asks once to allow installs and updates.
