# Sudoku Together

A shared sudoku board for two (or more) people. No accounts or sign-in for players: each person types a name once, and everyone who opens the same room link plays on the same board live.

- Hosted free on GitHub Pages: https://lonanrynnpring.github.io/daily-apps/web/sudoku-together/
- Moves sync through a free Firebase Realtime Database (Spark plan, no billing).

## One-time setup

### 1. Firebase (about 5 minutes)
1. Go to https://console.firebase.google.com and click **Create a project**. Any name, e.g. `sudoku-together`. You can turn Google Analytics off.
2. In the left menu open **Build → Realtime Database → Create database**. Pick a location near you and choose **Start in locked mode**.
3. Open the **Rules** tab, replace everything with the contents of `database.rules.json` in this folder, and click **Publish**.
4. Click the gear icon → **Project settings** → **General**. Under **Your apps** click the web icon `</>`, give it a nickname, leave "Firebase Hosting" unticked, and click **Register app**.
5. Copy the `firebaseConfig` values it shows into `config.js` in this folder (or send them to Claude to do it). Make sure `databaseURL` is included. If it's missing, copy the URL shown at the top of the Realtime Database page.

### 2. GitHub Pages
Repo **Settings → Pages → Build and deployment → Source: Deploy from a branch → Branch: `main`, folder `/ (root)` → Save**. After a minute or two the page is live at the address above.

## How privacy works
Every board lives under a random room code in the link (`#r-...`). The rules only allow reading or writing a room by its exact code, so nobody can list or find other rooms. Anyone who has your link can play on your board, so only share it with family.
