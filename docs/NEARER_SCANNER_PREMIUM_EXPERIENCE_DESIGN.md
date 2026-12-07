# NeaRer Scanner — Premium, Friendly Experience Design

**Status:** implementation guide for the premium multi-purpose Scanner workspace.  
**Product promise:** One phone. Many possibilities.  
**Hard constraints:** offline-first, no cloud dependency, no AI in the first release, phone hardware only, plain-language guidance, honest capability labels.

## Product identity

NeaRer Scanner is a multi-purpose scanning workspace. Health is a featured department, not the whole product. The workspace must preserve and connect all eleven departments: Health; Documents; Objects and products; Nature; Vehicles and machines; Space and measurement; Sound; Learning; Fashion and materials; Art and collectibles; Human interaction.

The experience should feel like one well-made product, not a collection of unrelated mini-apps. Every department uses the same visual language and the same predictable journey: welcome → explain → prepare → guide → capture → review → result → optional save.

## Visual direction

- Deep royal navy surfaces, restrained warm gold emphasis, and mint only for genuinely positive/ready states.
- Use clear Android-friendly typography, short headings, readable body copy, generous spacing and rounded surfaces.
- Avoid dense technical dashboards, excessive uppercase labels, large blocks of blue, flashing alerts, or decorative motion that competes with instructions.
- Use gentle purposeful motion: a slow breathing/orbit accent on the landing hero, subtle transitions between stages, and visible progress. Respect reduced-motion/accessibility settings when the app's motion policy is introduced.
- Every action must have a clear verb. Prefer “Scan pages”, “Read a code”, “Start health examination”, “Save privately” and “Try again” over technical labels.
- Keep tap targets comfortable and ensure colour is never the only way status is communicated.

## Scanner home

The home screen opens with a short promise and an explanation that tools work on the phone. A featured Health card reads “Your health, understood.” and leads into the guided self-check workspace. It is visually prominent but must not hide the other Scanner departments.

Two practical quick actions reduce navigation for common tasks: document capture and QR/barcode reading. A search field filters the full catalogue by department name or description. The complete catalogue remains visible below, with each department showing a short title, simple status label and one-line identity.

Recent activity is compact and secondary. It must never expose health photos, private health notes, raw QR contents or other sensitive payloads. Users can remove one entry or clear the list.

## Department detail

Each department detail screen explains:
1. What it helps the user do.
2. What the phone actually reads or captures.
3. Whether the feature is ready offline, guided, still in development, or awaiting validation.
4. One clear primary action.
5. What the result cannot tell the user.

Do not use “available” for a theoretical capability. The status comes from the real implementation and validation state. Planned recognition must not be presented as working.

## Health experience

Health opens with the reassurance “Your health, understood.” Use calm, caring language and let the person choose what they want to check. Make it feel like a guided appointment without pretending that a clinician or medical device is present.

The guided face/body flow is an additional capture route, not a replacement for all the previously planned health tools. Preserve separate guided routes for face and skin, eyes, mouth, wounds/visible changes, movement, breathing, symptoms, pulse experiments, cough/voice capture and private records.

A guide presents one instruction at a time. It explains what to do, why it is being asked, how to position the phone, and how to repeat or pause. The camera guide uses a gentle alignment frame and capture-quality checks for lighting, focus and movement. Never record continuously in the background. Ask for camera or microphone permission only when the user starts the relevant tool.

Health outputs must separate:
- **What the phone observed** — the visible or recorded signal.
- **Capture quality** — whether the input was clear enough to interpret.
- **What this may mean** — only when supported by an appropriately validated method.
- **What it cannot tell you** — plain-language limits and when a professional check is needed.

A normal or inconclusive phone result is never proof that a person is healthy. Camera pulse remains experimental until validated on target devices. No phone-only blood pressure, oxygen saturation, glucose, malaria, HIV, ECG, internal-organ imaging or unsupported diagnosis claims.

Health images, audio and notes remain in protected local storage and are saved only with clear user intent. Health records are separate from general Scanner history. Provide clear review and delete actions. No cloud upload, hidden sharing, advertising use or model-training use.

## All-department experience map

| Department | Friendly entry wording | Current capability boundary |
|---|---|---|
| Health | “Your health, understood.” | Guided observations and manual breathing count; experimental measurements clearly labelled |
| Documents | “Turn paper into a PDF.” | Multi-page capture, crop, clean-up, ordering and PDF export |
| Objects and products | “Read a code in seconds.” | Offline QR and supported barcode decoding; personal notes, not automatic object identity |
| Nature | “Keep a field note.” | User-created observations; no automatic species or disease identification |
| Vehicles and machines | “Listen and keep a record.” | Rough sound reading and user notes; no mechanical fault diagnosis |
| Space and measurement | “Estimate a size.” | User-measured reference-based estimate; not precision measurement |
| Sound | “Listen more closely.” | Rough local sound level and pitch; not a calibrated meter |
| Learning | “Capture and organise what you learn.” | Document capture and personal notes; no broad AI equation interpretation |
| Fashion and materials | “Explore colours in a photo.” | Common colour sampling; no exact fabric/material identification |
| Art and collectibles | “Build a personal collection.” | Photo colour sampling and personal condition notes; no authenticity or valuation |
| Human interaction | “Explore movement.” | Phone accelerometer readings; no emotion, intent or health inference |

## Accessibility and friendly recovery

- Use everyday language and short sentences.
- Provide text equivalents for voice instructions; repeat must always be available.
- Explain permission requests before the system dialog appears.
- Make pause, resume, back, retake and cancel predictable.
- If a capture is blurry, too dark, interrupted or unsupported, explain how to improve it without blaming the user.
- Never silently discard a capture or silently save sensitive material.
- Show empty states that teach the next step instead of looking broken.
- Use progress that reflects real work; never fake a percentage or claim a result is ready before processing finishes.

## Engineering acceptance checklist

- [ ] Main Scanner home presents Health prominently while keeping all eleven departments discoverable.
- [ ] Search filters the department catalogue without hiding departments permanently.
- [ ] Quick actions open existing document and code-reader flows.
- [ ] Department detail copy matches actual capability and availability.
- [ ] Health remains separate from general Scanner activity history.
- [ ] No network or cloud dependency is introduced.
- [ ] No AI model or unsupported medical claim is introduced.
- [ ] Camera/microphone permissions remain just-in-time.
- [ ] Existing document, QR/barcode, colour, sound, motion, measurement and notes flows remain reachable.
- [ ] JVM tests and Android validation pass on the exact proposed commit.
- [ ] Visual and performance acceptance on real Android phones remains a separate required step; CI is not a substitute.
