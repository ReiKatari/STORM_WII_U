# Privacy Policy - STORM WII U

Last updated: 2026-12-10

STORM WII U processes all Nintendo Wii U game images, saves, savestates, shader caches, and controller configurations locally on your device. No telemetry, advertising trackers, or analytics SDKs are included.

## Network Features (Opt-In Only)

- **STORM GAMES WORLD Catalog & Netplay Relay**: When you explicitly open the game catalog, check for updates, start an Internet multiplayer room, or enable a `drc_companion` bridge session, the app connects to `https://stormgamesworld.ru` over HTTPS to exchange catalog metadata or room relay packets.
- **GitHub Releases**: Update checks may query `https://api.github.com/repos/ReiKatari/STORM_WII_U/releases`.
- **RetroAchievements**: When you sign in to RetroAchievements, your username, API token, game MD5/RA hashes, and earned achievements/leaderboards are transmitted directly to `https://retroachievements.org`.
- **LAN Discovery (DRC Bridge & Netplay)**: Local multiplayer and PC-to-Mobile DRC GamePad discovery broadcast UDP packets strictly within your local network subnet (ports 34810 / 55435).

## Local Storage & Permissions

- **Storage / Document Picker**: Used only for user-selected game folders, `keys.txt`, custom bezels, shaders, and save backups.
- **Motion Sensors (Gyroscope & Accelerometer)**: Used locally during gameplay or while paired as a wireless DRC GamePad 2nd Screen to forward controller tilt/motion input to the emulator core.
