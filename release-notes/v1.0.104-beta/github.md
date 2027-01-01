## Welcome to Spectacled

Spectacled is a family of open, standards-based apps for journals, notes and tasks. Your entries are stored as iCalendar and synced over CalDAV with a server you choose, such as Nextcloud, Radicale or any other CalDAV server. There is no proprietary backend and no account to create: your data stays on your own server.

### Three apps, one family

- **Spectacled Journals**: dated journal entries
- **Spectacled Notes**: free-form notes
- **Spectacled Tasks**: to-dos with status, priority and due dates

All three are available on Android, iOS, Web and Desktop (Windows, macOS, Linux), with the same interface everywhere.

### Features

- Connect to any CalDAV server and browse its collections
- Create, edit and delete entries with summary, description, categories and classification
- Search and filter your entries
- Attachments, inline or linked
- Link entries as parent and child
- Background sync with a local cache, so the apps keep working offline
- Light and dark theme

## Changes during the beta

### What's new
- You can now choose the app language in the appearance settings, independently of your system language, on all platforms. Dates and times keep the formats of your region. On Android 13 and later and on iOS, the choice is the same as the app language in the system settings (#248, #263, #264, #265, #266)
- Web: you can now host the web apps yourself. Every GitHub release includes them as ZIP files, and a self-hosted copy can connect directly to your CalDAV server without a proxy, if the server allows it. When a direct connection fails, the app explains that the server may be blocking requests from the browser (#254)
- On wide screens, you can drag the divider between the list and the open entry, and between your accounts and their folders, to resize both sides. The position is remembered (#251)
- Spectacled is now available in German
- Desktop and Web: alarms now show up as notifications while the app is open; clicking one opens the entry. Alarms missed while the app was closed are shown at the next start. On macOS, notifications appear under the app's own name, with a menu bar icon while the app runs (#233, #240)
- Task notifications now have "Mark done" and "Snooze" buttons on Android and iOS. Snooze reminds you again in 10 minutes; "Mark done" is only offered for tasks in folders you can edit (#231, #232)
- iOS: alarms now show up as notifications at the set time, and tapping one opens the entry (#223)
- The About screen now links to Spectacled on Mastodon
- You can now empty the trashbin of a folder by hand, in all three apps. Entries deleted on this device that have not reached the server yet are removed after the next sync, and the app tells you how many (#280)
- Editing screen: the formatting bar now has buttons for headings and bullet lists, in the summary and the description. Pressing Enter in a list starts the next item, and pressing it on an empty item ends the list. Thanks to @glt248 for contributing this! (#279, #290)
- AI: you can now choose ChatGPT (OpenAI API) as AI provider, next to Claude and a custom endpoint. The model field suggests the known models of the chosen provider, and each provider keeps its own key and model, so switching provider never loses your settings (#301, #303)
- Editing screen: the date and time sheets have a button to switch directly to each other, so you can change the date and the time in one go (#307)
- Linux: the desktop apps are now also available as .rpm packages for Fedora, openSUSE and other distributions that do not use .deb. They are attached to every GitHub release, for x86_64 and aarch64 (#316)
- Notes can now be archived, from the open note or for several selected notes at once. Archived notes move to their own "Archived" section above the trashbin, can be restored at any time, and are not shown in the Android widget (#329)

### Improvements
- The AI provider setting now shows "Disabled" instead of "None" when no provider is chosen
- The divider between the list and the open entry is easier to grab in landscape mode
- When adding an account, a button next to the password field lets you add it right away
- The release notes in the About screen are now shown with proper formatting, with badges for the version and for pre-releases
- Release builds only list release versions in the About screen; beta notes appear only in test builds
- "Sponsor" in the About screen is now called "Donate"
- The About sheet no longer closes by an accidental swipe
- When you reload an account, the app tells you which folders were removed because they no longer exist on the server (#220)
- Editing screen: the action button stays visible while you edit, and is only hidden when the keyboard leaves little room; it also moves up when the formatting bar is shown (#238)
- Desktop and Web: swipe actions on list items, pull to refresh and swiping bottom sheets are now only used on phones and tablets, so they no longer get in the way of mouse use
- Android: new notification icon, based on the Spectacled logo
- Buttons and dialogs that delete something are now styled consistently, so destructive actions are easy to recognize (#280)
- While an account is being added, a progress indicator is shown and the button is blocked, so the account cannot be added twice
- The AI features now use Claude Sonnet 5 by default, which is newer and cheaper than Sonnet 4.6. A model you chose yourself is kept (#273)
- Sorting by due date now runs in the same direction as sorting by the other dates, and changing the sort order scrolls the list back to the top (#268)
- When adding an account fails because of a mistyped address or an unreachable server, the app now says so in plain words and shows an example of a CalDAV address, instead of only a technical error (#284)
- Editing screen: while you type, the text and the cursor stay visible above the formatting bar, also in long summaries and descriptions, and the fields below the text are hidden so you have more room to write (#289, #295)
- The progress of a cancelled task can no longer be changed by accident through its checkbox or the progress slider; change the status first to work on it again. The Android widget shows no checkbox for cancelled tasks and strikes them through, as in the app (#292)
- Android widget: entries without a summary or description now show a note instead of an empty line
- Tasks: start and due can now be on the same day when they have a time. When you move one past the other, the other date moves along and the task keeps its length, so the start always stays before the due date (#302)
- After the AI created entries, a message tells you how many were created (#305)
- AI: when a request fails, for example because of a wrong API key or model, the app now shows the provider's error message. Slow and local models get more time to answer (#301)
- Web: AI requests now go directly to the AI provider instead of through the CalDAV proxy, so your API key and text never pass through it, and a custom AI endpoint in your local network can be reached (#301)
- Categories: while you type a new category, the button reads "Add" and adds it
- New subtasks start with a capital letter on the keyboard
- Refined layout of attachment previews and of task list items
- Android widget: subtasks are indented and marked with a subtask icon
- The app logo is now always shown when you add an account, not only the first time
- When you create a folder in Journals or Notes, a hint now explains that both apps share the same folders and recommends separate ones (#320)
- The button for adding a folder is easier to spot when an account has no folders yet
- Notes: when several notes are selected, pin and unpin are now in the menu, next to archive (#329)
- Search now also looks in subtasks: a task is shown when one of its subtasks matches, together with the matching subtasks. Category, status and completed filters still apply to the task itself (#334)
- After you create an entry, the list scrolls to it, so you see right away where it landed. The same happens for entries created by the AI (#328)
- Notes: the editing screen now has a button to see and change the status, as in Journals and Tasks

### Fixes
- Tasks due today without a set time are no longer grouped as overdue; they count as due until the end of the day (#268)
- iOS: tapping "Mark done" or "Snooze" in a task notification no longer crashes the app (#242)
- New journals no longer get a start time shifted by your time zone offset, which could also put them on the wrong day. "Today" and the date picker now use your local date. Journals created with earlier versions may still show a shifted date or time; the original time zone was not saved, so please correct affected entries by hand (#237, #239)
- Web: the app no longer stops responding right after start (#236)
- Web: the sync indicator of a folder no longer keeps spinning after the first sync, changes from a sync show up without reloading the page, and the local copy of your data in the browser is saved more reliably (#256)
- Sync is much faster for folders with large inline attachments, which could take minutes before (#221)
- Desktop: sync keeps working after a failed sync, instead of stopping until the app is restarted (#213)
- After syncing folders in the account settings, the result is shown once the sync has finished, instead of the result of the previous sync (#219)
- Saving a folder that was deleted on the server no longer reports it as deleted by you or leaves the sheet loading forever; the app removes it and tells you why (#220)
- Languages written right to left, such as Arabic and Hebrew, are now shown right to left in the entry list, the search bar, the editing screen and the folder list
- Fixed colors in the About screen
- Desktop: Journals, Notes and Tasks no longer share their saved settings and logins, which could make one app overwrite the other's changes and ask you to log in again. Existing logins are kept, including on Windows and macOS, where accounts could show "Credentials not found" after the previous beta (#278, #285)
- Notification and Android widget texts are now translated, and the widget follows a language change right away
- The task and note lists no longer crash when a sync changes entries while the list is sorted by drag and drop (#294)
- AI features no longer fail with current Claude models, which start their answer with a thinking step (#304)
- Editing screen: fast typing no longer deletes characters in front of a word. This affected keyboards that replace a word in several quick steps, such as third-party keyboards on iOS (#309)
- Web: after you add a subtask, the editing screen keeps showing the parent task, so a later autosave can no longer save the wrong entry (#310)
- Web: going back from a subtask to its parent task no longer shows the subtask again (#314)
- Web: when an AI request fails because of a network problem, the app now shows the error instead of a spinner that never stops (#313)
- Pinned notes no longer disappear when the list is sorted by drag and drop; they can be ordered like all others (#329)
- Changing the categories or pins of several entries at once now syncs right away and updates the widget (#329)
- Notes: when the list is sorted by drag and drop, dated journals from the same folder are no longer mixed in with the notes; they are shown in the "Other" section, as with every other sorting (#334)

This is a beta release. Feedback is very welcome: open an [issue](https://github.com/TechbeeAT/spectacled/issues/new/choose) or write to [spectacled@techbee.at](mailto:spectacled@techbee.at).

**Full changelog**: https://github.com/TechbeeAT/spectacled/compare/v1.0.81-beta...v1.0.104-beta
