# Emberfall

A two-player card duel for the browser. Pick one of four 30-card decks (Ember, Grove, Tide, Umbra), play creatures and spells, and reduce the enemy hero from 20 health to 0.

- Play: https://lonanrynnpring.github.io/daily-apps/web/emberfall/
- Online play: press "Play online", send the link (it ends in `#r-...`) to your brother, and you both pick a deck.
- Practice vs bot is built in, and works offline.
- Sync uses the same free Firebase Realtime Database as Sudoku Together (data lives under `rooms/<code>/ccg`), so no extra setup or rule changes are needed.
- `engine.js` holds all the rules (cards, effects, bot) and has no browser dependencies, so it can be tested with Node.
- Note: both players' hands are stored in the shared room, so this is built for trusting family, not for tournaments.
