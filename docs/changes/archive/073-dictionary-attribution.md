# 073 Dictionary attribution in the app · settings · S

Goal: The open-source notices show the attribution lines that come with the bundled dictionaries.
Depends on: settings/R6 (008), release/R10 (015)
Out of scope: the dictionaries themselves; the notices of the other components; the page's layout beyond the new lines; version bump and release.
Verify: local (needs: KVM emulator, for the captures)

Gap (008, 010), found in an audit of `main`. `app/dictionary-sources/NOTICE`, the file that comes with the word lists, has two lines of its own besides the license text:
- `Copyright (c) 2008, The Android Open Source Project`
- `Includes Dictionaries © Lexiteria LLC.  Used by permission.`

The app lists only "AOSP LatinIME word list (en)" and "(es)" with "Apache-2.0", and `NoticesTest` checks the lines only in the repo's file. Read in the code. Owner decision (2026-12-28): show them.

## Requirements

MODIFIED settings/R6 About: adds "Each bundled dictionary's entry also shows the attribution lines of the NOTICE that came with it, word for word and in their original language." Rest unchanged.
- AC1 to AC3 unchanged.
- AC4 Every dictionary entry of the notices asset → carries both lines, equal to those in `app/dictionary-sources/NOTICE` (runs of spaces count as one); a line changed or missing in either → the test names it; fails on the parent commit · test: app/src/test/kotlin/io/github/acdc14/lino/settings/NoticesTest.kt "dictionaries carry their attribution"
- AC5 Notices page, en and es → both lines shown under each dictionary, in English in both; an entry without attribution looks as before · test: app/src/test/kotlin/io/github/acdc14/lino/settings/SettingsScreenTest.kt "notices show the dictionary attribution"
- AC6 Captures at 360 dp, light and dark, en and es, font scale 1.0 and 2.0 → lines whole, wrapping, nothing clipped · manual: `.evidence/073/`

## Lenses
security ✗ static text · ui ✓ · data ✗ a read-only asset · performance ✗ · ops ✗ · testing ✓

## Assumptions
- Place → under the dictionary's name, before its license, in the page's secondary text style. Alternative: a separate section with the whole NOTICE, longer and mostly a repeat of the Apache-2.0 text already there.
- The lines aren't translated: they are quoted.
- Both lines go on both dictionaries: the NOTICE doesn't say which list each one is about.
- Whether anything else is needed to meet the licenses is a legal question for the owner; this change only shows the text.
- ui: TalkBack → read as part of the entry. States, motion, navigation → none new. No mockup.
- testing: levels → JVM test on the asset and Robolectric on the page. Failure case → AC4.
- testing: Verify scenario → emulator: About, notices, in both languages and themes.

## Plan
1. `notices.json`: an optional `attribution` list per component, read by `Notices`; both lines on both dictionaries.
2. `NoticesPage`: the lines between the name and the license, in the entry's secondary style.
- Tests: AC4 `NoticesTest`, AC5 `SettingsScreenTest` in en and es, AC6 `NoticesCaptureE2ETest`.
- Risks: none of note; an entry without the list stays as it is.

## Result
- Approved: in session, 2026-12-28
- Spec recheck: 2026-12-30 · still right
- Regression: with the notices asset of before, the three tests of AC4 and AC5 fail
- Verify: emulator API 36, notices page at 360 dp, light and dark, en and es, font scale 1.0 and 2.0: both lines whole under each dictionary, wrapping, nothing clipped · AC6 captures taken, 8
- Review: ui PASS · both lines whole and wrapping under each dictionary, in the secondary style, read as part of the entry
- Review: testing PASS · broke AC4 (one word of one line in one dictionary) and AC5 (lines not shown), each caught by its tests; the order of the lines and the license is checked only in the captures
