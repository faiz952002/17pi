# Personal Development (v0.9.0)

The Development tab is a life-improvement system with 14 modules. Every number comes from what the person records;
nothing is invented. Data stays on the phone (Room database `seventeenpi-growth.db`, version 2) unless the person
saves a backup file or uses the AI coach (with consent, see below).

| Module | What works |
|---|---|
| Dashboard (hub) | Welcome, today's progress %, growth score, best streak, habits/daily goals/tasks today, minutes by kind today, this month's habit %, next tasks, the weekly card |
| Mind Development | 10 guided sessions (meditation, body scan, urge surfing, grounding, focus, reframing, confidence, emotions, gratitude, sleep) with timer and read-aloud (phone TTS); box breathing; memory training game; mood tracker; journal; emotional-intelligence lessons; support chat |
| Health & Fitness | 5 guided workouts (home beginner/intermediate, stretching, yoga, desk break) with timer and read-aloud; walk/run/other log (minutes, optional km — no GPS); water and sleep (entered); weekly chart; history |
| Knowledge & Learning | 20 courses (existing Learn), learning timer, reading tracker (books, minutes, pages), 5 words a day, daily quiz (vocabulary + general knowledge), critical thinking/problem solving lessons, key ideas from public-domain books, learning streak |
| Career & Skills | 7 career roadmaps that become a Life Goal with tickable steps; 8 skill lessons (communication, leadership, speaking, interview, resume, writing, time, decisions) |
| Productivity | Tasks with priority, date, time reminder and repeat (daily, Mon–Fri, weekly, monthly); Today/Week/Month planner; Pomodoro 25/5 and 50/10 with distraction counter; daily/weekly report and history |
| Habit Tracker | Unlimited habits, good or to-reduce, categories, custom days, reminders; streak, best streak, week/month %, missed days, month calendar with corrections; removing keeps history |
| Life Goals | Vision and purpose, goals by horizon and area, deadlines, steps (milestones), achievement history; links to daily goals |
| Financial Growth | Expenses with categories, monthly budgets, saving goals, 6-month report, 6 lessons. Education only |
| Relationships / Character | Daily kindness ideas and reflection prompt (saved to the journal), lessons, links to challenges and journal |
| AI Life Coach | Uses the 17π server function (`support-chat`, mode `coach`). The person first sees and agrees to the exact summary that is shared (numbers and titles only — never journal text or money records) |
| Daily Journal | The six prompts, mood, edit, search, delete, past days |
| Challenges & Achievements | 10 challenges (7/21/30 days); a missed day starts a new run without erasing history; badges from recorded activity |
| Personal Analytics | Week/month: growth score, habits, focus, learning, mindfulness, fitness, tasks, goals, mood, insights, comparison with the previous period |
| Personalise | Name, interests, daily targets, reminders (each kind on/off, max 6 a day), read-aloud, backup save/restore (JSON file the person chooses) |

Rules live in `core-engine` (`growth/LifeRules.kt`, `growth/LifeContent.kt`) with unit tests; device tests are
`LifeOnDeviceTest` (migration from version 1 keeps data, CRUD, no duplicates, backup round trip) and `LifeScreensTest`
(every module renders, empty states).

Not included (honest limits): step counting, GPS, sleep sensors, audio recordings (guidance is read by the phone's
text-to-speech), a shared or cloud sync, investment advice.

## Added in v0.10.0
- SOS (`SosActivity`): dashboard button, home-screen shortcut, Quick Settings tile.
- Focus mode (`FocusMode`, engine `FocusRules`): Pomodoro and SOS pause chosen apps via the 17π accessibility blocker; ends by itself.
- Journal lock (`JournalLock`): Android's own biometric or screen-lock prompt; open 2 minutes after leaving.
- Steps (`StepSampler`, engine `StepMath`, database v3 column `wellness.steps`): phone step sensor, "Physical activity" permission, sampled on open and about every 15 minutes.
- Widget (`ProgressWidget`), weekly report (Sunday after 19:00, once).
- Appearance: light theme (`Appearance.light`, `Neon` colours follow it) and Hindi (`ui/i18n`: `Text` shows the Hindi from `HINDI` for known text).
