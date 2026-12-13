# Feature Parity & Gating (Untis Mobile vs UntisPlus)

Date: 2026-12-13 (local audit)  
Branch: `dev`  
Official reference APK: pulled from the test device (`com.grupet.web.app`, base.apk). Evidence below is from the official APK strings/resources and its decompiled code, plus UntisPlus code.

## 1. Official Untis Mobile features observed (from APK resources/strings)

Confirmed by resource/string names in official APK (`resources.arsc` / dex strings):

- **Auth/account**
  - QR code scanner login (`QrCodeScannerActivity`).
  - Two-factor authentication (login 2FA strings).
  - Change password (`ChangePasswordFragment`, old/new password).
  - Reset/forgot password (`ResetPasswordActivity/Fragment/Screen`).
  - Profile-based flows (`profile`, widget profile selection, etc.).
- **Timetable / lessons**
  - Timetable with lesson details, exams, homework, lesson info.
  - Online lesson / video link join from period (`calendarPeriodOnlineLesson*`, `notification...videolink`).
  - Substitution planning/request flows (`substitution_request`, `substitution_planning`).
- **Absences / class register**
  - My/teacher absences (list/detail/add/update, absence reasons).
  - Student absences (detail, absence reason, absence note, excuse status).
  - Add student absence flow.
  - Class register entries/events (`infoCenter_noClassRegisterEventsDescription_text`, class-register related actions).
- **Info center / communication**
  - Messages.
  - Read confirmation for messages (`ReadConfirmation*`, `message_read_confirmation_by_someone`, confirm send to parents/students).
  - Contact hours / office hours with registration + filter/detail (`DashboardContactHour*`, registration/unregister).
  - Parent day / appointments (`DashboardParentDay*`, appointment items).
- **Other**
  - Support contact (`activity_support_contact_*`).
  - Widgets/timetable widgets.
  - Notifications (including online lesson/video link).

Not fully enumerated (APK is obfuscated/minified): exact server-side entitlement names. The UI/resource names above are concrete evidence that these features exist in official app.

## 2. UntisPlus current feature inventory (code/routes)

Routes/screens (`app/src/main/java/com/deelabs/untisplus/ui/navigation/AppRoutes.kt`):
- Timetable (`Timetable(type,id)`), element picker (class/teacher/room), personal timetable, bookmarks, custom links.
- Login: school search, data input, SSO, QR/profile update/anonymous/demo flows (login code paths).
- Info Center: Messages, Events (homework/exams), Absences, Office Hours.
- Room Finder.
- Teacher Absences (UntisPlus report).
- Parents' Day (official `getPDayAppointments`, `R_PARENTSDAY`).
- Substitution Requests (official direct `api/v2` ask-teacher list + accept/decline).
- Student Absences (teacher tool).
- Class Register (teacher tool).
- Settings: General, Styling, Timetable, Notifications, About (+ Calendar subscriptions, Imported calendars, Change subscriptions sub-screens).

Other implemented features:
- Homework done flag (UntisPlus/proxy capability), absence note (UntisPlus/proxy capability).
- Own-absence create/edit (reason picker, `submitOwnAbsence2017`) and excuse-status edit (`submitExcuse2017`), gated by `W_OWN_ABSENCE`/`W_OWN_ABSENCEREASON`/`W_EXCUSE`.
- Account settings: current account/switch, change password (official REST), contact support (official form), plus login password reset.
- Message inbox plus sent/drafts, attachment metadata/dialog, read-confirmation and recipient display.
- Substitution requests: list of ask-teacher requests with accept/decline (school direct planning API).
- Timetable change notifications/subscriptions (UntisPlus), calendar subscriptions (UntisPlus).
- First-lesson notification, break notification, wake-up alarm (real alarm), event reminders, info-center message notifications.
- Widgets.
- Auto-mute (device/permission dependent).
- Export logs, update check, proxy diagnostics/capabilities dialog.
- Lesson indicators for homework/exam/info (bottom-right).

## 3. Gaps / missed features vs official Untis (priority-ordered)

### High-value missing (user-visible)
1. **Account management/settings** — *mostly done*: settings shows the current account + switch/add account, change password (official REST endpoint) and contact support (official form). Login has "Forgot password?" (`requestPasswordReset`). 2FA input already existed at login; no separate 2FA management screen.
2. **Message read-confirmation workflow** — *display done, actions blocked*: read-confirmation state, recipients and attachment metadata are displayed from the messenger API. Reply/delete/confirm-read cannot be performed because the messenger REST spec only exposes GET endpoints. Buttons are shown disabled with "Not available in this app yet".
3. **Online lesson / video link surfacing** — still missing: official shows online lesson join/video link in period details/notification. UntisPlus does not expose a first-class online-lesson/video-link action.
4. **Absence reason / excuse-status / sick-note submission flow** — *done for own absences*: add/edit with reason picker, excuse dialog, and optimistic updates, gated by `W_OWN_ABSENCE`/`W_OWN_ABSENCEREASON`/`W_EXCUSE`.
5. **Parent day / appointments module** — *done*: `getPDayAppointments` screen, drawer entry gated by `R_PARENTSDAY`.
6. **Substitution planning/request module** — *request half done*: ask-teacher request list + accept/decline from the direct school `api/v2` module. Creating full substitution plans has no confirmed endpoint and remains unsupported.
7. **Support/contact in-app entry** — *done*: settings opens the official WebUntis support form with a fresh auth token.

### Medium / already partial
- **Contact hours**: UntisPlus has Office Hours page (Info Center) with registration support in code; parity/UX may differ from official.
- **Teacher absences**: UntisPlus has report view (UntisPlus/proxy). Official also has “my teacher absences” add/detail/update flows.
- **Class register/student absences teacher tools**: present and gated by `Right.CLASSREGISTER` only, without a hard teacher/parent block (see gating). Official naming/flows differ.
- **Widgets**: present but need polish (user-priority).
- **Notifications**: UntisPlus has more local custom alarms; official has Untis-native push/read-confirmation related behavior.

## 4. How UntisPlus decides what to show (current logic, code evidence)

### Account/role model
- `UserData` (`api/src/commonMain/kotlin/.../model/untis/UserData.kt`):
  - `elemType` / `elemId` identify the logged-in element.
  - `children` and `klassenIds` provide fallback/guardian context.
  - `isParentAccount()` = has children AND no usable own period element (`PARENT`/`LEGAL_GUARDIAN` not usable).
  - `getUsablePeriodElement()` excludes guardian/parent element types.

### Rights (Untis permissions)
- `Right` enum (`api/src/commonMain/kotlin/.../model/untis/enumeration/Right.kt`): `R_MY_ABSENCES`, `R_OFFICEHOURS`, `W_OWN_ABSENCE`, `W_OWN_ABSENCEREASON`, `R_EXCUSE`, `W_EXCUSE`, `R_PARENTSDAY`, `CLASSREGISTER`, `MESSENGER`, `UNKNOWN`.
- Rights come from Untis `UserData.rights` and gate some features. Unknown server values decode to `Right.UNKNOWN` (custom `RightSerializer`) so a new school entitlement never breaks login.

### UntisPlus/proxy capability model
- `ProxyRepository` (`shared/src/commonMain/kotlin/.../data/repository/ProxyRepository.kt`):
  - `isUntisPlusSupported`: login-time `/me` compatibility snapshot (cached). If checked+supported => true; checked+unsupported => false; not checked yet but proxy configured => fallback true (avoid hiding before probe).
  - `hasCapability(vararg keys)`: per-feature gate. If `/me` reports capabilities, matching key must be effective. If capability key unknown/older proxy, falls back to general UntisPlus support. Also accepts effective-key list.
  - Feature flags: `canUseCalendar`, `canUseTimetableChanges`, `canUseHomeworkFlags`, `canUseAbsenceNotes`, `canUseTeacherAbsences` (currently = UntisPlus supported; key names vary).

### Drawer/sidebar (`TimetableDrawerViewModel` + `Drawer.kt`)
- Always shown: Classes/Teachers/Rooms selectors, Info Center, Free Rooms, Settings.
- Personal timetable shortcut: shown for non-parent; for parent only when personal timetable configured (`showPersonalTimetable`).
- Student Absences + Class Register (`showClassTools`): `Right.CLASSREGISTER` present (no hard `isParent`/TEACHER elemType block; right-driven for mixed school setups).
- Teacher Absences: shown when not parent AND proxy reports teacher-absences supported AND UntisPlus supported (`canUseTeacherAbsences`).
- Parents' Day: shown when `R_PARENTSDAY` is granted.
- Substitution Requests: probed for teacher/class-register accounts; the drawer entry appears only when the planning module returns requests.
- Custom links: shown when configured.

### Info Center (`InfoCenterViewModel`)
- Parent account: can select child; personal/child timetables used for child-scoped data.
- Absences tab visibility: `R_MY_ABSENCES` (no `isParent` override).
- Office hours tab visibility: `R_OFFICEHOURS` (no `isParent` override).
- Messages/events/absences data loaded per account/child context; absence-note editing only when `canUseAbsenceNotes`; homework done toggle only when `canUseHomeworkFlags`.
- Absence actions: add `W_OWN_ABSENCE`, reason `W_OWN_ABSENCEREASON`, excuse edit `W_EXCUSE`.

### Account (`SettingsScreenViewModel` / login)
- Change password when the account is non-anonymous and has a REST endpoint (`POST /view/v1/profile/password`).
- Contact support when non-anonymous (`https://support-form.webuntis.com?token=…`).
- Password reset from login (`requestPasswordReset`), school/API URL resolved from the login form.

### Settings (`SettingsScreenViewModel` / fragments)
- Calendar subscription UI: only when `canUseCalendar`.
- Timetable change notification/subscription UI: only when `canUseTimetableChanges`.
- Proxy status/capabilities dialogs: only when proxy/UntisPlus available.
- Auto-mute category: only when device/service supported + permission flow.

### Other gating
- Timetable/profile behavior uses `UserData.getUsablePeriodElement()`/parent-child fallback.
- Notifications only scheduled when enabled and relevant data exists.

## 5. "Steal-worthy" gating logic (recommended)

Based on official feature surface + UntisPlus constraints:

1. **Centralize feature visibility in one policy** (single source of truth), inputs:
   - account role/type (`elemType`, parent/guardian, student, teacher, staff),
   - Untis rights (`Right`),
   - UntisPlus `/me` support + per-capability effective flags,
   - local data availability (children, configured personal timetable),
   - device capability/permissions (notifications, exact alarms, auto-mute).
2. **Prefer capability/right-driven hiding over hardcoded role-only rules** where API can prove access:
   - Teacher absences: allow by UntisPlus+proxy support/rights evidence, not `TEACHER` elemType alone (already fixed).
   - Class register/student absences: keep `CLASSREGISTER` right; consider also allowing when API explicitly grants equivalent capability.
3. **Show disabled-with-reason for discoverability (optional)**: instead of hiding everything, for some settings show “Not available for this account/API”.
4. **Separate “account type” from “permissions”**: parent/guardian is a relationship/view mode; permissions can still vary.
5. **Gate by endpoint capability, not by app version**: keep `/me` probe + per-feature capability map with safe fallback when key unknown.
6. **Document every gate** (this file) whenever a feature is added/hidden.

## 6. Message system deep dive (UntisPlus current)

### Data sources / APIs
- **Messages of Day (MoD)**: Untis JSON-RPC `getMessages` via `api.client.MessagesApi.getMessagesOfDay(...)` (`api/src/commonMain/kotlin/com/deelabs/untisplus/api/client/MessagesApi.kt`). Model: `MessageOfDay(id, subject, body, attachments[])` (`api/src/commonMain/kotlin/com/deelabs/untisplus/api/model/untis/MessageOfDay.kt`, `Attachment.kt`).
- **Messenger messages**: Untis REST messenger API via `com.deelabs.untisplus.api.rest.MessagesApi` (external API dependency, not in this repo source). Accessed by `DefaultMessagesApiFactory` (`app/src/main/java/com/deelabs/untisplus/modules/RestApiClientModule.kt`).
  - Auth: bearer token from `UserDataApi.getAuthToken(user.jsonRpcApiUrl, user.user, user.key)` before use; token is set on the REST client (`TODO` in code: only fetch when missing/expired).
  - Transport: Ktor client per user (`keyedLazy` by current user id), cookie storage installed, JSON content negotiation, retries on server errors/exceptions (3x, exponential), response validation maps REST error body to `UntisRestApiException`.

### Repository/cache
`UntisMessagesRepository` (`app/src/main/java/com/deelabs/untisplus/data/repository/MessagesRepository.kt`):
- `messageSource()` -> `getMessage(id)` cached at `cache/messenger/message` (per id, `CachedSource<Long, Message>`).
- `messagesSource()` -> `getMessages()` cached at `cache/messenger/messages` (`MessagesResponse`).
- `messagesSentSource()` -> `getMessagesSent().sentMessages` cached at `cache/messenger/messagesSent`.
- `messagesDraftsSource()` -> `getMessagesDrafts().draftMessages` cached at `cache/messenger/messagesDrafts`.
All use `DiskCache` + `TimeProvider`.

### Domain/use-case behavior
`GetMessagesUseCaseImpl` (`app/src/main/java/com/deelabs/untisplus/domain/GetMessagesUseCase.kt`):
- Inbox list: `messagesSource().get(Unit, FromCache.CACHED_THEN_LOAD, maxAge=1h, additionalKey=userId)`.
- Combines inbox as `(incomingMessages ?: emptyList()) + (readConfirmationMessages ?: emptyList())` (read-confirmation messages are merged into the same list).
- Single message detail: `messageSource().get(id, FromCache.IF_HAVE, maxAge=1h, additionalKey=userId)`.
- Exposes `Result` via `catch`.

### UI behavior
`InfoCenterViewModel` (`app/src/main/java/com/deelabs/untisplus/ui/pages/infocenter/InfoCenterViewModel.kt`) / `InfoCenterMessages` (`fragments/Messages.kt`):
- `messagesState` combines `getMessagesOfDay()` and `getMessages()`; for anonymous users messenger messages are replaced by empty success.
- On each refresh, builds notification entries from MoD + messenger messages and passes to `InfoCenterNotificationController.onMessagesRefreshed(userId, entries)`.
- Renders MoD cards (subject/body/attachments; attachment dialog supported).
- Renders messenger message previews (subject, contentPreview, sender name/image, sent time, read/unread style).
- Message detail: clicking loads full message by id (`getMessages(id)`), shows `content` as HTML; loading uses placeholder.
- **Inbox / Sent / Drafts** tabs: uses `messagesSource`/`messagesSentSource`/`messagesDraftsSource`.
- **Read confirmation / recipients / attachments** are displayed from the message API flags (`readConfirmation*`, recipients, `hasAttachments` + attachment dialog).
- **Reply/delete/confirm-read actions are unavailable:** the messenger REST spec only exposes GET endpoints. Buttons are shown disabled with "Not available in this app yet"; handlers only dismiss the selection.

### Notifications
`InfoCenterNotificationDiffer` (`app/src/main/java/com/deelabs/untisplus/notifications/InfoCenterNotificationDiffer.kt`):
- Entry keys: `message:<id>` and `motd:<id>`.
- Signature includes relevant content fields (subject/preview/content/revoked for messenger; subject/body for MoD), length-prefixed.
- First observed refresh primes baseline (`initialized=false` => no spam for old messages); later refresh emits only new/changed signatures.
- Wired by `InfoCenterViewModel` and settings (`infocenterMessageNotifications`).

### Gating / visibility (messages)
- Info Center is always visible in drawer.
- Messenger fetch is skipped for `anonymous` users.
- Messages-of-day are fetched regardless of messenger rights (Untis JSON-RPC).
- `Right.MESSENGER` exists in model but is **not currently used** to gate the messages tab/UI; this is a parity/gating gap/risk. Current behavior is intentionally permissive (fetch messenger for non-anonymous users, always show MoD) to avoid hiding messages on schools with inconsistent rights reporting.

## 7. How official Untis app decides what to show / allow (evidence-based)

### What can be proven from APK strings/resources
Official app contains dedicated screens/flows for role/permission-sensitive modules:
- Read confirmations (`ReadConfirmation*`, `message_read_confirmation_by_someone`, parents/students recipients) => message actions depend on message type/permissions.
- Contact hours (`DashboardContactHour*`, registration/unregister/filter) => shown when contact-hour module/data available.
- Parent days/appointments (`DashboardParentDay*`) => likely parent/student-module/permission driven.
- Teacher absences / student absences / absence reason / excuse status / add-student-absence => attendance permissions/workflows.
- Class register/substitution planning => teacher/staff permissions.
- Change/reset password, 2FA, QR scan => account/auth capabilities.

### Inference (consistent with Untis data model used by UntisPlus)
The official app likely decides visibility by combining:
1. **Authenticated user role/profile** (student/teacher/parent/legal guardian; selected child/profile context).
2. **Server-provided rights/permissions** (same concept as `UserData.rights` / `Right` enum).
3. **Module/data availability** (endpoint returns data / module enabled for school/account).
4. **Entity capabilities** (e.g. message allows reply/delete/read-confirmation; lesson has online link; absence editable).
5. **Local feature flags/build/config** (not visible from static strings alone).

### Mapping to UntisPlus (what to steal)
- Use `UserData.rights` as primary gate for Untis-native modules (MESSENGER, OFFICEHOURS, R_MY_ABSENCES, CLASSREGISTER, W/R absence/excuse rights, R_PARENTSDAY).
- Use `elemType`/parent-account only for role-specific views (guardian child picker), not as a blanket permission block.
- Use UntisPlus `/me` capability/effective for proxy-only features.
- Add per-item action gating (message: can reply/delete/confirm-read/has attachments; absence: can set reason/note/excuse) from API fields, not just screen-level gates.

## 8. Evidence notes (official APK)

Examples of official strings/resources observed:
- Password/account: `ChangePasswordFragment`, `ResetPasswordActivity/Fragment/Screen`, `oldPassword/newPassword`, `twoFactorAuthentication`.
- Read confirmation: `ReadConfirmationViewModel`, `ReadConfirmationRecipientsFragment`, `message_read_confirmation_by_someone`.
- Contact hours: `DashboardContactHour*`, `tutorial_contactHourRegistrationDescription_text`.
- Parent days: `DashboardParentDay*`, `item_dashboard_parentday_appointment*`.
- Online lesson: `calendarFragmentPeriodAttendOnlineLesson*`, `notification_lock_screen_collapsed_icon_videolink`.
- Absence flows: `my_teacher_absences*`, `AddTeacherAbsence*`, `absenceReason`, `excuseStatus`, `AddStudentAbsence*`.
- Substitution: `substitution_request_detail`, `substitution_planning`.

These confirm feature existence. Internal decision code and the direct
substitution-planning endpoints were later decompiled with `jadx` (see §7/§9).

## 9. Substitution planning deep dive (official direct API)

The official app uses a direct school API for teacher substitution planning, not the UntisPlus proxy. Sources: decompiled `SubstitutionPlanningApiService` (`bpn.java`), `bon.java`, `rpn.java`, `Profile.getSpUrl`, and the `substitutionplanning` DTOs.

### Endpoints
- `GET {schoolOrigin}/api/v2/view/ask-teacher-requests-view` → `AskTeacherViewDto { substitutionRequests[] }`.
- `POST {schoolOrigin}/api/v2/periods/{id}/changes/ask-teacher/teacher/accept`.
- `POST {schoolOrigin}/api/v2/periods/{id}/changes/ask-teacher/teacher/decline`.
- `GET {schoolOrigin}/api/v2/view/teacher-absences` → `PeriodGroupCollectionDto` (teacher's own absences; not yet wired).
- WU REST teacher absences: `GET/POST/PUT/DELETE {schoolOrigin}/WebUntis/api/rest/view/v1/teacher-absences[/{id}]` and `/form` (not yet wired).

### Auth / headers
- `Authorization: Bearer <token>` where token comes from JSON-RPC `getAuthToken`.
- `X-TenantID: <URL-encoded school login name>` (applied to every planning call, including WU REST).
- Base URL is the **school origin + `/api/`**, not the proxy and not `/WebUntis`.

### Request id and data
- Accept/decline id = `periodConflict.id`, falling back to `period.wuId` (official `rpn.h/i`).
- Request state: `ACCEPTED, ABORTED, DECLINED, PENDING, EXPIRED, TAKEN` (unknown values tolerated).
- Display fields prefer `periodConflict` (subject, start/end, original teacher, classes, rooms, `askTeacherStats{asked,declined}`), then `period`.

### UntisPlus implementation
- `api` module: `SubstitutionPlanningApi` + `model/untis/substitutionplanning/SubstitutionPlanningModels.kt` (tolerant serializers, unknown state → `UNKNOWN`).
- App: `SubstitutionPlanningRepository` (token + tenant + school-origin resolution), `SubstitutionRequestsViewModel`, `ui/pages/substitutionrequests/SubstitutionRequests.kt`.
- Drawer entry is data-driven: probed only for `TEACHER`/`CLASSREGISTER` accounts, shown when the module returns at least one request.
- **Not implemented:** creating/editing full substitution plans, and the teacher own-absence add/update flow. No confirmed endpoint exists for plan creation; own absences would need the WU REST endpoints above plus the absence-reason master data.

### Why some message actions stay disabled
The messenger OpenAPI spec bundled in this repo exposes only GET operations (messages, sent, drafts, single message, attachments). It defines no reply/delete/confirm-read/attachment-upload calls, so those official actions cannot be implemented without inventing endpoints. They are surfaced as disabled with an explicit reason instead of being silently hidden.

## 10. Release status

The parity work on this branch shipped in `v1.6.0` (versionCode `1060099`). The GitHub release was built from `7729f3ce93ea79beb31a99d48693d797b505fa60` (tag `v1.6.0`); the F-Droid metadata is pinned to the equivalent source commit `606ddf1ae8908fc156846d8aaddb2b789be24fd7`. Remaining unsupported items are full substitution-plan creation, teacher own-absence add/update via WU REST, and the online-lesson/video-link action described above.
