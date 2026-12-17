# Health Connect: decisions (owner, 2026-12-17)

Answers to the open design questions on the mockup page. Nothing is built yet.

1. **Steps:** show Health Connect's combined (merged) count. Offer pinning one source in the connected screen as an override.
2. **Walk writes:** write the exercise session, route and distance only, never steps. Skip TileShell's own records (by package) when reading, so no walk is counted twice.
3. **Saving walks:** a "save walks to health connect" switch, on after connecting, plus a one-time "send older walks" button.
4. **Sleep:** use the real session from a source when there is one; otherwise the screen-off estimate, always labelled "estimate". The bedtime reminder is unchanged.
5. **Heart rate privacy:** heart rate on a Start tile is a per-tile switch, off by default. Nothing read from Health Connect goes into backups, layout snapshots, auto-export or the lock screen.
6. **Play permissions, first release:** steps, sleep, heart rate, exercise. **Weight is left for a later release**, so the week page's weight trend is not in the first version (the mockup still shows it).
7. **When to read:** only while Start or the hub is on screen. No background-read permission, and the 30-minute sampler does not read Health Connect.
8. **Calories:** the source's figure when it has one, else TileShell's estimate, never both.
9. **History:** default 30 days; do not ask for the longer-history permission.
10. **Android 8:** hide the health connect row (Health Connect needs Android 9). On Android 9 to 13 offer the Play Store install link.

To check before building: Health Connect details in the mockup captions (30-day default, Android 9 minimum, background-read permission, prompt stopping after two refusals) were written from memory, not against current docs.

## Update 2026-12-18: scope of the first release

11. **Workout types, first release:** walk and run only. Cycle, swim, hike, yoga and other types come later. The mockup still shows them (workouts list, ride and swim detail pages); those are the later design, not the first build.
12. **Extra Health Connect data types for walk and run (owner, 2026-12-18):** exercise routes, distance, total calories and **speed** (speed must be there). Cadence and elevation gained are left out at first; elevation on the detail page is worked out from the route points when the route has altitude. Each type needs its own Play declaration.
13. **Route privacy (owner agreed):** read another app's route only when its detail page opens, keep it in memory only, never in backups, snapshots or auto-export. Read workouts live from Health Connect with a short in-memory cache.
